package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.PendingMessageEntity
import com.example.data.model.BillingEntitlement
import com.example.data.model.CallRecord
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.model.ChatDraft
import com.example.data.model.ChatFolder
import com.example.data.model.ChatMessage
import com.example.data.model.ChatPreference
import com.example.data.model.ContactEntry
import com.example.data.model.Conversation
import com.example.data.model.ConversationKind
import com.example.data.model.MessageType
import com.example.data.model.OnlineState
import com.example.data.model.PrivateUser
import com.example.data.model.PublicProfile
import com.example.data.model.SavedMessage
import com.example.data.model.StoryItem
import com.example.data.model.TypingStatus
import com.example.data.remote.UiState
import com.example.data.remote.unwrapFirestoreError
import com.example.data.repository.CallRepository
import com.example.data.repository.ChatRepository
import com.example.data.repository.UserRepository
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ConnectlyViewModel(
    private val userRepo: UserRepository,
    private val chatRepo: ChatRepository,
    private val callRepo: CallRepository,
    val currentUserId: String,
    firebaseUser: FirebaseUser,
) : ViewModel() {

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val _selectedFolder = MutableStateFlow(ChatFolder.ALL)
    val selectedFolder: StateFlow<ChatFolder> = _selectedFolder.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val privateUser: StateFlow<UiState<PrivateUser?>> =
        userRepo.observePrivateUser().asUiState("profile")

    val discoverableProfiles: StateFlow<UiState<List<PublicProfile>>> =
        userRepo.observeDiscoverableProfiles().asUiState("profiles")

    val contacts: StateFlow<UiState<List<ContactEntry>>> =
        userRepo.observeContacts().asUiState("contacts")

    val conversations: StateFlow<UiState<List<Conversation>>> =
        chatRepo.observeConversations().asUiState("conversations")

    val publicChannels: StateFlow<UiState<List<Conversation>>> =
        chatRepo.observePublicChannels().asUiState("channels")

    val publicCommunities: StateFlow<UiState<List<Conversation>>> =
        chatRepo.observePublicCommunities().asUiState("communities")

    val chatPreferences: StateFlow<Map<String, ChatPreference>> =
        chatRepo.observeChatPreferences()
            .catch { error ->
                val fsErr = error.unwrapFirestoreError()
                if (fsErr !is FirebaseFirestoreException && error is CancellationException) throw error
                Log.w(TAG, "Chat preferences stream error", fsErr)
                emit(emptyMap())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    val savedMessages: StateFlow<UiState<List<SavedMessage>>> =
        chatRepo.observeSavedMessages().asUiState("saved messages")

    val stories: StateFlow<UiState<List<StoryItem>>> =
        chatRepo.observeStories().asUiState("stories")

    val callHistory: StateFlow<UiState<List<CallRecord>>> =
        callRepo.observeCallHistory().asUiState("calls")

    val billingEntitlement: StateFlow<BillingEntitlement> =
        userRepo.observeBillingEntitlement()
            .catch { error ->
                val fsErr = error.unwrapFirestoreError()
                if (fsErr !is FirebaseFirestoreException && error is CancellationException) throw error
                Log.w(TAG, "Billing entitlement stream error", fsErr)
                emit(BillingEntitlement())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), BillingEntitlement())

    val peerNameMap: StateFlow<Map<String, String>> =
        combine(discoverableProfiles, contacts) { profilesState, contactsState ->
            val map = mutableMapOf<String, String>()
            (profilesState as? UiState.Success)?.data?.forEach { p ->
                if (p.uid.isNotBlank() && p.displayName.isNotBlank()) map[p.uid] = p.displayName
            }
            (contactsState as? UiState.Success)?.data?.forEach { c ->
                val label = c.nickname.ifBlank { c.displayName }
                if (c.contactUid.isNotBlank() && label.isNotBlank()) map[c.contactUid] = label
            }
            map.toMap()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    init {
        viewModelScope.launch {
            userRepo.ensureUserInitialized(firebaseUser)
                .onFailure { emitToast("Could not initialize profile: ${it.localizedMessage}") }
        }
    }

    val currentDisplayName: String
        get() = (privateUser.value as? UiState.Success)?.data?.displayName?.takeIf { it.isNotBlank() }
            ?: "Connectly User"

    private fun <T> Flow<T>.asUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = error.unwrapFirestoreError()
                if (fsErr !is FirebaseFirestoreException && error is CancellationException) throw error
                Log.w(TAG, "Failed observing $label", fsErr)
                emit(UiState.Error(fsErr.localizedMessage ?: "Failed to load $label"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    fun setFolder(folder: ChatFolder) {
        _selectedFolder.value = folder
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun emitToast(message: String) {
        _toastMessage.tryEmit(message)
    }

    fun observeConversation(conversationId: String): Flow<Conversation?> =
        chatRepo.observeConversation(conversationId)
            .catch { e ->
                val fsErr = e.unwrapFirestoreError()
                if (fsErr !is FirebaseFirestoreException && e is CancellationException) throw e
                Log.w(TAG, "Conversation stream failed", fsErr)
                emit(null)
            }

    fun observeMessages(conversationId: String, publicChannel: Boolean): Flow<UiState<List<ChatMessage>>> =
        chatRepo.observeMessages(conversationId, publicChannel)
            .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
            .catch { e ->
                val fsErr = e.unwrapFirestoreError()
                if (fsErr !is FirebaseFirestoreException && e is CancellationException) throw e
                emit(UiState.Error(fsErr.localizedMessage ?: "Failed to load messages"))
            }

    fun observeTyping(conversationId: String): Flow<List<TypingStatus>> =
        chatRepo.observeTyping(conversationId)
            .catch { e ->
                val fsErr = e.unwrapFirestoreError()
                if (fsErr !is FirebaseFirestoreException && e is CancellationException) throw e
                emit(emptyList())
            }

    fun observeDraft(conversationId: String): Flow<ChatDraft?> =
        chatRepo.observeDraft(conversationId)
            .catch { e ->
                val fsErr = e.unwrapFirestoreError()
                if (fsErr !is FirebaseFirestoreException && e is CancellationException) throw e
                emit(null)
            }

    fun observePending(conversationId: String): Flow<List<PendingMessageEntity>> =
        chatRepo.observePendingMessages(conversationId)

    fun observeCall(callId: String): Flow<CallRecord?> =
        callRepo.observeCall(callId)
            .catch { e ->
                val fsErr = e.unwrapFirestoreError()
                if (fsErr !is FirebaseFirestoreException && e is CancellationException) throw e
                emit(null)
            }

    // --- Actions ---
    fun openDirectChat(peer: PublicProfile, onOpen: (String) -> Unit) {
        viewModelScope.launch {
            chatRepo.getOrCreateDirectConversation(peer, currentDisplayName)
                .onSuccess(onOpen)
                .onFailure { emitToast(it.localizedMessage ?: "Could not open chat") }
        }
    }

    fun openSavedMessages(onOpen: (String) -> Unit) {
        viewModelScope.launch {
            chatRepo.getOrCreateSavedConversation(currentDisplayName)
                .onSuccess(onOpen)
                .onFailure { emitToast(it.localizedMessage ?: "Could not open Saved Messages") }
        }
    }

    fun createSpace(
        kind: ConversationKind,
        title: String,
        description: String,
        publicSpace: Boolean,
        extraMembers: List<String>,
        onCreated: (String) -> Unit,
    ) {
        viewModelScope.launch {
            chatRepo.createSpace(kind, title, description, publicSpace, extraMembers, currentDisplayName)
                .onSuccess {
                    emitToast("${title.trim()} created")
                    onCreated(it)
                }
                .onFailure { emitToast(it.localizedMessage ?: "Could not create space") }
        }
    }

    fun toggleChannelMembership(conversation: Conversation) {
        viewModelScope.launch {
            val joined = currentUserId in conversation.memberUids
            chatRepo.toggleChannelMembership(conversation)
                .onSuccess { emitToast(if (joined) "Left ${conversation.title}" else "Joined ${conversation.title}") }
                .onFailure { emitToast(it.localizedMessage ?: "Membership update failed") }
        }
    }

    fun sendMessage(
        conversation: Conversation,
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
    ) {
        viewModelScope.launch {
            chatRepo.sendMessage(
                conversation = conversation,
                senderName = currentDisplayName,
                text = text,
                messageType = messageType,
                replyTo = replyTo,
                forwardedFromName = forwardedFromName,
                mediaLocalUri = mediaLocalUri,
                mediaName = mediaName,
                mediaMimeType = mediaMimeType,
                mediaSizeBytes = mediaSizeBytes,
                voiceDurationMs = voiceDurationMs,
                voiceWaveform = voiceWaveform,
                latitude = latitude,
                longitude = longitude,
                locationLabel = locationLabel,
            ).onFailure {
                emitToast("Queued offline — tap retry when online.")
            }
        }
    }

    fun retryPending(item: PendingMessageEntity, conversation: Conversation) {
        viewModelScope.launch {
            chatRepo.retryPending(item, conversation, currentDisplayName)
                .onSuccess { emitToast("Message sent") }
                .onFailure { emitToast(it.localizedMessage ?: "Retry failed") }
        }
    }

    fun editMessage(conversationId: String, messageId: String, newText: String) {
        viewModelScope.launch {
            chatRepo.editMessage(conversationId, messageId, newText)
                .onSuccess { emitToast("Message edited") }
                .onFailure { emitToast(it.localizedMessage ?: "Edit failed") }
        }
    }

    fun deleteMessage(conversationId: String, messageId: String) {
        viewModelScope.launch {
            chatRepo.deleteMessageForEveryone(conversationId, messageId)
                .onSuccess { emitToast("Message deleted") }
                .onFailure { emitToast(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun toggleReaction(conversationId: String, message: ChatMessage, emoji: String) {
        viewModelScope.launch {
            chatRepo.toggleReaction(conversationId, message, emoji)
                .onFailure { emitToast("Could not react") }
        }
    }

    fun pinMessage(conversation: Conversation, message: ChatMessage) {
        viewModelScope.launch {
            chatRepo.pinMessage(conversation, message)
                .onSuccess { emitToast(if (message.pinned) "Unpinned" else "Pinned") }
                .onFailure { emitToast("Could not update pin") }
        }
    }

    fun markMessageRead(conversationId: String, message: ChatMessage) {
        viewModelScope.launch {
            chatRepo.markMessageRead(conversationId, message)
        }
    }

    fun bookmarkMessage(message: ChatMessage) {
        viewModelScope.launch {
            chatRepo.bookmarkMessage(message)
                .onSuccess { emitToast("Saved to bookmarks") }
                .onFailure { emitToast("Could not bookmark") }
        }
    }

    fun saveDraft(conversationId: String, text: String, replyToId: String = "") {
        viewModelScope.launch {
            chatRepo.saveDraft(conversationId, text, replyToId)
        }
    }

    fun updateChatPreference(
        conversationId: String,
        muted: Boolean,
        archived: Boolean,
        pinned: Boolean,
        folder: ChatFolder,
        wallpaperKey: String = "obsidian",
    ) {
        viewModelScope.launch {
            chatRepo.updateChatPreference(conversationId, muted, archived, pinned, folder, wallpaperKey)
                .onFailure { emitToast("Could not save chat preference") }
        }
    }

    fun setTyping(conversation: Conversation, typing: Boolean) {
        viewModelScope.launch {
            chatRepo.setTyping(conversation, currentDisplayName, typing)
        }
    }

    fun publishStory(caption: String, backgroundHex: String) {
        viewModelScope.launch {
            chatRepo.publishStory(currentDisplayName, caption, backgroundHex)
                .onSuccess { emitToast("Story published (expires in 24h)") }
                .onFailure { emitToast(it.localizedMessage ?: "Story failed") }
        }
    }

    fun markStoryViewed(story: StoryItem) {
        viewModelScope.launch {
            chatRepo.markStoryViewed(story)
        }
    }

    fun saveContact(profile: PublicProfile) {
        viewModelScope.launch {
            userRepo.saveContact(profile)
                .onSuccess { emitToast("Saved ${profile.displayName}") }
                .onFailure { emitToast("Could not save contact") }
        }
    }

    fun removeContact(contactUid: String) {
        viewModelScope.launch {
            userRepo.removeContact(contactUid)
                .onSuccess { emitToast("Contact removed") }
                .onFailure { emitToast("Could not remove contact") }
        }
    }

    fun updateProfile(displayName: String, username: String, bio: String, phone: String) {
        viewModelScope.launch {
            userRepo.updateProfile(displayName, username, bio, phone)
                .onSuccess { emitToast("Profile updated") }
                .onFailure { emitToast(it.localizedMessage ?: "Profile update failed") }
        }
    }

    fun updatePrivacy(
        showLastSeen: Boolean,
        showPhone: Boolean,
        showReadReceipts: Boolean,
        discoverable: Boolean,
    ) {
        viewModelScope.launch {
            userRepo.updatePrivacy(showLastSeen, showPhone, showReadReceipts, discoverable)
                .onSuccess { emitToast("Privacy settings updated") }
                .onFailure { emitToast("Could not update privacy") }
        }
    }

    fun toggleBlockUser(targetUid: String, currentlyBlocked: Boolean) {
        viewModelScope.launch {
            userRepo.toggleBlockUser(targetUid, currentlyBlocked)
                .onSuccess { emitToast(if (currentlyBlocked) "User unblocked" else "User blocked") }
                .onFailure { emitToast("Block action failed") }
        }
    }

    fun startCall(
        calleeUid: String,
        calleeName: String,
        conversationId: String?,
        callType: CallType,
        extraParticipants: List<String> = emptyList(),
        onCallCreated: (String) -> Unit,
    ) {
        viewModelScope.launch {
            callRepo.initiateCall(currentDisplayName, calleeUid, calleeName, conversationId, callType, extraParticipants)
                .onSuccess(onCallCreated)
                .onFailure { emitToast(it.localizedMessage ?: "Could not initiate call") }
        }
    }

    fun updateCallStatus(callId: String, status: CallStatus, durationSeconds: Long = 0L) {
        viewModelScope.launch {
            callRepo.updateCallStatus(callId, status, durationSeconds)
        }
    }

    fun sendPoll(conversation: Conversation, question: String, options: List<String>) {
        viewModelScope.launch {
            chatRepo.sendPoll(conversation, currentDisplayName, question, options)
                .onSuccess { emitToast("Poll posted") }
                .onFailure { emitToast(it.localizedMessage ?: "Could not post poll") }
        }
    }

    fun votePoll(conversationId: String, message: ChatMessage, optionIndex: Int) {
        viewModelScope.launch {
            chatRepo.votePoll(conversationId, message, optionIndex)
                .onFailure { emitToast(it.localizedMessage ?: "Vote failed") }
        }
    }

    fun incrementMessageView(conversationId: String, message: ChatMessage) {
        viewModelScope.launch {
            chatRepo.incrementMessageView(conversationId, message)
        }
    }

    fun joinByInviteCode(code: String, onJoined: (String) -> Unit) {
        viewModelScope.launch {
            chatRepo.joinByInviteCode(code)
                .onSuccess { id ->
                    emitToast("Joined space #$code")
                    onJoined(id)
                }
                .onFailure { emitToast(it.localizedMessage ?: "Could not join by invite code") }
        }
    }

    fun updateConversationDetails(
        conversationId: String,
        title: String,
        description: String,
        slowModeSeconds: Long,
    ) {
        viewModelScope.launch {
            chatRepo.updateConversationDetails(conversationId, title, description, slowModeSeconds)
                .onSuccess { emitToast("Space details updated") }
                .onFailure { emitToast(it.localizedMessage ?: "Could not update details") }
        }
    }

    fun addMemberToConversation(conversation: Conversation, memberUid: String) {
        viewModelScope.launch {
            chatRepo.addMemberToConversation(conversation, memberUid)
                .onSuccess { emitToast("Member added") }
                .onFailure { emitToast(it.localizedMessage ?: "Could not add member") }
        }
    }

    fun removeMemberFromConversation(conversation: Conversation, memberUid: String, onSelfLeft: () -> Unit = {}) {
        viewModelScope.launch {
            chatRepo.removeMemberFromConversation(conversation, memberUid)
                .onSuccess {
                    if (memberUid == currentUserId) {
                        emitToast("Left ${conversation.title}")
                        onSelfLeft()
                    } else {
                        emitToast("Member removed")
                    }
                }
                .onFailure { emitToast(it.localizedMessage ?: "Could not remove member") }
        }
    }

    fun deleteConversation(conversationId: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            chatRepo.deleteConversation(conversationId)
                .onSuccess {
                    emitToast("Space deleted")
                    onDeleted()
                }
                .onFailure { emitToast(it.localizedMessage ?: "Could not delete space") }
        }
    }

    fun deleteSavedMessage(savedId: String) {
        viewModelScope.launch {
            chatRepo.deleteSavedMessage(savedId)
                .onSuccess { emitToast("Bookmark removed") }
                .onFailure { emitToast("Could not remove bookmark") }
        }
    }

    fun setOnlineState(state: OnlineState) {
        viewModelScope.launch {
            userRepo.setOnlineState(state)
                .onSuccess { emitToast("Status set to ${state.name.lowercase().replaceFirstChar { it.uppercase() }}") }
                .onFailure { emitToast("Could not update presence") }
        }
    }

    fun goOffline() {
        viewModelScope.launch {
            userRepo.setOnlineState(OnlineState.OFFLINE)
        }
    }

    private companion object {
        const val TAG = "ConnectlyVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
