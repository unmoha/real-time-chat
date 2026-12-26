const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_uid_1";
const BOB = "bob_uid_2";
const CAROL = "carol_uid_3";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function pastTs(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

test("Unauthenticated users are denied everywhere", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE).get());
  await assertFails(db.collection("profiles").where("discoverable", "==", true).limit(10).get());
  await assertFails(db.collection("conversations").where("memberUids", "array-contains", ALICE).get());
  await assertFails(db.collection("calls").where("participantUids", "array-contains", ALICE).get());
});

test("Private user PII isolation: owner succeeds, cross-user fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = pastTs();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).set({
      uid: ALICE,
      email: "alice@example.com",
      displayName: "Alice",
      username: "alice_w",
      bio: "",
      avatarUrl: "",
      showLastSeen: true,
      showPhone: false,
      showReadReceipts: true,
      discoverable: true,
      blockedUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user read & write rejected
  await assertFails(bobDb.collection("users").doc(ALICE).get());
  await assertFails(bobDb.collection("users").doc(ALICE).update({ bio: "hacked", updatedAt: pastTs(1000) }));

  // Owner partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).update({ bio: "Hello Connectly", updatedAt: pastTs(1000) })
  );

  // Immutable field mutation fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({ createdAt: pastTs(500), updatedAt: pastTs(500) })
  );

  // Shadow extra field fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({ isAdmin: true, updatedAt: pastTs(500) })
  );
});

test("Public profiles: discoverable list query succeeds with limit, unfiltered fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = pastTs();

  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE).set({
      uid: ALICE,
      displayName: "Alice",
      username: "alice_w",
      bio: "Architect",
      avatarUrl: "",
      onlineState: "ONLINE",
      showLastSeen: true,
      discoverable: true,
      lastSeenAt: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("profiles").where("discoverable", "==", true).limit(30).get()
  );
  await assertFails(bobDb.collection("profiles").get());
  // Cannot spoof another UID on profile create
  await assertFails(
    bobDb.collection("profiles").doc(ALICE).set({
      uid: ALICE,
      displayName: "Fake",
      username: "fake_w",
      onlineState: "ONLINE",
      showLastSeen: true,
      discoverable: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Direct conversations & messages: members allowed, outsiders denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL).firestore();
  const now = pastTs();
  const convId = "dm_alice_bob";

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      kind: "DIRECT",
      title: "Bob",
      description: "bob_k",
      avatarUrl: "",
      ownerUid: ALICE,
      memberUids: [ALICE, BOB],
      adminUids: [ALICE, BOB],
      publicChannel: false,
      lastMessageText: "Started a conversation",
      lastMessageSenderUid: ALICE,
      lastMessageSenderName: "Alice",
      lastMessageAt: now,
      subscriberCount: 2,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Member query succeeds; outsider denied
  await assertSucceeds(bobDb.collection("conversations").where("memberUids", "array-contains", BOB).get());
  await assertFails(carolDb.collection("conversations").doc(convId).get());

  // Send message matching Kotlin ChatRepository payload (no @DocumentId `id` field)
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").set({
      conversationId: convId,
      senderUid: ALICE,
      senderName: "Alice",
      text: "Hello **Bob**!",
      messageType: "TEXT",
      edited: false,
      deleted: false,
      pinned: false,
      reactions: {},
      readByUids: [ALICE],
      memberUids: [ALICE, BOB],
      publicChannel: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject unexpected @DocumentId `id` inside payload
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_bad").set({
      id: "msg_bad",
      conversationId: convId,
      senderUid: ALICE,
      senderName: "Alice",
      text: "Bad id",
      messageType: "TEXT",
      edited: false,
      deleted: false,
      pinned: false,
      reactions: {},
      readByUids: [ALICE],
      memberUids: [ALICE, BOB],
      publicChannel: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can react & mark read, CANNOT edit Alice's text
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").update({
      reactions: { [BOB]: "👍" },
      readByUids: [ALICE, BOB],
      updatedAt: pastTs(1000),
    })
  );
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").update({
      text: "Tampered",
      edited: true,
      updatedAt: pastTs(1000),
    })
  );

  // Carol cannot read Alice/Bob's message or run an unfiltered list
  await assertFails(carolDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").get());
  await assertFails(carolDb.collection("conversations").doc(convId).collection("messages").get());
  const carolSnap = await assertSucceeds(
    carolDb.collection("conversations").doc(convId).collection("messages").where("memberUids", "array-contains", CAROL).get()
  );
  if (!carolSnap.empty) throw new Error("Non-member must see 0 messages");

  // Alice can edit & delete for everyone
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").update({
      text: "Hello **Bob** (updated)!",
      edited: true,
      updatedAt: pastTs(500),
    })
  );
});

