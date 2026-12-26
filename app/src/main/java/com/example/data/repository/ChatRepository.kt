package com.example.data.repository

import com.example.data.local.PendingMessageDao
import com.example.data.local.PendingMessageEntity
import com.example.data.model.ChatDraft
import com.example.data.model.ChatFolder
import com.example.data.model.ChatMessage
import com.example.data.model.ChatPreference
import com.example.data.model.Conversation
import com.example.data.model.ConversationKind
import com.example.data.model.MessageType
import com.example.data.model.PublicProfile
import com.example.data.model.SavedMessage
import com.example.data.model.StoryItem
import com.example.data.model.TypingStatus
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.util.directConversationId
import com.example.util.sanitizeFirestoreId
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.UUID

class ChatRepository(
    private val db: FirebaseFirestore,
    private val pendingDao: PendingMessageDao,
    private val currentUserId: String,
) {
    private val est = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    fun observeConversations(): Flow<List<Conversation>> =
        db.collection("conversations")
            .whereArrayContains("memberUids", currentUserId)
            .snapshots()
            .map { snap ->
                snap.toObjects(Conversation::class.java, est)
                    .sortedByDescending { (it.lastMessageAt ?: it.updatedAt ?: it.createdAt ?: Timestamp(0, 0)).toDate().time }
            }

    fun observePublicChannels(): Flow<List<Conversation>> =
        db.collection("conversations")
            .whereEqualTo("kind", ConversationKind.CHANNEL.name)
            .whereEqualTo("publicChannel", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(Conversation::class.java, est)
                    .sortedByDescending { it.subscriberCount }
            }

    fun observePublicCommunities(): Flow<List<Conversation>> =
        db.collection("conversations")
            .whereEqualTo("kind", ConversationKind.COMMUNITY.name)
            .whereEqualTo("publicChannel", true)
            .snapshots()
            .map { snap ->
                snap.toObjects(Conversation::class.java, est)
                    .sortedByDescending { it.subscriberCount }
            }

    fun observeConversation(conversationId: String): Flow<Conversation?> =
        db.collection("conversations").document(conversationId)
            .snapshots()
            .map { snap -> if (snap.exists()) snap.toObject(Conversation::class.java, est) else null }

    fun observeMessages(conversationId: String, publicChannel: Boolean): Flow<List<ChatMessage>> {
        val base = db.collection("conversations").document(conversationId).collection("messages")
        val query = if (publicChannel) {
            base.whereEqualTo("publicChannel", true)
        } else {
            base.whereArrayContains("memberUids", currentUserId)
        }
        return query.snapshots().map { snap ->
            snap.toObjects(ChatMessage::class.java, est)
                .sortedBy { (it.createdAt ?: Timestamp(0, 0)).toDate().time }
        }
    }

    fun observeTyping(conversationId: String): Flow<List<TypingStatus>> =
        db.collection("conversations").document(conversationId).collection("typing")
            .whereArrayContains("memberUids", currentUserId)
            .snapshots()
            .map { snap ->
                snap.toObjects(TypingStatus::class.java, est)
                    .filter { it.uid != currentUserId && it.typing }
            }

    fun observeChatPreferences(): Flow<Map<String, ChatPreference>> =
        db.collection("users").document(currentUserId).collection("chatPrefs")
            .snapshots()
            .map { snap ->
                snap.toObjects(ChatPreference::class.java, est)
                    .associateBy { it.conversationId.ifBlank { it.id } }
            }

    fun observeDraft(conversationId: String): Flow<ChatDraft?> =
        db.collection("users").document(currentUserId).collection("drafts").document(conversationId)
            .snapshots()
            .map { snap -> if (snap.exists()) snap.toObject(ChatDraft::class.java, est) else null }

    fun observeSavedMessages(): Flow<List<SavedMessage>> =
        db.collection("users").document(currentUserId).collection("savedMessages")
            .snapshots()
            .map { snap ->
                snap.toObjects(SavedMessage::class.java, est)
                    .sortedByDescending { (it.createdAt ?: Timestamp(0, 0)).toDate().time }
            }

    fun observePendingMessages(conversationId: String): Flow<List<PendingMessageEntity>> =
        pendingDao.observeForConversation(conversationId)

    fun observeStories(): Flow<List<StoryItem>> =
        db.collection("stories")
            .whereEqualTo("visibility", "PUBLIC")
            .snapshots()
            .map { snap ->
                val nowMs = System.currentTimeMillis()
                snap.toObjects(StoryItem::class.java, est)
                    .filter { (it.expiresAt?.toDate()?.time ?: 0L) > nowMs }
                    .sortedByDescending { (it.createdAt ?: Timestamp(0, 0)).toDate().time }
            }

    suspend fun getOrCreateSavedConversation(displayName: String): Result<String> {
        val convId = sanitizeFirestoreId("saved_$currentUserId")
        return try {
            val ref = db.collection("conversations").document(convId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "kind" to ConversationKind.SAVED.name,
                        "title" to "Saved Messages",
                        "description" to "Your private notes, bookmarks, and quick captures.",
                        "ownerUid" to currentUserId,
                        "memberUids" to listOf(currentUserId),
                        "adminUids" to listOf(currentUserId),
                        "publicChannel" to false,
                        "lastMessageText" to "Bookmark messages here anytime",
                        "lastMessageSenderUid" to currentUserId,
                        "lastMessageSenderName" to displayName.take(80),
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "subscriberCount" to 1L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "conversations/$convId")
            Result.failure(e)
        }
    }

    suspend fun getOrCreateDirectConversation(
        peer: PublicProfile,
        myDisplayName: String,
    ): Result<String> {
        val convId = directConversationId(currentUserId, peer.uid)
        return try {
            val ref = db.collection("conversations").document(convId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val members = listOf(currentUserId, peer.uid).distinct().take(50)
                ref.set(
                    mapOf(
                        "kind" to ConversationKind.DIRECT.name,
                        "title" to peer.displayName.take(100).ifBlank { "Conversation" },
                        "description" to peer.username.take(120),
                        "avatarUrl" to peer.avatarUrl.take(500),
                        "ownerUid" to currentUserId,
                        "memberUids" to members,
                        "adminUids" to members,
                        "publicChannel" to false,
                        "lastMessageText" to "Started a conversation",
                        "lastMessageSenderUid" to currentUserId,
                        "lastMessageSenderName" to myDisplayName.take(80),
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "subscriberCount" to members.size.toLong(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "conversations/$convId")
            Result.failure(e)
        }
    }

    suspend fun createSpace(
        kind: ConversationKind,
        title: String,
        description: String,
        publicSpace: Boolean,
        extraMembers: List<String>,
        creatorName: String,
    ): Result<String> {
        val convId = sanitizeFirestoreId("${kind.name.lowercase()}_${UUID.randomUUID().toString().take(12)}")
        return try {
            val cleanTitle = title.trim().take(100)
            require(cleanTitle.isNotEmpty()) { "Title is required" }
            val members = (listOf(currentUserId) + extraMembers).distinct().take(50)
            val inviteCode = UUID.randomUUID().toString().replace("-", "").take(10).uppercase()
            db.collection("conversations").document(convId).set(
                mapOf(
                    "kind" to kind.name,
                    "title" to cleanTitle,
                    "description" to description.trim().take(500),
                    "ownerUid" to currentUserId,
                    "memberUids" to members,
                    "adminUids" to listOf(currentUserId),
                    "publicChannel" to (publicSpace && (kind == ConversationKind.CHANNEL || kind == ConversationKind.COMMUNITY)),
                    "inviteCode" to inviteCode,
                    "lastMessageText" to "${kind.name.lowercase().replaceFirstChar { it.uppercase() }} created",
                    "lastMessageSenderUid" to currentUserId,
                    "lastMessageSenderName" to creatorName.take(80),
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "slowModeSeconds" to 0L,
                    "subscriberCount" to members.size.toLong(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "conversations/$convId")
            Result.failure(e)
        }
    }

    suspend fun toggleChannelMembership(conversation: Conversation): Result<Unit> = try {
        val isMember = currentUserId in conversation.memberUids
        val updatedMembers = if (isMember) {
            conversation.memberUids.filterNot { it == currentUserId }
        } else {
            (conversation.memberUids + currentUserId).distinct().take(50)
        }
        val delta = if (isMember) -1L else 1L
        val nextCount = (conversation.subscriberCount + delta).coerceAtLeast(0L)
        db.collection("conversations").document(conversation.id).update(
            mapOf(
                "memberUids" to updatedMembers,
                "subscriberCount" to nextCount,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "conversations/${conversation.id}")
        Result.failure(e)
    }

    suspend fun sendMessage(
        conversation: Conversation,
        senderName: String,
        text: String,
        messageType: MessageType = MessageType.TEXT,
        replyTo: ChatMessage? = null,
        forwardedFromName: String? = null,
        mediaLocalUri: String? = null,
        mediaName: String? = null,
        mediaMimeType: String? = null,
        mediaSizeBytes: Long? = null,
        voiceDurationMs: Long? = null,
        voiceWaveform: List<Long>? = null,
        latitude: Double? = null,
        longitude: Double? = null,
        locationLabel: String? = null,
        clientMessageId: String = "msg_${UUID.randomUUID().toString().replace("-", "").take(18)}",
    ): Result<String> {
        val cleanText = text.trim().take(4000)
        val preview = when (messageType) {
            MessageType.VOICE -> "Voice message"
            MessageType.IMAGE -> "Photo${if (!mediaName.isNullOrBlank()) " · $mediaName" else ""}"
            MessageType.VIDEO -> "Video${if (!mediaName.isNullOrBlank()) " · $mediaName" else ""}"
            MessageType.DOCUMENT -> mediaName?.ifBlank { "Document" } ?: "Document"
            MessageType.LOCATION -> locationLabel?.ifBlank { "Location pin" } ?: "Location pin"
            else -> cleanText
        }.take(400)

        val safeMembers = (conversation.memberUids + currentUserId).distinct().take(50)
        val msgRef = db.collection("conversations").document(conversation.id)
            .collection("messages").document(clientMessageId)

        // Store in Room queue for reliability before network commit
        val queued = PendingMessageEntity(
            clientMessageId = clientMessageId,
            conversationId = conversation.id,
            text = cleanText,
            messageType = messageType.name,
            replyToId = replyTo?.id.orEmpty(),
            replyPreviewText = replyTo?.text?.take(240).orEmpty(),
            replySenderName = replyTo?.senderName.orEmpty(),
            mediaLocalUri = mediaLocalUri.orEmpty(),
            mediaName = mediaName.orEmpty(),
            mediaMimeType = mediaMimeType.orEmpty(),
            mediaSizeBytes = mediaSizeBytes ?: 0L,
            voiceDurationMs = voiceDurationMs ?: 0L,
            waveformCsv = voiceWaveform?.joinToString(",").orEmpty(),
        )
        pendingDao.upsert(queued)

        return try {
            val payload = mapOf(
                "conversationId" to conversation.id,
                "senderUid" to currentUserId,
                "senderName" to senderName.take(80).ifBlank { "Connectly User" },
                "text" to cleanText,
                "messageType" to messageType.name,
                "replyToId" to replyTo?.id?.take(128),
                "replyPreviewText" to replyTo?.text?.take(240),
                "replySenderName" to replyTo?.senderName?.take(80),
                "forwardedFromName" to forwardedFromName?.take(80),
                "edited" to false,
                "deleted" to false,
                "pinned" to false,
                "reactions" to emptyMap<String, String>(),
                "mediaLocalUri" to mediaLocalUri?.take(500),
                "mediaName" to mediaName?.take(180),
                "mediaMimeType" to mediaMimeType?.take(120),
                "mediaSizeBytes" to mediaSizeBytes,
                "voiceDurationMs" to voiceDurationMs,
                "voiceWaveform" to voiceWaveform?.take(64),
                "latitude" to latitude,
                "longitude" to longitude,
                "locationLabel" to locationLabel?.take(160),
                "readByUids" to listOf(currentUserId),
                "memberUids" to safeMembers,
                "publicChannel" to conversation.publicChannel,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            val batch = db.batch()
            batch.set(msgRef, payload)
            batch.update(
                db.collection("conversations").document(conversation.id),
                mapOf(
                    "lastMessageText" to preview,
                    "lastMessageSenderUid" to currentUserId,
                    "lastMessageSenderName" to senderName.take(80),
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            pendingDao.deleteById(clientMessageId)
            clearDraft(conversation.id)
            Result.success(clientMessageId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            pendingDao.markFailed(clientMessageId, e.localizedMessage ?: "Send failed")
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun retryPending(item: PendingMessageEntity, conversation: Conversation, senderName: String): Result<String> {
        val waveform = item.waveformCsv.split(",").mapNotNull { it.toLongOrNull() }.takeIf { it.isNotEmpty() }
        return sendMessage(
            conversation = conversation,
            senderName = senderName,
            text = item.text,
            messageType = MessageType.entries.firstOrNull { it.name == item.messageType } ?: MessageType.TEXT,
            mediaLocalUri = item.mediaLocalUri.ifBlank { null },
            mediaName = item.mediaName.ifBlank { null },
            mediaMimeType = item.mediaMimeType.ifBlank { null },
            mediaSizeBytes = item.mediaSizeBytes.takeIf { it > 0L },
            voiceDurationMs = item.voiceDurationMs.takeIf { it > 0L },
            voiceWaveform = waveform,
            clientMessageId = item.clientMessageId,
        )
    }

    suspend fun editMessage(conversationId: String, messageId: String, newText: String): Result<Unit> = try {
        db.collection("conversations").document(conversationId)
            .collection("messages").document(messageId)
            .update(
                mapOf(
                    "text" to newText.trim().take(4000),
                    "edited" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId/messages/$messageId")
        Result.failure(e)
    }

    suspend fun deleteMessageForEveryone(conversationId: String, messageId: String): Result<Unit> = try {
        db.collection("conversations").document(conversationId)
            .collection("messages").document(messageId)
            .update(
                mapOf(
                    "text" to "",
                    "deleted" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId/messages/$messageId")
        Result.failure(e)
    }

    suspend fun toggleReaction(conversationId: String, message: ChatMessage, emoji: String): Result<Unit> = try {
        val next = message.reactions.toMutableMap()
        if (next[currentUserId] == emoji) {
            next.remove(currentUserId)
        } else if (next.size < 50 || next.containsKey(currentUserId)) {
            next[currentUserId] = emoji
        }
        db.collection("conversations").document(conversationId)
            .collection("messages").document(message.id)
            .update(
                mapOf(
                    "reactions" to next,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId/messages/${message.id}")
        Result.failure(e)
    }

    suspend fun pinMessage(conversation: Conversation, message: ChatMessage): Result<Unit> = try {
        val nextPin = !message.pinned
        val batch = db.batch()
        batch.update(
            db.collection("conversations").document(conversation.id).collection("messages").document(message.id),
            mapOf("pinned" to nextPin, "updatedAt" to FieldValue.serverTimestamp()),
        )
        batch.update(
            db.collection("conversations").document(conversation.id),
            mapOf(
                "pinnedMessageId" to if (nextPin) message.id else "",
                "pinnedMessageText" to if (nextPin) message.text.take(400) else "",
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "conversations/${conversation.id}")
        Result.failure(e)
    }

    suspend fun markMessageRead(conversationId: String, message: ChatMessage): Result<Unit> {
        if (currentUserId in message.readByUids || message.readByUids.size >= 50) return Result.success(Unit)
        return try {
            db.collection("conversations").document(conversationId)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "readByUids" to FieldValue.arrayUnion(currentUserId),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId/messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun bookmarkMessage(message: ChatMessage): Result<Unit> {
        val docId = sanitizeFirestoreId("${message.conversationId}_${message.id}")
        return try {
            db.collection("users").document(currentUserId).collection("savedMessages").document(docId)
                .set(
                    mapOf(
                        "sourceConversationId" to message.conversationId,
                        "sourceMessageId" to message.id,
                        "text" to message.text.take(4000),
                        "senderName" to message.senderName.take(80),
                        "messageType" to message.messageType.take(24),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$currentUserId/savedMessages/$docId")
            Result.failure(e)
        }
    }

    suspend fun saveDraft(conversationId: String, text: String, replyToId: String = ""): Result<Unit> = try {
        val ref = db.collection("users").document(currentUserId)
            .collection("drafts").document(conversationId)
        if (text.isBlank()) {
            ref.delete().await()
        } else {
            val payload = mapOf(
                "conversationId" to conversationId,
                "text" to text.take(4000),
                "replyToId" to replyToId.take(128).ifBlank { null },
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/$currentUserId/drafts/$conversationId")
        Result.failure(e)
    }

    private suspend fun clearDraft(conversationId: String) {
        try {
            db.collection("users").document(currentUserId)
                .collection("drafts").document(conversationId).delete().await()
        } catch (_: Exception) {
        }
    }

    suspend fun updateChatPreference(
        conversationId: String,
        muted: Boolean,
        archived: Boolean,
        pinned: Boolean,
        folder: ChatFolder,
        wallpaperKey: String = "obsidian",
    ): Result<Unit> = try {
        db.collection("users").document(currentUserId)
            .collection("chatPrefs").document(conversationId)
            .set(
                mapOf(
                    "conversationId" to conversationId,
                    "muted" to muted,
                    "archived" to archived,
                    "pinned" to pinned,
                    "folder" to folder.name,
                    "wallpaperKey" to wallpaperKey.take(40),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/$currentUserId/chatPrefs/$conversationId")
        Result.failure(e)
    }

    suspend fun setTyping(conversation: Conversation, displayName: String, typing: Boolean): Result<Unit> = try {
        val ref = db.collection("conversations").document(conversation.id)
            .collection("typing").document(currentUserId)
        if (!typing) {
            ref.delete().await()
        } else {
            val members = (conversation.memberUids + currentUserId).distinct().take(50)
            ref.set(
                mapOf(
                    "uid" to currentUserId,
                    "displayName" to displayName.take(80),
                    "typing" to true,
                    "memberUids" to members,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "conversations/${conversation.id}/typing/$currentUserId")
        Result.failure(e)
    }

    suspend fun publishStory(authorName: String, caption: String, backgroundHex: String): Result<Unit> {
        val storyId = sanitizeFirestoreId("story_${UUID.randomUUID().toString().take(12)}")
        val expires = Timestamp(Date(System.currentTimeMillis() + 24L * 60L * 60L * 1000L))
        return try {
            db.collection("stories").document(storyId).set(
                mapOf(
                    "authorUid" to currentUserId,
                    "authorName" to authorName.take(80).ifBlank { "Connectly User" },
                    "caption" to caption.trim().take(500),
                    "backgroundHex" to backgroundHex,
                    "mediaType" to "TEXT",
                    "visibility" to "PUBLIC",
                    "viewerUids" to listOf(currentUserId),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "expiresAt" to expires,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "stories/$storyId")
            Result.failure(e)
        }
    }

    suspend fun markStoryViewed(story: StoryItem): Result<Unit> {
        if (currentUserId in story.viewerUids || story.viewerUids.size >= 100) return Result.success(Unit)
        return try {
            db.collection("stories").document(story.id).update(
                mapOf(
                    "viewerUids" to FieldValue.arrayUnion(currentUserId),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "stories/${story.id}")
            Result.failure(e)
        }
    }

    suspend fun sendPoll(
        conversation: Conversation,
        senderName: String,
        question: String,
        options: List<String>,
    ): Result<String> {
        val cleanQuestion = question.trim().take(280)
        val cleanOptions = options.map { it.trim().take(80) }.filter { it.isNotEmpty() }.distinct().take(6)
        require(cleanQuestion.isNotEmpty()) { "Poll question is required" }
        require(cleanOptions.size >= 2) { "Add at least 2 poll options" }
        val msgId = "poll_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val safeMembers = (conversation.memberUids + currentUserId).distinct().take(50)
        val msgRef = db.collection("conversations").document(conversation.id).collection("messages").document(msgId)
        return try {
            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "conversationId" to conversation.id,
                    "senderUid" to currentUserId,
                    "senderName" to senderName.take(80).ifBlank { "Connectly User" },
                    "text" to cleanQuestion,
                    "messageType" to MessageType.POLL.name,
                    "edited" to false,
                    "deleted" to false,
                    "pinned" to false,
                    "reactions" to emptyMap<String, String>(),
                    "pollQuestion" to cleanQuestion,
                    "pollOptions" to cleanOptions,
                    "pollVotes" to emptyMap<String, String>(),
                    "viewCount" to 1L,
                    "readByUids" to listOf(currentUserId),
                    "memberUids" to safeMembers,
                    "publicChannel" to conversation.publicChannel,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                db.collection("conversations").document(conversation.id),
                mapOf(
                    "lastMessageText" to "Poll: $cleanQuestion".take(400),
                    "lastMessageSenderUid" to currentUserId,
                    "lastMessageSenderName" to senderName.take(80),
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(msgId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun votePoll(conversationId: String, message: ChatMessage, optionIndex: Int): Result<Unit> = try {
        val next = message.pollVotes.toMutableMap()
        val key = optionIndex.toString()
        if (next[currentUserId] == key) {
            next.remove(currentUserId)
        } else if (next.size < 100 || next.containsKey(currentUserId)) {
            next[currentUserId] = key
        }
        db.collection("conversations").document(conversationId)
            .collection("messages").document(message.id)
            .update(
                mapOf(
                    "pollVotes" to next,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId/messages/${message.id}")
        Result.failure(e)
    }

    suspend fun incrementMessageView(conversationId: String, message: ChatMessage): Result<Unit> = try {
        if (message.viewCount >= 9_999_999L) return Result.success(Unit)
        db.collection("conversations").document(conversationId)
            .collection("messages").document(message.id)
            .update(
                mapOf(
                    "viewCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun joinByInviteCode(code: String): Result<String> {
        val clean = code.trim().uppercase().removePrefix("#")
        if (clean.length < 4) return Result.failure(IllegalArgumentException("Enter a valid invite code"))
        return try {
            val snap = db.collection("conversations")
                .whereEqualTo("publicChannel", true)
                .whereEqualTo("inviteCode", clean)
                .limit(1)
                .get()
                .await()
            val doc = snap.documents.firstOrNull()
                ?: return Result.failure(IllegalStateException("No public channel or community matched #$clean"))
            val conv = doc.toObject(Conversation::class.java, est)
                ?: return Result.failure(IllegalStateException("Unable to load space"))
            if (currentUserId !in conv.memberUids) {
                toggleChannelMembership(conv).getOrThrow()
            }
            Result.success(conv.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "conversations")
            Result.failure(e)
        }
    }

    suspend fun updateConversationDetails(
        conversationId: String,
        title: String,
        description: String,
        slowModeSeconds: Long,
    ): Result<Unit> = try {
        val cleanTitle = title.trim().take(100)
        require(cleanTitle.isNotEmpty()) { "Title cannot be empty" }
        db.collection("conversations").document(conversationId).update(
            mapOf(
                "title" to cleanTitle,
                "description" to description.trim().take(500),
                "slowModeSeconds" to slowModeSeconds.coerceIn(0L, 3600L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId")
        Result.failure(e)
    }

    suspend fun addMemberToConversation(conversation: Conversation, memberUid: String): Result<Unit> = try {
        if (memberUid in conversation.memberUids) return Result.success(Unit)
        val updated = (conversation.memberUids + memberUid).distinct().take(50)
        db.collection("conversations").document(conversation.id).update(
            mapOf(
                "memberUids" to updated,
                "subscriberCount" to updated.size.toLong(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "conversations/${conversation.id}")
        Result.failure(e)
    }

    suspend fun removeMemberFromConversation(conversation: Conversation, memberUid: String): Result<Unit> = try {
        val updatedMembers = conversation.memberUids.filterNot { it == memberUid }
        val updatedAdmins = conversation.adminUids.filterNot { it == memberUid }
        val payload = buildMap<String, Any> {
            put("memberUids", updatedMembers)
            put("updatedAt", FieldValue.serverTimestamp())
            if (currentUserId in conversation.adminUids) {
                put("adminUids", updatedAdmins)
                put("subscriberCount", updatedMembers.size.toLong())
            }
        }
        db.collection("conversations").document(conversation.id).update(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "conversations/${conversation.id}")
        Result.failure(e)
    }

    suspend fun deleteConversation(conversationId: String): Result<Unit> = try {
        db.collection("conversations").document(conversationId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "conversations/$conversationId")
        Result.failure(e)
    }

    suspend fun deleteSavedMessage(savedId: String): Result<Unit> = try {
        db.collection("users").document(currentUserId)
            .collection("savedMessages").document(savedId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/$currentUserId/savedMessages/$savedId")
        Result.failure(e)
    }
}

