package com.example.ui.communities

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Conversation
import com.example.data.model.ConversationKind
import com.example.data.remote.UiState
import com.example.ui.components.ConnectlyAvatar
import com.example.ui.components.ConnectlyEmptyState
import com.example.ui.components.ConnectlyErrorState
import com.example.ui.components.ConnectlyLoadingState
import com.example.ui.theme.SignalIndigo60
import com.example.ui.theme.SignalTeal60

@Composable
fun CommunitiesScreen(
    conversationsState: UiState<List<Conversation>>,
    publicChannelsState: UiState<List<Conversation>>,
    publicCommunitiesState: UiState<List<Conversation>>,
    currentUserId: String,
    onOpenConversation: (String) -> Unit,
    onToggleSubscribe: (Conversation) -> Unit,
    onCreateSpace: (ConversationKind, String, String, Boolean) -> Unit,
    onJoinByInviteCode: (String) -> Unit = {},
) {
    var showCreate by remember { mutableStateOf(false) }
    var showJoinByCode by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreate = true },
                containerColor = SignalIndigo60,
                contentColor = Color.White,
                modifier = Modifier.testTag("create_space_fab"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Create group or channel")
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Communities",
                    style = MaterialTheme.typography.headlineMedium,
                )
                OutlinedButton(
                    onClick = { showJoinByCode = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("join_invite_code_button"),
                ) {
                    Icon(Icons.Rounded.Tag, null, modifier = Modifier.padding(end = 4.dp))
                    Text("Join Code")
                }
            }

            val mySpaces = (conversationsState as? UiState.Success)?.data
                ?.filter { it.kindEnum == ConversationKind.GROUP || it.kindEnum == ConversationKind.CHANNEL || it.kindEnum == ConversationKind.COMMUNITY }
                .orEmpty()
            val discoveredChannels = (publicChannelsState as? UiState.Success)?.data.orEmpty()
            val discoveredCommunities = (publicCommunitiesState as? UiState.Success)?.data.orEmpty()
            val combinedDiscover = (discoveredCommunities + discoveredChannels).distinctBy { it.id }

            when {
                conversationsState is UiState.Loading && publicChannelsState is UiState.Loading -> ConnectlyLoadingState()
                conversationsState is UiState.Error -> ConnectlyErrorState(conversationsState.message)
                mySpaces.isEmpty() && combinedDiscover.isEmpty() -> {
                    ConnectlyEmptyState(
                        icon = Icons.Rounded.Hub,
                        title = stringResource(R.string.empty_communities_title),
                        body = stringResource(R.string.empty_communities_body),
                        actionLabel = "Create Group or Channel",
                        onAction = { showCreate = true },
                    )
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (mySpaces.isNotEmpty()) {
                            item(key = "hdr_mine") {
                                Text(
                                    text = "Your Spaces",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SignalTeal60,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                                )
                            }
                            items(mySpaces, key = { "mine_${it.id}" }) { space ->
                                SpaceCard(
                                    conversation = space,
                                    isMember = currentUserId in space.memberUids,
                                    onOpen = { onOpenConversation(space.id) },
                                    onToggleSubscribe = { onToggleSubscribe(space) },
                                )
                            }
                        }

                        if (combinedDiscover.isNotEmpty()) {
                            item(key = "hdr_discover") {
                                Text(
                                    text = "Discover Public Channels & Communities",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SignalIndigo60,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                                )
                            }
                            items(combinedDiscover, key = { "pub_${it.id}" }) { space ->
                                SpaceCard(
                                    conversation = space,
                                    isMember = currentUserId in space.memberUids,
                                    onOpen = { onOpenConversation(space.id) },
                                    onToggleSubscribe = { onToggleSubscribe(space) },
                                )
                            }
                        }
                        item { Spacer(Modifier.height(80.dp)) }
                    }
                }
            }
        }
    }

    if (showCreate) {
        CreateSpaceDialog(
            onDismiss = { showCreate = false },
            onCreate = { kind, title, desc, isPublic ->
                onCreateSpace(kind, title, desc, isPublic)
                showCreate = false
            },
        )
    }

    if (showJoinByCode) {
        var code by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJoinByCode = false },
            title = { Text("Join by Invite Code") },
            text = {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.take(20) },
                    label = { Text("Enter #CODE") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("invite_code_input"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onJoinByInviteCode(code)
                        showJoinByCode = false
                    },
                    enabled = code.trim().length >= 4,
                    modifier = Modifier.testTag("invite_code_confirm"),
                ) { Text("Join") }
            },
            dismissButton = {
                TextButton(onClick = { showJoinByCode = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SpaceCard(
    conversation: Conversation,
    isMember: Boolean,
    onOpen: () -> Unit,
    onToggleSubscribe: () -> Unit,
) {
    val icon = when (conversation.kindEnum) {
        ConversationKind.CHANNEL -> Icons.Rounded.Campaign
        ConversationKind.COMMUNITY -> Icons.Rounded.Hub
        else -> Icons.Rounded.Group
    }
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ConnectlyAvatar(name = conversation.title, size = 48.dp, accentIcon = icon)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(conversation.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (conversation.description.isNotBlank()) {
                    Text(
                        text = conversation.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${conversation.kindEnum.name.lowercase().replaceFirstChar { it.uppercase() }} · ${conversation.subscriberCount} members" +
                        if (conversation.inviteCode.isNotBlank()) " · #${conversation.inviteCode}" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = SignalTeal60,
                )
            }
            if (conversation.publicChannel) {
                Spacer(Modifier.width(8.dp))
                if (isMember) {
                    OutlinedButton(onClick = onToggleSubscribe, shape = RoundedCornerShape(12.dp)) {
                        Text("Joined")
                    }
                } else {
                    Button(onClick = onToggleSubscribe, shape = RoundedCornerShape(12.dp)) {
                        Text("Join")
                    }
                }
            }
        }
    }
}

@Composable
fun CreateSpaceDialog(
    onDismiss: () -> Unit,
    onCreate: (ConversationKind, String, String, Boolean) -> Unit,
) {
    var selectedKind by remember { mutableStateOf(ConversationKind.GROUP) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var isPublic by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Space") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(ConversationKind.GROUP, ConversationKind.CHANNEL, ConversationKind.COMMUNITY).forEach { kind ->
                        FilterChip(
                            selected = selectedKind == kind,
                            onClick = { selectedKind = kind },
                            label = { Text(kind.name.lowercase().replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(100) },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("space_title_input"),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(500) },
                    label = { Text("Description") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (selectedKind != ConversationKind.GROUP) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Publicly discoverable", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = isPublic, onCheckedChange = { isPublic = it })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (title.isNotBlank()) onCreate(selectedKind, title, description, isPublic)
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("space_create_confirm"),
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
