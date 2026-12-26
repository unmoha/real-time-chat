package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ConversationKind { DIRECT, GROUP, CHANNEL, COMMUNITY, SAVED }
enum class MessageType { TEXT, VOICE, IMAGE, VIDEO, DOCUMENT, LOCATION, POLL, SYSTEM }
enum class ChatFolder { ALL, PERSONAL, GROUPS, CHANNELS, WORK, ARCHIVE }
enum class CallType { AUDIO, VIDEO, GROUP_AUDIO, GROUP_VIDEO }
enum class CallStatus { RINGING, ACCEPTED, REJECTED, ENDED, MISSED, FAILED }
enum class OnlineState { ONLINE, AWAY, OFFLINE }
enum class SubscriptionPlan { FREE, PLUS, PRO_TEAM }

inline fun <reified T : Enum<T>> safeEnum(raw: String?, fallback: T): T =
    enumValues<T>().firstOrNull { it.name == raw } ?: fallback

@Keep
@IgnoreExtraProperties
data class BillingEntitlement(
    @DocumentId val id: String = "",
    val plan: String = SubscriptionPlan.FREE.name,
    val active: Boolean = false,
    val source: String = "PLAY_BILLING_NOT_CONFIGURED",
    val expiresAtMs: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val planEnum: SubscriptionPlan get() = safeEnum(plan, SubscriptionPlan.FREE)
}

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val username: String = "",
    val bio: String = "",
    val avatarUrl: String = "",
    val onlineState: String = OnlineState.ONLINE.name,
    val showLastSeen: Boolean = true,
    val discoverable: Boolean = true,
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PrivateUser(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val phone: String = "",
    val displayName: String = "",
    val username: String = "",
    val bio: String = "",
    val avatarUrl: String = "",
    val showLastSeen: Boolean = true,
    val showPhone: Boolean = false,
    val showReadReceipts: Boolean = true,
    val discoverable: Boolean = true,
    val blockedUids: List<String> = emptyList(),
    val twoStepHint: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ContactEntry(
    @DocumentId val id: String = "",
    val contactUid: String = "",
    val displayName: String = "",
    val username: String = "",
    val nickname: String = "",
    val avatarUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatDraft(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val text: String = "",
    val replyToId: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatPreference(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val muted: Boolean = false,
    val archived: Boolean = false,
    val pinned: Boolean = false,
    val folder: String = ChatFolder.ALL.name,
    val wallpaperKey: String = "obsidian",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SavedMessage(
    @DocumentId val id: String = "",
    val sourceConversationId: String = "",
    val sourceMessageId: String = "",
    val text: String = "",
    val senderName: String = "",
    val messageType: String = MessageType.TEXT.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val kind: String = ConversationKind.DIRECT.name,
    val title: String = "",
    val description: String = "",
    val avatarUrl: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val adminUids: List<String> = emptyList(),
    val publicChannel: Boolean = false,
    val inviteCode: String = "",
    val lastMessageText: String = "",
    val lastMessageSenderUid: String = "",
    val lastMessageSenderName: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    val pinnedMessageId: String = "",
    val pinnedMessageText: String = "",
    val slowModeSeconds: Long = 0L,
    val subscriberCount: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val kindEnum: ConversationKind get() = safeEnum(kind, ConversationKind.DIRECT)
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val text: String = "",
    val messageType: String = MessageType.TEXT.name,
    val replyToId: String = "",
    val replyPreviewText: String = "",
    val replySenderName: String = "",
    val forwardedFromName: String = "",
    val edited: Boolean = false,
    val deleted: Boolean = false,
    val pinned: Boolean = false,
    val reactions: Map<String, String> = emptyMap(),
    val pollQuestion: String = "",
    val pollOptions: List<String> = emptyList(),
    val pollVotes: Map<String, String> = emptyMap(),
    val viewCount: Long = 0L,
    val mediaLocalUri: String = "",
    val mediaName: String = "",
    val mediaMimeType: String = "",
    val mediaSizeBytes: Long = 0L,
    val voiceDurationMs: Long = 0L,
    val voiceWaveform: List<Long> = emptyList(),
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val locationLabel: String = "",
    val readByUids: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    val publicChannel: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val typeEnum: MessageType get() = safeEnum(messageType, MessageType.TEXT)
}

@Keep
@IgnoreExtraProperties
data class TypingStatus(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val typing: Boolean = false,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CallRecord(
    @DocumentId val id: String = "",
    val callerUid: String = "",
    val callerName: String = "",
    val calleeUid: String = "",
    val calleeName: String = "",
    val conversationId: String = "",
    val callType: String = CallType.AUDIO.name,
    val roomName: String = "",
    val status: String = CallStatus.RINGING.name,
    val participantUids: List<String> = emptyList(),
    val durationSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    @ServerTimestamp val endedAt: Timestamp? = null,
) {
    val callTypeEnum: CallType get() = safeEnum(callType, CallType.AUDIO)
    val statusEnum: CallStatus get() = safeEnum(status, CallStatus.RINGING)
}

@Keep
@IgnoreExtraProperties
data class StoryItem(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val caption: String = "",
    val backgroundHex: String = "#0D7C72",
    val mediaType: String = "TEXT",
    val visibility: String = "PUBLIC",
    val viewerUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    val expiresAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
