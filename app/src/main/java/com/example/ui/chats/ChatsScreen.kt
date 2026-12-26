package com.example.ui.chats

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ChatFolder
import com.example.data.model.ChatPreference
import com.example.data.model.Conversation
import com.example.data.model.ConversationKind
import com.example.data.model.StoryItem
import com.example.data.remote.UiState
import com.example.ui.components.ConnectlyAvatar
import com.example.ui.components.ConnectlyEmptyState
import com.example.ui.components.ConnectlyErrorState
import com.example.ui.components.ConnectlyLoadingState
import com.example.ui.conversation.resolveConversationTitle
import com.example.ui.theme.SignalAmber80
import com.example.ui.theme.SignalIndigo60
import com.example.ui.theme.SignalTeal60
import com.example.util.formatShortTime

@Composable
fun ChatsScreen(
    conversationsState: UiState<List<Conversation>>,
    storiesState: UiState<List<StoryItem>>,
    preferences: Map<String, ChatPreference>,
    peerNameMap: Map<String, String> = emptyMap(),
    selectedFolder: ChatFolder,
    currentUserId: String,
    onFolderSelected: (ChatFolder) -> Unit,
    onOpenConversation: (String) -> Unit,
    onOpenSavedMessages: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenNewSpaceDialog: () -> Unit,
    onPublishStory: (String, String) -> Unit,
    onStoryViewed: (StoryItem) -> Unit,
) {
    var showStoryComposer by remember { mutableStateOf(false) }
    var viewingStory by remember { mutableStateOf<StoryItem?>(null) }
    var mutedOnly by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onOpenNewSpaceDialog,
                containerColor = SignalTeal60,
                contentColor = Color(0xFF0B1220),
                modifier = Modifier.testTag("new_chat_fab"),
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = "New chat or space")
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Connectly",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenSavedMessages,
                        modifier = Modifier.testTag("saved_messages_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bookmark,
                            contentDescription = "Saved Messages",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier.testTag("global_search_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Global Search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Stories strip
            val stories = (storiesState as? UiState.Success)?.data.orEmpty()
            StoriesStrip(
                stories = stories,
                currentUserId = currentUserId,
                onAddStory = { showStoryComposer = true },
                onViewStory = { story ->
                    viewingStory = story
                    onStoryViewed(story)
                },
            )

            // Folder filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChatFolder.entries.forEach { folder ->
                    val label = folder.name.lowercase().replaceFirstChar { it.uppercase() }
                    FilterChip(
                        selected = selectedFolder == folder && !mutedOnly,
                        onClick = {
                            mutedOnly = false
                            onFolderSelected(folder)
                        },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        modifier = Modifier.testTag("folder_chip_${folder.name.lowercase()}"),
                    )
                }
                FilterChip(
                    selected = mutedOnly,
                    onClick = { mutedOnly = !mutedOnly },
                    label = { Text("Muted") },
                    leadingIcon = { Icon(Icons.Rounded.NotificationsOff, null, modifier = Modifier.size(16.dp)) },
                    modifier = Modifier.testTag("folder_chip_muted"),
                )
            }

            when (conversationsState) {
                UiState.Loading -> ConnectlyLoadingState()
                is UiState.Error -> ConnectlyErrorState(conversationsState.message)
                is UiState.Success -> {
                    val filtered = remember(conversationsState.data, preferences, selectedFolder, mutedOnly) {
                        conversationsState.data
                            .filter { conv ->
                                val pref = preferences[conv.id]
                                val isArchived = pref?.archived == true
                                if (mutedOnly) {
                                    pref?.muted == true
                                } else {
                                    when (selectedFolder) {
                                        ChatFolder.ALL -> !isArchived
                                        ChatFolder.ARCHIVE -> isArchived
                                        ChatFolder.PERSONAL -> !isArchived && (conv.kindEnum == ConversationKind.DIRECT || conv.kindEnum == ConversationKind.SAVED)
                                        ChatFolder.GROUPS -> !isArchived && (conv.kindEnum == ConversationKind.GROUP || conv.kindEnum == ConversationKind.COMMUNITY)
                                        ChatFolder.CHANNELS -> !isArchived && conv.kindEnum == ConversationKind.CHANNEL
                                        ChatFolder.WORK -> !isArchived && pref?.folder == ChatFolder.WORK.name
                                    }
                                }
                            }
                            .sortedByDescending { if (preferences[it.id]?.pinned == true) 1 else 0 }
                    }

                    if (filtered.isEmpty()) {
                        ConnectlyEmptyState(
                            icon = Icons.Rounded.Forum,
                            title = if (mutedOnly) "No muted chats" else stringResource(R.string.empty_chats_title),
                            body = if (mutedOnly) "Chats you mute appear here." else stringResource(R.string.empty_chats_body),
                            actionLabel = if (mutedOnly) "Show All" else "New Chat / Space",
                            onAction = if (mutedOnly) ({ mutedOnly = false }) else onOpenNewSpaceDialog,
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 96.dp),
                        ) {
                            items(filtered, key = { it.id }) { conv ->
                                val resolvedTitle = resolveConversationTitle(conv, currentUserId, peerNameMap)
                                ConversationRow(
                                    conversation = conv,
                                    displayTitle = resolvedTitle,
                                    pref = preferences[conv.id],
                                    onClick = { onOpenConversation(conv.id) },
                                )
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 84.dp, end = 16.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showStoryComposer) {
        PublishStoryDialog(
            onDismiss = { showStoryComposer = false },
            onPublish = { caption, bgHex ->
                onPublishStory(caption, bgHex)
                showStoryComposer = false
            },
        )
    }

    viewingStory?.let { story ->
        val bg = try {
            Color(android.graphics.Color.parseColor(story.backgroundHex))
        } catch (_: Exception) {
            SignalTeal60
        }
        AlertDialog(
            onDismissRequest = { viewingStory = null },
            containerColor = bg,
            title = {
                Text(
                    text = story.authorName,
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Column {
                    Text(
                        text = story.caption,
                        color = Color.White,
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "${story.viewerUids.size} views · Expires in 24h",
                        color = Color.White.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { viewingStory = null }) {
                    Text("Close", color = Color.White)
                }
            },
        )
    }
}

@Composable
private fun StoriesStrip(
    stories: List<StoryItem>,
    currentUserId: String,
    onAddStory: () -> Unit,
    onViewStory: (StoryItem) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "add_story") {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(64.dp)
                    .clickable(onClick = onAddStory)
                    .testTag("add_story_button"),
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(2.dp, SignalTeal60.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add story",
                        tint = SignalTeal60,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Your story",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        items(stories, key = { it.id }) { story ->
            val seen = currentUserId in story.viewerUids
            val ring = if (seen) {
                Brush.linearGradient(listOf(MaterialTheme.colorScheme.outline, MaterialTheme.colorScheme.outline))
            } else {
                Brush.linearGradient(listOf(SignalTeal60, SignalIndigo60))
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(64.dp)
                    .clickable { onViewStory(story) },
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .border(2.5.dp, ring, CircleShape)
                        .padding(3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ConnectlyAvatar(name = story.authorName, size = 46.dp)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = story.authorName.substringBefore(" "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ConversationRow(
    conversation: Conversation,
    displayTitle: String,
    pref: ChatPreference?,
    onClick: () -> Unit,
) {
    val icon = when (conversation.kindEnum) {
        ConversationKind.GROUP -> Icons.Rounded.Group
        ConversationKind.CHANNEL -> Icons.Rounded.Campaign
        ConversationKind.COMMUNITY -> Icons.Rounded.Hub
        ConversationKind.SAVED -> Icons.Rounded.Bookmark
        ConversationKind.DIRECT -> null
    }
    val timeMs = (conversation.lastMessageAt ?: conversation.updatedAt ?: conversation.createdAt)?.toDate()?.time
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("conversation_row_${conversation.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ConnectlyAvatar(
            name = displayTitle,
            avatarUrl = conversation.avatarUrl,
            size = 54.dp,
            accentIcon = icon,
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (timeMs != null) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatShortTime(timeMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = conversation.lastMessageText.ifBlank { conversation.description.ifBlank { "No messages yet" } },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (pref?.muted == true) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.NotificationsOff,
                        contentDescription = "Muted",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                }
                if (pref?.pinned == true) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = "Pinned",
                        tint = SignalAmber80,
                        modifier = Modifier.size(15.dp),
                    )
                }
                if (pref?.archived == true) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.Archive,
                        contentDescription = "Archived",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
            if (conversation.kindEnum != ConversationKind.DIRECT && conversation.kindEnum != ConversationKind.SAVED) {
                Spacer(Modifier.height(3.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        text = "${conversation.kindEnum.name.lowercase().replaceFirstChar { it.uppercase() }} · ${conversation.subscriberCount} members",
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalTeal60,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PublishStoryDialog(
    onDismiss: () -> Unit,
    onPublish: (String, String) -> Unit,
) {
    var caption by remember { mutableStateOf("") }
    val palette = listOf("#0D7C72", "#4338CA", "#0F172A", "#B45309", "#9F1239")
    var selectedColor by remember { mutableStateOf(palette.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Publish Story") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it.take(500) },
                    label = { Text("Share an update (24h)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    palette.forEach { hex ->
                        val c = Color(android.graphics.Color.parseColor(hex))
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (selectedColor == hex) 3.dp else 1.dp,
                                    color = if (selectedColor == hex) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape,
                                )
                                .clickable { selectedColor = hex },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (caption.isNotBlank()) onPublish(caption, selectedColor) },
                enabled = caption.isNotBlank(),
            ) {
                Text("Publish", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
