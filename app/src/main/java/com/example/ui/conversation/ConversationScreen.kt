package com.example.ui.conversation

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CallType
import com.example.data.model.ChatFolder
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.ConversationKind
import com.example.data.model.MessageType
import com.example.data.remote.UiState
import com.example.media.VoiceAudioManager
import com.example.ui.ConnectlyViewModel
import com.example.ui.components.ConnectlyAvatar
import com.example.ui.components.ConnectlyEmptyState
import com.example.ui.components.ConnectlyErrorState
import com.example.ui.components.ConnectlyLoadingState
import com.example.ui.components.WaveformBars
import com.example.ui.theme.IncomingBubbleDark
import com.example.ui.theme.IncomingBubbleLight
import com.example.ui.theme.OutgoingBubbleDark
import com.example.ui.theme.OutgoingBubbleLight
import com.example.ui.theme.SignalIndigo60
import com.example.ui.theme.SignalRose
import com.example.ui.theme.SignalTeal40
import com.example.ui.theme.SignalTeal60
import com.example.util.formatBytes
import com.example.util.formatClock
import com.example.util.formatDayHeader
import com.example.util.formatDuration
import com.example.util.formatMessageRichText
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ConversationScreen(
    conversationId: String,
    viewModel: ConnectlyViewModel,
    onBack: () -> Unit,
    onStartCall: (String) -> Unit,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val voiceManager = remember(context) { VoiceAudioManager(context) }
    val recorderState by voiceManager.recorderState.collectAsStateWithLifecycle()
    val playbackState by voiceManager.playbackState.collectAsStateWithLifecycle()

    DisposableEffect(voiceManager) {
        onDispose { voiceManager.release() }
    }

    val conversation by viewModel.observeConversation(conversationId)
        .collectAsStateWithLifecycle(initialValue = null)
    val prefsMap by viewModel.chatPreferences.collectAsStateWithLifecycle()
    val pref = prefsMap[conversationId]
    val draft by viewModel.observeDraft(conversationId).collectAsStateWithLifecycle(initialValue = null)
    val pending by viewModel.observePending(conversationId).collectAsStateWithLifecycle(initialValue = emptyList())
    val typingUsers by viewModel.observeTyping(conversationId).collectAsStateWithLifecycle(initialValue = emptyList())

    val isPublic = conversation?.publicChannel == true
    val messagesState by viewModel.observeMessages(conversationId, isPublic)
        .collectAsStateWithLifecycle(initialValue = UiState.Loading)

    var draftText by remember { mutableStateOf("") }
    var draftInitialized by remember { mutableStateOf(false) }
    var replyingTo by remember { mutableStateOf<ChatMessage?>(null) }
    var editingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var selectedMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var showAttachments by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var inChatQuery by remember { mutableStateOf("") }
    var showForwardDialog by remember { mutableStateOf<ChatMessage?>(null) }
    var showLocationDialog by remember { mutableStateOf(false) }

    val allConversations = (viewModel.conversations.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val listState = rememberLazyListState()

    // Restore persisted draft once
    LaunchedEffect(draft) {
        if (!draftInitialized && draft != null) {
            draftText = draft?.text.orEmpty()
            draftInitialized = true
        }
    }

    // Typing indicator + debounced draft save
    LaunchedEffect(draftText, conversation?.id) {
        val conv = conversation ?: return@LaunchedEffect
        if (draftText.isNotBlank()) {
            viewModel.setTyping(conv, true)
        }
        delay(650L)
        viewModel.saveDraft(conv.id, draftText, replyingTo?.id.orEmpty())
        if (draftText.isBlank()) {
            viewModel.setTyping(conv, false)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) voiceManager.startRecording(locked = true)
        else viewModel.emitToast("Microphone permission is required for voice messages.")
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val conv = conversation ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            val (name, size) = queryUriMetadata(context, uri)
            val mime = context.contentResolver.getType(uri) ?: "image/*"
            val type = if (mime.startsWith("video/")) MessageType.VIDEO else MessageType.IMAGE
            viewModel.sendMessage(
                conversation = conv,
                text = name,
                messageType = type,
                mediaLocalUri = uri.toString(),
                mediaName = name,
                mediaMimeType = mime,
                mediaSizeBytes = size,
            )
            viewModel.emitToast("Media attached (stored locally; configure cloud storage for cross-device binary sync).")
        }
    }

    val docPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val conv = conversation ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            val (name, size) = queryUriMetadata(context, uri)
            val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
            viewModel.sendMessage(
                conversation = conv,
                text = name,
                messageType = MessageType.DOCUMENT,
                mediaLocalUri = uri.toString(),
                mediaName = name,
                mediaMimeType = mime,
                mediaSizeBytes = size,
            )
        }
    }

    val isDark = MaterialTheme.colorScheme.background.red < 0.2f

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("conv_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ConnectlyAvatar(
                            name = conversation?.title ?: "Chat",
                            avatarUrl = conversation?.avatarUrl.orEmpty(),
                            size = 38.dp,
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = conversation?.title ?: "Loading…",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val subtitle = when {
                                typingUsers.isNotEmpty() -> "${typingUsers.first().displayName} is typing…"
                                conversation?.kindEnum == ConversationKind.CHANNEL -> "${conversation?.subscriberCount ?: 1} subscribers"
                                conversation?.kindEnum == ConversationKind.GROUP -> "${conversation?.memberUids?.size ?: 1} members"
                                conversation?.kindEnum == ConversationKind.SAVED -> "Private cloud bookmarks"
                                else -> "Active on Connectly"
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (typingUsers.isNotEmpty()) SignalTeal60 else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                },
                actions = {
                    val conv = conversation
                    if (conv != null && conv.kindEnum != ConversationKind.SAVED) {
                        IconButton(
                            onClick = {
                                val peer = conv.memberUids.firstOrNull { it != viewModel.currentUserId } ?: viewModel.currentUserId
                                viewModel.startCall(
                                    calleeUid = peer,
                                    calleeName = conv.title,
                                    conversationId = conv.id,
                                    callType = if (conv.kindEnum == ConversationKind.GROUP) CallType.GROUP_AUDIO else CallType.AUDIO,
                                    extraParticipants = conv.memberUids,
                                    onCallCreated = onStartCall,
                                )
                            },
                            modifier = Modifier.testTag("audio_call_button"),
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = "Audio call")
                        }
                        IconButton(
                            onClick = {
                                val peer = conv.memberUids.firstOrNull { it != viewModel.currentUserId } ?: viewModel.currentUserId
                                viewModel.startCall(
                                    calleeUid = peer,
                                    calleeName = conv.title,
                                    conversationId = conv.id,
                                    callType = if (conv.kindEnum == ConversationKind.GROUP) CallType.GROUP_VIDEO else CallType.VIDEO,
                                    extraParticipants = conv.memberUids,
                                    onCallCreated = onStartCall,
                                )
                            },
                            modifier = Modifier.testTag("video_call_button"),
                        ) {
                            Icon(Icons.Rounded.Videocam, contentDescription = "Video call")
                        }
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "More options")
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Search in chat") },
                                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                                onClick = {
                                    showMenu = false
                                    showSearchBar = !showSearchBar
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(if (pref?.muted == true) "Unmute" else "Mute") },
                                leadingIcon = { Icon(if (pref?.muted == true) Icons.Rounded.Notifications else Icons.Rounded.NotificationsOff, null) },
                                onClick = {
                                    showMenu = false
                                    viewModel.updateChatPreference(
                                        conversationId,
                                        muted = !(pref?.muted ?: false),
                                        archived = pref?.archived ?: false,
                                        pinned = pref?.pinned ?: false,
                                        folder = ChatFolder.entries.firstOrNull { it.name == pref?.folder } ?: ChatFolder.ALL,
                                    )
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(if (pref?.pinned == true) "Unpin chat" else "Pin chat") },
                                leadingIcon = { Icon(Icons.Rounded.PushPin, null) },
                                onClick = {
                                    showMenu = false
                                    viewModel.updateChatPreference(
                                        conversationId,
                                        muted = pref?.muted ?: false,
                                        archived = pref?.archived ?: false,
                                        pinned = !(pref?.pinned ?: false),
                                        folder = ChatFolder.entries.firstOrNull { it.name == pref?.folder } ?: ChatFolder.ALL,
                                    )
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(if (pref?.archived == true) "Unarchive" else "Archive") },
                                leadingIcon = { Icon(Icons.Rounded.Archive, null) },
                                onClick = {
                                    showMenu = false
                                    viewModel.updateChatPreference(
                                        conversationId,
                                        muted = pref?.muted ?: false,
                                        archived = !(pref?.archived ?: false),
                                        pinned = pref?.pinned ?: false,
                                        folder = ChatFolder.entries.firstOrNull { it.name == pref?.folder } ?: ChatFolder.ALL,
                                    )
                                },
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .navigationBarsPadding(),
        ) {
            // In-chat search bar
            AnimatedVisibility(visible = showSearchBar) {
                OutlinedTextField(
                    value = inChatQuery,
                    onValueChange = { inChatQuery = it },
                    placeholder = { Text("Search messages…") },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = { inChatQuery = ""; showSearchBar = false }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close search")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            // Pinned message banner
            val pinnedText = conversation?.pinnedMessageText.orEmpty()
            if (pinnedText.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.PushPin, null, tint = SignalTeal60, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = pinnedText,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Message list
            Box(modifier = Modifier.weight(1f)) {
                when (val state = messagesState) {
                    UiState.Loading -> ConnectlyLoadingState()
                    is UiState.Error -> ConnectlyErrorState(state.message)
                    is UiState.Success -> {
                        val messages = remember(state.data, inChatQuery) {
                            if (inChatQuery.isBlank()) state.data
                            else state.data.filter { it.text.contains(inChatQuery, ignoreCase = true) }
                        }

                        LaunchedEffect(messages.size) {
                            if (messages.isNotEmpty()) {
                                listState.animateScrollToItem(messages.lastIndex)
                                val last = messages.last()
                                if (last.senderUid != viewModel.currentUserId) {
                                    viewModel.markMessageRead(conversationId, last)
                                }
                            }
                        }

                        if (messages.isEmpty() && pending.isEmpty()) {
                            ConnectlyEmptyState(
                                icon = Icons.AutoMirrored.Rounded.Send,
                                title = "Say hello",
                                body = "Supports **bold**, *italic*, __underline__, ~~strike~~, `code`, @mentions, and voice notes.",
                            )
                        } else {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                var lastDay = ""
                                messages.forEach { msg ->
                                    val ms = (msg.createdAt ?: msg.updatedAt)?.toDate()?.time ?: System.currentTimeMillis()
                                    val day = formatDayHeader(ms)
                                    if (day != lastDay) {
                                        lastDay = day
                                        item(key = "day_${day}_${msg.id}") {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 6.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                ) {
                                                    Text(
                                                        text = day,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    item(key = msg.id) {
                                        MessageBubble(
                                            message = msg,
                                            isMine = msg.senderUid == viewModel.currentUserId,
                                            isDark = isDark,
                                            showSender = conversation?.kindEnum == ConversationKind.GROUP || conversation?.kindEnum == ConversationKind.CHANNEL,
                                            playbackId = playbackState.playingId,
                                            isPlaying = playbackState.playing,
                                            playbackProgress = (playbackState.positionMs.toFloat() / playbackState.durationMs.coerceAtLeast(1)).coerceIn(0f, 1f),
                                            playbackSpeed = playbackState.speed,
                                            onLongClick = { selectedMessage = msg },
                                            onToggleVoice = {
                                                if (msg.mediaLocalUri.isNotBlank()) {
                                                    voiceManager.togglePlay(msg.id, msg.mediaLocalUri)
                                                } else {
                                                    viewModel.emitToast("Voice file unavailable locally.")
                                                }
                                            },
                                            onCycleSpeed = { voiceManager.cycleSpeed() },
                                        )
                                    }
                                }

                                // Offline queued items from Room
                                items(pending, key = { "pending_${it.clientMessageId}" }) { q ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = if (q.attempts > 0) "Failed: ${q.text}" else "Sending: ${q.text}",
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            IconButton(
                                                onClick = { conversation?.let { viewModel.retryPending(q, it) } },
                                            ) {
                                                Icon(Icons.Rounded.Refresh, contentDescription = "Retry send", tint = SignalTeal60)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Reply / Edit preview strip
            val contextBanner = editingMessage ?: replyingTo
            AnimatedVisibility(visible = contextBanner != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (editingMessage != null) Icons.Rounded.Edit else Icons.AutoMirrored.Rounded.Reply,
                            contentDescription = null,
                            tint = SignalTeal60,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (editingMessage != null) "Editing message" else "Replying to ${replyingTo?.senderName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = SignalTeal60,
                            )
                            Text(
                                text = contextBanner?.text.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { editingMessage = null; replyingTo = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel")
                        }
                    }
                }
            }

            // Composer OR active Voice Recorder Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (recorderState.recording) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { voiceManager.cancelRecording() }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Cancel recording", tint = SignalRose)
                        }
                        Text(
                            text = formatDuration(recorderState.elapsedMs / 1000L),
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalRose,
                        )
                        Spacer(Modifier.width(8.dp))
                        WaveformBars(
                            amplitudes = recorderState.amplitudes,
                            progress = 1f,
                            activeColor = SignalRose,
                            modifier = Modifier
                                .weight(1f)
                                .height(26.dp),
                        )
                        if (!recorderState.locked) {
                            IconButton(onClick = { voiceManager.lockRecording() }) {
                                Icon(Icons.Rounded.Lock, contentDescription = "Lock recording")
                            }
                        }
                        IconButton(onClick = { voiceManager.togglePause() }) {
                            Icon(
                                imageVector = if (recorderState.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = if (recorderState.paused) "Resume" else "Pause",
                            )
                        }
                        IconButton(
                            onClick = {
                                val done = voiceManager.finishRecording()
                                val conv = conversation
                                if (conv != null && !done.outputPath.isNullOrBlank()) {
                                    viewModel.sendMessage(
                                        conversation = conv,
                                        text = "Voice message (${formatDuration(done.elapsedMs / 1000L)})",
                                        messageType = MessageType.VOICE,
                                        mediaLocalUri = done.outputPath,
                                        mediaName = "voice_note.m4a",
                                        mediaMimeType = "audio/mp4",
                                        voiceDurationMs = done.elapsedMs,
                                        voiceWaveform = done.amplitudes.map { it.toLong() },
                                    )
                                }
                            },
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = SignalTeal60,
                                contentColor = Color(0xFF0B1220),
                            ),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send voice message")
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        IconButton(
                            onClick = { showAttachments = true },
                            modifier = Modifier.testTag("attach_button"),
                        ) {
                            Icon(Icons.Rounded.AttachFile, contentDescription = "Attach file")
                        }
                        OutlinedTextField(
                            value = draftText,
                            onValueChange = { draftText = it.take(4000) },
                            placeholder = { Text("Message…") },
                            maxLines = 5,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("message_input"),
                        )
                        Spacer(Modifier.width(6.dp))
                        if (draftText.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    val conv = conversation ?: return@IconButton
                                    val editTarget = editingMessage
                                    if (editTarget != null) {
                                        viewModel.editMessage(conv.id, editTarget.id, draftText)
                                        editingMessage = null
                                    } else {
                                        viewModel.sendMessage(
                                            conversation = conv,
                                            text = draftText,
                                            replyTo = replyingTo,
                                        )
                                        replyingTo = null
                                    }
                                    draftText = ""
                                },
                                colors = IconButtonDefaults.iconButtonColors(
                                    containerColor = SignalTeal60,
                                    contentColor = Color(0xFF0B1220),
                                ),
                                modifier = Modifier.testTag("send_message_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send message")
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context, Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) voiceManager.startRecording(locked = true)
                                    else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                colors = IconButtonDefaults.iconButtonColors(
                                    containerColor = SignalIndigo60,
                                    contentColor = Color.White,
                                ),
                                modifier = Modifier.testTag("voice_record_button"),
                            ) {
                                Icon(Icons.Rounded.Mic, contentDescription = "Record voice message")
                            }
                        }
                    }
                }
            }
        }
    }

    // Message Action Sheet (Reply, React, Edit, Delete, Pin, Forward, Bookmark, Copy, Share)
    selectedMessage?.let { msg ->
        val isMine = msg.senderUid == viewModel.currentUserId
        ModalBottomSheet(onDismissRequest = { selectedMessage = null }) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    listOf("👍", "❤️", "😂", "🔥", "🎉", "🙏").forEach { emoji ->
                        Text(
                            text = emoji,
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    viewModel.toggleReaction(conversationId, msg, emoji)
                                    selectedMessage = null
                                }
                                .padding(10.dp),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                SheetActionRow(Icons.AutoMirrored.Rounded.Reply, "Reply") {
                    replyingTo = msg
                    selectedMessage = null
                }
                if (isMine && !msg.deleted) {
                    SheetActionRow(Icons.Rounded.Edit, "Edit") {
                        editingMessage = msg
                        draftText = msg.text
                        selectedMessage = null
                    }
                }
                SheetActionRow(Icons.Rounded.PushPin, if (msg.pinned) "Unpin" else "Pin message") {
                    conversation?.let { viewModel.pinMessage(it, msg) }
                    selectedMessage = null
                }
                SheetActionRow(Icons.Rounded.Bookmark, "Save to bookmarks") {
                    viewModel.bookmarkMessage(msg)
                    selectedMessage = null
                }
                SheetActionRow(Icons.Rounded.ContentCopy, "Copy text") {
                    val cb = context.getSystemService(ClipboardManager::class.java)
                    cb?.setPrimaryClip(ClipData.newPlainText("Connectly message", msg.text))
                    viewModel.emitToast("Copied")
                    selectedMessage = null
                }
                SheetActionRow(Icons.Rounded.Share, "Forward / Share") {
                    showForwardDialog = msg
                    selectedMessage = null
                }
                if (isMine && !msg.deleted) {
                    SheetActionRow(Icons.Rounded.Delete, "Delete for everyone", tint = SignalRose) {
                        viewModel.deleteMessage(conversationId, msg.id)
                        selectedMessage = null
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Attachments Sheet
    if (showAttachments) {
        ModalBottomSheet(onDismissRequest = { showAttachments = false }) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text("Share", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 8.dp))
                Spacer(Modifier.height(12.dp))
                SheetActionRow(Icons.Rounded.Image, "Photo or Video (Photo Picker)") {
                    showAttachments = false
                    photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                }
                SheetActionRow(Icons.Rounded.Description, "Document or PDF") {
                    showAttachments = false
                    docPickerLauncher.launch(arrayOf("*/*"))
                }
                SheetActionRow(Icons.Rounded.LocationOn, "Share location pin") {
                    showAttachments = false
                    showLocationDialog = true
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Forward dialog
    showForwardDialog?.let { msg ->
        AlertDialog(
            onDismissRequest = { showForwardDialog = null },
            title = { Text("Forward message") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, msg.text)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share via"))
                        showForwardDialog = null
                    }) {
                        Text("Share externally…")
                    }
                    allConversations.take(6).forEach { target ->
                        TextButton(
                            onClick = {
                                viewModel.sendMessage(
                                    conversation = target,
                                    text = msg.text,
                                    forwardedFromName = msg.senderName,
                                )
                                viewModel.emitToast("Forwarded to ${target.title}")
                                showForwardDialog = null
                            }
                        ) {
                            Text("→ ${target.title}")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showForwardDialog = null }) { Text("Close") }
            },
        )
    }

    if (showLocationDialog) {
        var label by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showLocationDialog = false },
            title = { Text("Share Location Label") },
            text = {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(120) },
                    label = { Text("Place or meeting point") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        conversation?.let {
                            viewModel.sendMessage(
                                conversation = it,
                                text = label.ifBlank { "Shared location pin" },
                                messageType = MessageType.LOCATION,
                                locationLabel = label.ifBlank { "Meeting point" },
                            )
                        }
                        showLocationDialog = false
                    }
                ) { Text("Send") }
            },
            dismissButton = {
                TextButton(onClick = { showLocationDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    isDark: Boolean,
    showSender: Boolean,
    playbackId: String?,
    isPlaying: Boolean,
    playbackProgress: Float,
    playbackSpeed: Float,
    onLongClick: () -> Unit,
    onToggleVoice: () -> Unit,
    onCycleSpeed: () -> Unit,
) {
    val bg = when {
        isMine && isDark -> OutgoingBubbleDark
        isMine -> OutgoingBubbleLight
        isDark -> IncomingBubbleDark
        else -> IncomingBubbleLight
    }
    val textColor = if (isMine && !isDark) Color(0xFF042F2E) else MaterialTheme.colorScheme.onSurface
    val timeMs = (message.createdAt ?: message.updatedAt)?.toDate()?.time ?: System.currentTimeMillis()
    val groupedReactions = remember(message.reactions) {
        message.reactions.values.groupingBy { it }.eachCount()
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            color = bg,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isMine) 18.dp else 4.dp,
                bottomEnd = if (isMine) 4.dp else 18.dp,
            ),
            tonalElevation = if (isDark) 0.dp else 1.dp,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .combinedClickable(onClick = {}, onLongClick = onLongClick),
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (showSender && !isMine) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelMedium,
                        color = SignalTeal60,
                    )
                }
                if (message.forwardedFromName.isNotBlank()) {
                    Text(
                        text = "Forwarded from ${message.forwardedFromName}",
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = textColor.copy(alpha = 0.7f),
                    )
                }
                if (message.replyPreviewText.isNotBlank()) {
                    Surface(
                        color = textColor.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                            Text(
                                text = message.replySenderName.ifBlank { "Reply" },
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalTeal60,
                            )
                            Text(
                                text = message.replyPreviewText,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                when {
                    message.deleted -> {
                        Text(
                            text = "This message was deleted",
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = FontStyle.Italic,
                            color = textColor.copy(alpha = 0.55f),
                        )
                    }
                    message.typeEnum == MessageType.VOICE -> {
                        val activeThis = playbackId == message.id
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.widthIn(min = 210.dp),
                        ) {
                            IconButton(
                                onClick = onToggleVoice,
                                colors = IconButtonDefaults.iconButtonColors(
                                    containerColor = SignalTeal60,
                                    contentColor = Color(0xFF0B1220),
                                ),
                            ) {
                                Icon(
                                    imageVector = if (activeThis && isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = "Play voice message",
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                WaveformBars(
                                    amplitudes = message.voiceWaveform.map { it.toInt() },
                                    progress = if (activeThis) playbackProgress else 0f,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(24.dp),
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = formatDuration(message.voiceDurationMs / 1000L),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = textColor.copy(alpha = 0.7f),
                                    )
                                    Text(
                                        text = "${playbackSpeed}x",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SignalTeal60,
                                        modifier = Modifier.clickable(onClick = onCycleSpeed),
                                    )
                                }
                            }
                        }
                    }
                    message.typeEnum == MessageType.IMAGE || message.typeEnum == MessageType.VIDEO || message.typeEnum == MessageType.DOCUMENT -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (message.typeEnum == MessageType.IMAGE) Icons.Rounded.Image else Icons.Rounded.Description,
                                contentDescription = null,
                                tint = SignalTeal60,
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = message.mediaName.ifBlank { message.text },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = textColor,
                                )
                                if (message.mediaSizeBytes > 0L) {
                                    Text(
                                        text = formatBytes(message.mediaSizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = textColor.copy(alpha = 0.65f),
                                    )
                                }
                            }
                        }
                    }
                    message.typeEnum == MessageType.LOCATION -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.LocationOn, null, tint = SignalRose)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = message.locationLabel.ifBlank { message.text },
                                style = MaterialTheme.typography.bodyMedium,
                                color = textColor,
                            )
                        }
                    }
                    else -> {
                        val formatted = remember(message.text) {
                            formatMessageRichText(
                                raw = message.text,
                                accentColor = SignalTeal60,
                                codeBgColor = textColor.copy(alpha = 0.12f),
                                linkColor = SignalIndigo60,
                            )
                        }
                        Text(
                            text = formatted,
                            style = MaterialTheme.typography.bodyLarge,
                            color = textColor,
                        )
                    }
                }

                if (groupedReactions.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        groupedReactions.forEach { (emoji, count) ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = textColor.copy(alpha = 0.1f),
                            ) {
                                Text(
                                    text = if (count > 1) "$emoji $count" else emoji,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (message.pinned) {
                        Icon(Icons.Rounded.PushPin, null, tint = textColor.copy(alpha = 0.6f), modifier = Modifier.size(11.dp))
                    }
                    if (message.edited && !message.deleted) {
                        Text(
                            text = "edited",
                            style = MaterialTheme.typography.labelSmall,
                            color = textColor.copy(alpha = 0.6f),
                        )
                    }
                    Text(
                        text = formatClock(timeMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.65f),
                    )
                    if (isMine) {
                        Icon(
                            imageVector = Icons.Rounded.DoneAll,
                            contentDescription = "Read status",
                            tint = if (message.readByUids.size > 1) SignalTeal40 else textColor.copy(alpha = 0.5f),
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}

private fun queryUriMetadata(context: Context, uri: Uri): Pair<String, Long> {
    var name = "attachment"
    var size = 0L
    try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) name = cursor.getString(nameIdx)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
                }
            }
    } catch (_: Exception) {
    }
    return name to size
}
