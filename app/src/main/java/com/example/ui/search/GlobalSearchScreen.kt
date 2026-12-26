package com.example.ui.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Conversation
import com.example.data.model.PublicProfile
import com.example.ui.components.ConnectlyAvatar
import com.example.ui.components.ConnectlyEmptyState
import com.example.ui.conversation.resolveConversationTitle
import com.example.ui.theme.SignalTeal60

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalSearchScreen(
    conversations: List<Conversation>,
    publicChannels: List<Conversation>,
    profiles: List<PublicProfile>,
    currentUserId: String = "",
    peerNameMap: Map<String, String> = emptyMap(),
    onBack: () -> Unit,
    onOpenConversation: (String) -> Unit,
    onOpenProfile: (PublicProfile) -> Unit,
) {
    BackHandler { onBack() }
    var query by remember { mutableStateOf("") }

    val matchingChats = remember(conversations, publicChannels, query, currentUserId, peerNameMap) {
        val pool = (conversations + publicChannels).distinctBy { it.id }
        if (query.isBlank()) pool.take(10)
        else pool.filter {
            val resolved = resolveConversationTitle(it, currentUserId, peerNameMap)
            resolved.contains(query, true) ||
                it.title.contains(query, true) ||
                it.description.contains(query, true) ||
                it.inviteCode.contains(query, true) ||
                it.lastMessageText.contains(query, true)
        }
    }
    val matchingUsers = remember(profiles, query) {
        if (query.isBlank()) profiles.take(10)
        else profiles.filter {
            it.displayName.contains(query, true) ||
                it.username.contains(query, true)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(stringResource(R.string.search_hint)) },
                        singleLine = true,
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
            )
        },
    ) { innerPadding ->
        if (matchingChats.isEmpty() && matchingUsers.isEmpty()) {
            ConnectlyEmptyState(
                icon = Icons.Rounded.Search,
                title = "No results",
                body = "Try searching by display name, @username, or channel title.",
                modifier = Modifier.padding(innerPadding),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(bottom = 32.dp),
            ) {
                if (matchingChats.isNotEmpty()) {
                    item(key = "hdr_chats") {
                        Text(
                            text = "Chats, Groups & Channels",
                            style = MaterialTheme.typography.labelLarge,
                            color = SignalTeal60,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        )
                    }
                    items(matchingChats, key = { "c_${it.id}" }) { conv ->
                        val displayTitle = resolveConversationTitle(conv, currentUserId, peerNameMap)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenConversation(conv.id) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ConnectlyAvatar(name = displayTitle, size = 44.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(displayTitle, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = conv.lastMessageText.ifBlank { conv.description },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(start = 72.dp, end = 16.dp))
                    }
                }
                if (matchingUsers.isNotEmpty()) {
                    item(key = "hdr_people") {
                        Text(
                            text = "People",
                            style = MaterialTheme.typography.labelLarge,
                            color = SignalTeal60,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        )
                    }
                    items(matchingUsers, key = { "u_${it.uid}" }) { profile ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenProfile(profile) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ConnectlyAvatar(name = profile.displayName, size = 44.dp)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(profile.displayName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "@${profile.username}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(start = 72.dp, end = 16.dp))
                    }
                }
            }
        }
    }
}
