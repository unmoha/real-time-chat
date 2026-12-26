package com.example.ui.contacts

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
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ContactEntry
import com.example.data.model.OnlineState
import com.example.data.model.PublicProfile
import com.example.data.remote.UiState
import com.example.ui.components.ConnectlyAvatar
import com.example.ui.components.ConnectlyEmptyState
import com.example.ui.components.ConnectlyErrorState
import com.example.ui.components.ConnectlyLoadingState
import com.example.ui.theme.SignalRose
import com.example.ui.theme.SignalTeal60

@Composable
fun ContactsScreen(
    contactsState: UiState<List<ContactEntry>>,
    profilesState: UiState<List<PublicProfile>>,
    blockedUids: List<String>,
    onStartChat: (PublicProfile) -> Unit,
    onCallUser: (PublicProfile) -> Unit,
    onSaveContact: (PublicProfile) -> Unit,
    onRemoveContact: (String) -> Unit,
    onToggleBlock: (String, Boolean) -> Unit,
) {
    var query by remember { mutableStateOf("") }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Text(
                text = "Contacts",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search people by name or @username") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("contacts_search_input"),
            )
            Spacer(Modifier.height(8.dp))

            val savedUids = (contactsState as? UiState.Success)?.data?.map { it.contactUid }?.toSet().orEmpty()

            when (profilesState) {
                UiState.Loading -> ConnectlyLoadingState()
                is UiState.Error -> ConnectlyErrorState(profilesState.message)
                is UiState.Success -> {
                    val savedContacts = (contactsState as? UiState.Success)?.data.orEmpty()
                        .filter {
                            query.isBlank() ||
                                it.displayName.contains(query, true) ||
                                it.username.contains(query, true)
                        }
                    val discovered = profilesState.data
                        .filter {
                            query.isBlank() ||
                                it.displayName.contains(query, true) ||
                                it.username.contains(query, true)
                        }

                    if (savedContacts.isEmpty() && discovered.isEmpty()) {
                        ConnectlyEmptyState(
                            icon = Icons.Rounded.People,
                            title = stringResource(R.string.empty_contacts_title),
                            body = stringResource(R.string.empty_contacts_body),
                        )
                    } else {
                        LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                            if (savedContacts.isNotEmpty()) {
                                item(key = "header_saved") {
                                    Text(
                                        text = "Saved Contacts (${savedContacts.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = SignalTeal60,
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                                    )
                                }
                                items(savedContacts, key = { "saved_${it.contactUid}" }) { entry ->
                                    val profile = PublicProfile(
                                        uid = entry.contactUid,
                                        displayName = entry.displayName,
                                        username = entry.username,
                                        avatarUrl = entry.avatarUrl,
                                    )
                                    val blocked = entry.contactUid in blockedUids
                                    PersonRow(
                                        name = entry.displayName,
                                        username = entry.username,
                                        avatarUrl = entry.avatarUrl,
                                        online = false,
                                        isSaved = true,
                                        isBlocked = blocked,
                                        onClick = { onStartChat(profile) },
                                        onCall = { onCallUser(profile) },
                                        onToggleSave = { onRemoveContact(entry.contactUid) },
                                        onToggleBlock = { onToggleBlock(entry.contactUid, blocked) },
                                    )
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 78.dp, end = 16.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                    )
                                }
                            }

                            if (discovered.isNotEmpty()) {
                                item(key = "header_directory") {
                                    Text(
                                        text = "Directory",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = SignalTeal60,
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                                    )
                                }
                                items(discovered, key = { "dir_${it.uid}" }) { profile ->
                                    val blocked = profile.uid in blockedUids
                                    val saved = profile.uid in savedUids
                                    PersonRow(
                                        name = profile.displayName,
                                        username = profile.username,
                                        avatarUrl = profile.avatarUrl,
                                        online = profile.onlineState == OnlineState.ONLINE.name,
                                        isSaved = saved,
                                        isBlocked = blocked,
                                        onClick = { onStartChat(profile) },
                                        onCall = { onCallUser(profile) },
                                        onToggleSave = {
                                            if (saved) onRemoveContact(profile.uid) else onSaveContact(profile)
                                        },
                                        onToggleBlock = { onToggleBlock(profile.uid, blocked) },
                                    )
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 78.dp, end = 16.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonRow(
    name: String,
    username: String,
    avatarUrl: String,
    online: Boolean,
    isSaved: Boolean,
    isBlocked: Boolean,
    onClick: () -> Unit,
    onCall: () -> Unit,
    onToggleSave: () -> Unit,
    onToggleBlock: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ConnectlyAvatar(name = name, avatarUrl = avatarUrl, size = 48.dp, online = online)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleMedium)
            Text(
                text = if (isBlocked) "@$username · Blocked" else "@$username",
                style = MaterialTheme.typography.bodySmall,
                color = if (isBlocked) SignalRose else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
            IconButton(onClick = onClick) {
                Icon(Icons.Rounded.Chat, contentDescription = "Message", tint = SignalTeal60)
            }
            IconButton(onClick = onCall) {
                Icon(Icons.Rounded.Call, contentDescription = "Call")
            }
            IconButton(onClick = onToggleSave) {
                Icon(
                    imageVector = if (isSaved) Icons.Rounded.PersonRemove else Icons.Rounded.PersonAdd,
                    contentDescription = if (isSaved) "Remove contact" else "Save contact",
                )
            }
            IconButton(onClick = onToggleBlock) {
                Icon(
                    imageVector = Icons.Rounded.Block,
                    contentDescription = if (isBlocked) "Unblock" else "Block",
                    tint = if (isBlocked) SignalRose else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
