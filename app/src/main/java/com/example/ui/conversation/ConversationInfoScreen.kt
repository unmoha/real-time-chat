package com.example.ui.conversation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ChatFolder
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.ConversationKind
import com.example.data.model.MessageType
import com.example.data.remote.UiState
import com.example.ui.ConnectlyViewModel
import com.example.ui.components.ConnectlyAvatar
import com.example.ui.components.ConnectlyLoadingState
import com.example.ui.theme.SignalAmber80
import com.example.ui.theme.SignalIndigo60
import com.example.ui.theme.SignalRose
import com.example.ui.theme.SignalTeal60
import com.example.util.formatBytes

data class ChatWallpaperOption(
    val key: String,
    val label: String,
    val darkColor: Color,
    val lightColor: Color,
)

object ChatWallpapers {
    val options: List<ChatWallpaperOption> = listOf(
        ChatWallpaperOption("obsidian", "Obsidian", Color(0xFF0A0F1A), Color(0xFFF3F6FA)),
        ChatWallpaperOption("deep_teal", "Deep Teal", Color(0xFF082026), Color(0xFFE6F4F3)),
        ChatWallpaperOption("midnight_indigo", "Midnight Indigo", Color(0xFF10152B), Color(0xFFECEFFA)),
        ChatWallpaperOption("warm_slate", "Warm Slate", Color(0xFF1B1917), Color(0xFFF5F1EB)),
        ChatWallpaperOption("clean_porcelain", "Clean Porcelain", Color(0xFF141B24), Color(0xFFFFFFFF)),
    )

    fun colorFor(key: String?, isDark: Boolean): Color {
        val opt = options.firstOrNull { it.key == key } ?: options.first()
        return if (isDark) opt.darkColor else opt.lightColor
    }
}

fun resolveConversationTitle(
    conversation: Conversation,
    currentUserId: String,
    peerNameMap: Map<String, String>,
): String {
    if (conversation.kindEnum == ConversationKind.DIRECT) {
        val otherUid = conversation.memberUids.firstOrNull { it != currentUserId }
        val resolved = otherUid?.let { peerNameMap[it] }
        if (!resolved.isNullOrBlank()) return resolved
    }
    return conversation.title.ifBlank { "Conversation" }
}