test("Calls signaling: valid lifecycle & terminal state lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL).firestore();
  const now = pastTs();

  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").set({
      callerUid: ALICE,
      callerName: "Alice",
      calleeUid: BOB,
      calleeName: "Bob",
      callType: "AUDIO",
      roomName: "room_call_1",
      status: "RINGING",
      participantUids: [ALICE, BOB],
      durationSeconds: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Outsider denied
  await assertFails(carolDb.collection("calls").doc("call_1").get());

  // Bob accepts, then ends
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").update({
      status: "ACCEPTED",
      durationSeconds: 0,
      updatedAt: pastTs(1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").update({
      status: "ENDED",
      durationSeconds: 42,
      endedAt: pastTs(500),
      updatedAt: pastTs(500),
    })
  );

  // Terminal state lock rejects reopening
  await assertFails(
    aliceDb.collection("calls").doc("call_1").update({
      status: "RINGING",
      durationSeconds: 0,
      updatedAt: pastTs(200),
    })
  );
});

test("Public channel discovery & subscription works cleanly", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = pastTs();

  await assertSucceeds(
    aliceDb.collection("conversations").doc("chan_news").set({
      kind: "CHANNEL",
      title: "Connectly Releases",
      description: "Platform updates",
      ownerUid: ALICE,
      memberUids: [ALICE],
      adminUids: [ALICE],
      publicChannel: true,
      inviteCode: "REL2026",
      subscriberCount: 1,
      slowModeSeconds: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("conversations")
      .where("kind", "==", "CHANNEL")
      .where("publicChannel", "==", true)
      .get()
  );

  await assertSucceeds(
    bobDb.collection("conversations").doc("chan_news").update({
      memberUids: [ALICE, BOB],
      subscriberCount: 2,
      updatedAt: pastTs(1000),
    })
  );

  // Invite code discovery works for public channels
  const inviteSnap = await assertSucceeds(
    bobDb.collection("conversations")
      .where("publicChannel", "==", true)
      .where("inviteCode", "==", "REL2026")
      .limit(1)
      .get()
  );
  if (inviteSnap.empty) throw new Error("Expected public channel lookup by inviteCode to return result");

  // Create a POLL inside the channel, vote, and increment viewCount
  await assertSucceeds(
    aliceDb.collection("conversations").doc("chan_news").collection("messages").doc("poll_1").set({
      conversationId: "chan_news",
      senderUid: ALICE,
      senderName: "Alice",
      text: "Next feature priority?",
      messageType: "POLL",
      edited: false,
      deleted: false,
      pinned: false,
      reactions: {},
      pollQuestion: "Next feature priority?",
      pollOptions: ["Live Polls", "Chat Wallpapers", "Creator Monetization"],
      pollVotes: {},
      viewCount: 1,
      readByUids: [ALICE],
      memberUids: [ALICE, BOB],
      publicChannel: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("conversations").doc("chan_news").collection("messages").doc("poll_1").update({
      pollVotes: { [BOB]: "0" },
      updatedAt: pastTs(500),
    })
  );

  await assertSucceeds(
    bobDb.collection("conversations").doc("chan_news").collection("messages").doc("poll_1").update({
      viewCount: 2,
      updatedAt: pastTs(400),
    })
  );
});

test("Billing entitlements: owner read allowed, cross-user denied, client self-grant denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();

  // Seed entitlement via admin context bypassing rules
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE).collection("billing").doc("entitlement").set({
      plan: "PLUS",
      active: true,
      source: "PLAY_BILLING_VERIFIED",
      expiresAtMs: Date.now() + 86400000,
      updatedAt: pastTs(),
    });
  });

  // Owner read succeeds; Bob denied
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("billing").doc("entitlement").get());
  await assertFails(bobDb.collection("users").doc(ALICE).collection("billing").doc("entitlement").get());

  // Client cannot self-grant or tamper with billing entitlement
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("billing").doc("entitlement").set({
      plan: "PRO_TEAM",
      active: true,
      source: "FAKE",
      expiresAtMs: Date.now() + 999999999,
      updatedAt: pastTs(),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("billing").doc("entitlement").update({
      plan: "PRO_TEAM",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("billing").doc("entitlement").delete()
  );
});