private val UrlRegex = Regex("https?://\\S+")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationInfoScreen(
    conversationId: String,
    viewModel: ConnectlyViewModel,
    onBack: () -> Unit,
    onSpaceRemoved: () -> Unit,
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.background.red < 0.2f

    val conversation by viewModel.observeConversation(conversationId)
        .collectAsStateWithLifecycle(initialValue = null)
    val prefsMap by viewModel.chatPreferences.collectAsStateWithLifecycle()
    val pref = prefsMap[conversationId]
    val peerNameMap by viewModel.peerNameMap.collectAsStateWithLifecycle()
    val contactsState by viewModel.contacts.collectAsStateWithLifecycle()
    val profilesState by viewModel.discoverableProfiles.collectAsStateWithLifecycle()

    val isPublic = conversation?.publicChannel == true
    val messagesState by viewModel.observeMessages(conversationId, isPublic)
        .collectAsStateWithLifecycle(initialValue = UiState.Loading)

    var showEditDialog by remember { mutableStateOf(false) }
    var showAddMemberDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var sharedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("info_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Space Info & Analytics") },
            )
        },
    ) { innerPadding ->
        val conv = conversation
        if (conv == null) {
            ConnectlyLoadingState(Modifier.padding(innerPadding))
            return@Scaffold
        }

        val displayTitle = resolveConversationTitle(conv, viewModel.currentUserId, peerNameMap)
        val isAdmin = viewModel.currentUserId in conv.adminUids
        val isOwner = conv.ownerUid == viewModel.currentUserId
        val isManageableSpace = conv.kindEnum != ConversationKind.DIRECT && conv.kindEnum != ConversationKind.SAVED

        val messages = (messagesState as? UiState.Success)?.data.orEmpty()
        val voiceCount = remember(messages) { messages.count { it.typeEnum == MessageType.VOICE && !it.deleted } }
        val pollCount = remember(messages) { messages.count { it.typeEnum == MessageType.POLL && !it.deleted } }
        val totalViews = remember(messages) { messages.sumOf { it.viewCount } }
        val mediaMessages = remember(messages) {
            messages.filter { !it.deleted && (it.typeEnum == MessageType.IMAGE || it.typeEnum == MessageType.VIDEO) }
        }
        val fileMessages = remember(messages) {
            messages.filter { !it.deleted && (it.typeEnum == MessageType.DOCUMENT || it.typeEnum == MessageType.VOICE) }
        }
        val linkMessages = remember(messages) {
            messages.filter { !it.deleted && UrlRegex.containsMatchIn(it.text) }
        }
        val pinnedMessages = remember(messages) {
            messages.filter { !it.deleted && it.pinned }
        }

        val currentFolder = ChatFolder.entries.firstOrNull { it.name == pref?.folder } ?: ChatFolder.ALL
        val currentWallpaper = pref?.wallpaperKey ?: "obsidian"

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Identity Hero Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ConnectlyAvatar(name = displayTitle, avatarUrl = conv.avatarUrl, size = 76.dp)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = "${conv.kindEnum.name.lowercase().replaceFirstChar { it.uppercase() }}" +
                                    if (conv.slowModeSeconds > 0L) " · Slow mode ${conv.slowModeSeconds}s" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        if (conv.description.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = conv.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (conv.inviteCode.isNotBlank()) {
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                ) {
                                    Text(
                                        text = "Invite: #${conv.inviteCode}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = SignalTeal60,
                                    )
                                    IconButton(
                                        onClick = {
                                            val cb = context.getSystemService(ClipboardManager::class.java)
                                            cb?.setPrimaryClip(ClipData.newPlainText("Connectly invite", conv.inviteCode))
                                            viewModel.emitToast("Invite code copied")
                                        },
                                        modifier = Modifier.testTag("copy_invite_button"),
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy invite code")
                                    }
                                    IconButton(
                                        onClick = {
                                            val share = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, "Join $displayTitle on Connectly with invite code #${conv.inviteCode}")
                                            }
                                            context.startActivity(Intent.createChooser(share, "Share invite code"))
                                        },
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = "Share invite code")
                                    }
                                }
                            }
                        }
                        if (isAdmin && isManageableSpace) {
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { showEditDialog = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("edit_space_button"),
                                ) {
                                    Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Edit Space")
                                }
                                OutlinedButton(
                                    onClick = { showAddMemberDialog = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("add_member_button"),
                                ) {
                                    Icon(Icons.Rounded.PersonAdd, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add Member")
                                }
                            }
                        }
                    }
                }
            }

            // Real-Time Analytics Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Analytics, null, tint = SignalTeal60)
                            Spacer(Modifier.width(8.dp))
                            Text("Live Engagement Stats", style = MaterialTheme.typography.titleMedium)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            StatTile("Messages", messages.count { !it.deleted }.toString(), Modifier.weight(1f))
                            StatTile("Voice", voiceCount.toString(), Modifier.weight(1f))
                            StatTile("Polls", pollCount.toString(), Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            StatTile("Views", totalViews.toString(), Modifier.weight(1f))
                            StatTile("Members", conv.subscriberCount.coerceAtLeast(conv.memberUids.size.toLong()).toString(), Modifier.weight(1f))
                            StatTile("Pinned", pinnedMessages.size.toString(), Modifier.weight(1f))
                        }
                    }
                }
            }

            // Chat Wallpaper Picker
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Chat Wallpaper", style = MaterialTheme.typography.titleMedium, color = SignalTeal60)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ChatWallpapers.options.forEach { option ->
                                val selected = currentWallpaper == option.key
                                val swatchColor = if (isDark) option.darkColor else option.lightColor
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(swatchColor)
                                            .border(
                                                width = if (selected) 3.dp else 1.dp,
                                                color = if (selected) SignalTeal60 else MaterialTheme.colorScheme.outline,
                                                shape = CircleShape,
                                            )
                                            .clickable {
                                                viewModel.updateChatPreference(
                                                    conversationId = conv.id,
                                                    muted = pref?.muted ?: false,
                                                    archived = pref?.archived ?: false,
                                                    pinned = pref?.pinned ?: false,
                                                    folder = currentFolder,
                                                    wallpaperKey = option.key,
                                                )
                                                viewModel.emitToast("Wallpaper set to ${option.label}")
                                            }
                                            .testTag("wallpaper_${option.key}"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (selected) {
                                            Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = SignalTeal60, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(option.label.substringBefore(" "), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text("Quick Controls", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = pref?.muted == true,
                                onClick = {
                                    viewModel.updateChatPreference(conv.id, !(pref?.muted ?: false), pref?.archived ?: false, pref?.pinned ?: false, currentFolder, currentWallpaper)
                                },
                                label = { Text("Mute") },
                                leadingIcon = { Icon(Icons.Rounded.NotificationsOff, null, modifier = Modifier.size(16.dp)) },
                            )
                            FilterChip(
                                selected = pref?.pinned == true,
                                onClick = {
                                    viewModel.updateChatPreference(conv.id, pref?.muted ?: false, pref?.archived ?: false, !(pref?.pinned ?: false), currentFolder, currentWallpaper)
                                },
                                label = { Text("Pin") },
                                leadingIcon = { Icon(Icons.Rounded.PushPin, null, modifier = Modifier.size(16.dp)) },
                            )
                            FilterChip(
                                selected = pref?.archived == true,
                                onClick = {
                                    viewModel.updateChatPreference(conv.id, pref?.muted ?: false, !(pref?.archived ?: false), pref?.pinned ?: false, currentFolder, currentWallpaper)
                                },
                                label = { Text("Archive") },
                                leadingIcon = { Icon(Icons.Rounded.Archive, null, modifier = Modifier.size(16.dp)) },
                            )
                        }
                        Text("Assign Folder", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(ChatFolder.ALL, ChatFolder.PERSONAL, ChatFolder.GROUPS, ChatFolder.CHANNELS, ChatFolder.WORK).forEach { folder ->
                                FilterChip(
                                    selected = currentFolder == folder,
                                    onClick = {
                                        viewModel.updateChatPreference(conv.id, pref?.muted ?: false, pref?.archived ?: false, pref?.pinned ?: false, folder, currentWallpaper)
                                    },
                                    label = { Text(folder.name.lowercase().replaceFirstChar { it.uppercase() }) },
                                )
                            }
                        }
                    }
                }
            }

            // Members List
            if (isManageableSpace) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Members (${conv.memberUids.size})", style = MaterialTheme.typography.titleMedium, color = SignalTeal60)
                            conv.memberUids.forEach { memberUid ->
                                val memberName = when {
                                    memberUid == viewModel.currentUserId -> "You"
                                    else -> peerNameMap[memberUid] ?: "User ${memberUid.take(6)}"
                                }
                                val memberIsAdmin = memberUid in conv.adminUids
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ConnectlyAvatar(name = memberName, size = 36.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(memberName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        if (memberIsAdmin) {
                                            Text(
                                                text = if (memberUid == conv.ownerUid) "Owner" else "Admin",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SignalIndigo60,
                                            )
                                        }
                                    }
                                    if (isAdmin && memberUid != conv.ownerUid && memberUid != viewModel.currentUserId) {
                                        IconButton(onClick = { viewModel.removeMemberFromConversation(conv, memberUid) }) {
                                            Icon(Icons.Rounded.PersonRemove, contentDescription = "Remove member", tint = SignalRose)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Shared Media / Files / Links / Pinned Tabs
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(modifier = Modifier.padding(bottom = 12.dp)) {
                        val tabs = listOf(
                            "Media (${mediaMessages.size})",
                            "Files (${fileMessages.size})",
                            "Links (${linkMessages.size})",
                            "Pinned (${pinnedMessages.size})",
                        )
                        TabRow(selectedTabIndex = sharedTab) {
                            tabs.forEachIndexed { idx, label ->
                                Tab(
                                    selected = sharedTab == idx,
                                    onClick = { sharedTab = idx },
                                    text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium) },
                                )
                            }
                        }
                        val activeList: List<ChatMessage> = when (sharedTab) {
                            0 -> mediaMessages
                            1 -> fileMessages
                            2 -> linkMessages
                            else -> pinnedMessages
                        }
                        if (activeList.isEmpty()) {
                            Text(
                                text = "Nothing shared in this tab yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        } else {
                            activeList.take(15).forEach { msg ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val icon = when (sharedTab) {
                                        0 -> Icons.Rounded.Image
                                        1 -> Icons.Rounded.Description
                                        2 -> Icons.Rounded.Link
                                        else -> Icons.Rounded.PushPin
                                    }
                                    Icon(icon, null, tint = SignalTeal60, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = msg.mediaName.ifBlank { msg.text },
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = buildString {
                                                append(msg.senderName)
                                                if (msg.mediaSizeBytes > 0L) append(" · ${formatBytes(msg.mediaSizeBytes)}")
                                                if (msg.viewCount > 0L) append(" · ${msg.viewCount} views")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Danger Zone: Leave or Delete Space
            if (isManageableSpace) {
                item {
                    if (isOwner) {
                        Button(
                            onClick = { showDeleteConfirm = true },
                            colors = ButtonDefaults.buttonColors(containerColor = SignalRose),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("delete_space_button"),
                        ) {
                            Icon(Icons.Rounded.Delete, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Delete ${conv.kindEnum.name.lowercase().replaceFirstChar { it.uppercase() }}")
                        }
                    } else if (viewModel.currentUserId in conv.memberUids) {
                        OutlinedButton(
                            onClick = { viewModel.removeMemberFromConversation(conv, viewModel.currentUserId, onSpaceRemoved) },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = SignalRose),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("leave_space_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ExitToApp, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Leave ${conv.kindEnum.name.lowercase().replaceFirstChar { it.uppercase() }}")
                        }
                    }
                    Spacer(Modifier.height(48.dp))
                }
            }
        }

        if (showEditDialog) {
            var title by remember { mutableStateOf(conv.title) }
            var description by remember { mutableStateOf(conv.description) }
            var slowMode by remember { mutableLongStateOf(conv.slowModeSeconds) }
            AlertDialog(
                onDismissRequest = { showEditDialog = false },
                title = { Text("Edit Space Details") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it.take(100) },
                            label = { Text("Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it.take(500) },
                            label = { Text("Description") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text("Slow Mode", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(0L, 10L, 30L, 60L).forEach { sec ->
                                FilterChip(
                                    selected = slowMode == sec,
                                    onClick = { slowMode = sec },
                                    label = { Text(if (sec == 0L) "Off" else "${sec}s") },
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            viewModel.updateConversationDetails(conv.id, title, description, slowMode)
                            showEditDialog = false
                        },
                        enabled = title.isNotBlank(),
                    ) { Text("Save") }
                },
                dismissButton = {
                    TextButton(onClick = { showEditDialog = false }) { Text("Cancel") }
                },
            )
        }

        if (showAddMemberDialog) {
            val savedContacts = (contactsState as? UiState.Success)?.data.orEmpty()
                .map { it.contactUid to it.nickname.ifBlank { it.displayName } }
            val discovered = (profilesState as? UiState.Success)?.data.orEmpty()
                .map { it.uid to it.displayName }
            val candidates = (savedContacts + discovered).distinctBy { it.first }
                .filter { it.first.isNotBlank() && it.first !in conv.memberUids }

            AlertDialog(
                onDismissRequest = { showAddMemberDialog = false },
                title = { Text("Add Member") },
                text = {
                    if (candidates.isEmpty()) {
                        Text("Everyone in your contacts and directory is already in this space.")
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            candidates.take(10).forEach { (uid, name) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            viewModel.addMemberToConversation(conv, uid)
                                            showAddMemberDialog = false
                                        }
                                        .padding(horizontal = 8.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ConnectlyAvatar(name = name, size = 34.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text(name, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showAddMemberDialog = false }) { Text("Close") }
                },
            )
        }

        if (showDeleteConfirm) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                title = { Text("Delete ${displayTitle}?") },
                text = { Text("This removes the space record permanently for all members.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showDeleteConfirm = false
                            viewModel.deleteConversation(conv.id, onSpaceRemoved)
                        },
                    ) { Text("Delete", color = SignalRose) }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
                },
            )
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.padding(horizontal = 4.dp),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = SignalTeal60)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
