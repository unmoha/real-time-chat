package com.example.ui.profile

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BillingEntitlement
import com.example.data.model.OnlineState
import com.example.data.model.PrivateUser
import com.example.data.model.SavedMessage
import com.example.data.remote.UiState
import com.example.ui.components.ConnectlyAvatar
import com.example.ui.components.ConnectlyLoadingState
import com.example.ui.theme.SignalAmber80
import com.example.ui.theme.SignalRose
import com.example.ui.theme.SignalTeal60
import com.example.ui.theme.ThemeMode

@Composable
fun ProfileScreen(
    privateUserState: UiState<PrivateUser?>,
    savedMessagesState: UiState<List<SavedMessage>>,
    billingEntitlement: BillingEntitlement = BillingEntitlement(),
    themeMode: ThemeMode,
    dynamicColor: Boolean,
    autoDownloadMedia: Boolean,
    messageNotifications: Boolean,
    callNotifications: Boolean,
    onUpdateProfile: (String, String, String, String) -> Unit,
    onUpdatePrivacy: (Boolean, Boolean, Boolean, Boolean) -> Unit,
    onSetOnlineState: (OnlineState) -> Unit = {},
    onDeleteSavedMessage: (String) -> Unit = {},
    onOpenPlus: () -> Unit = {},
    onThemeModeChanged: (ThemeMode) -> Unit,
    onDynamicColorChanged: (Boolean) -> Unit,
    onAutoDownloadChanged: (Boolean) -> Unit,
    onMessageNotifChanged: (Boolean) -> Unit,
    onCallNotifChanged: (Boolean) -> Unit,
    onOpenSavedMessages: () -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    var showEditDialog by remember { mutableStateOf(false) }
    var selectedPresence by remember { mutableStateOf(OnlineState.ONLINE) }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        when (privateUserState) {
            UiState.Loading -> ConnectlyLoadingState(Modifier.padding(innerPadding))
            is UiState.Error -> {
                Column(Modifier.padding(innerPadding).padding(24.dp)) {
                    Text(privateUserState.message, color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(onClick = onSignOut) { Text(stringResource(R.string.sign_out)) }
                }
            }
            is UiState.Success -> {
                val user = privateUserState.data
                val savedCount = (savedMessagesState as? UiState.Success)?.data?.size ?: 0

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item {
                        Text("Profile & Security", style = MaterialTheme.typography.headlineMedium)
                    }

                    // Identity Card
                    item {
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    ConnectlyAvatar(
                                        name = user?.displayName ?: "Connectly User",
                                        avatarUrl = user?.avatarUrl.orEmpty(),
                                        size = 64.dp,
                                        online = true,
                                    )
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = user?.displayName ?: "Connectly User",
                                            style = MaterialTheme.typography.titleLarge,
                                        )
                                        Text(
                                            text = "@${user?.username ?: "user"}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = SignalTeal60,
                                        )
                                        if (!user?.email.isNullOrBlank()) {
                                            Text(
                                                text = user?.email.orEmpty(),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { showEditDialog = true },
                                        modifier = Modifier.testTag("edit_profile_button"),
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit profile")
                                    }
                                }
                                if (!user?.bio.isNullOrBlank()) {
                                    Spacer(Modifier.height(10.dp))
                                    Text(user?.bio.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                                }
                                Spacer(Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(
                                        onClick = onOpenSavedMessages,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Rounded.Bookmark, null, modifier = Modifier.padding(end = 6.dp))
                                        Text("Saved ($savedCount)")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val share = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, "Message me on Connectly: @${user?.username.orEmpty()}")
                                            }
                                            context.startActivity(Intent.createChooser(share, "Share Connectly profile"))
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(Icons.Rounded.Share, null, modifier = Modifier.padding(end = 6.dp))
                                        Text("Share")
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OnlineState.entries.forEach { st ->
                                        FilterChip(
                                            selected = selectedPresence == st,
                                            onClick = {
                                                selectedPresence = st
                                                onSetOnlineState(st)
                                            },
                                            label = { Text(st.name.lowercase().replaceFirstChar { it.uppercase() }) },
                                            modifier = Modifier.testTag("presence_chip_${st.name.lowercase()}"),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Connectly Plus & Monetization Banner Card
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(
                                    Brush.linearGradient(listOf(Color(0xFF0D7C72), Color(0xFF312E81)))
                                )
                                .clickable(onClick = onOpenPlus)
                                .padding(16.dp)
                                .testTag("open_plus_banner"),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = SignalAmber80, modifier = Modifier.size(28.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (billingEntitlement.active) "Connectly ${billingEntitlement.planEnum.name.replace("_", " ")}" else "Connectly Plus & Teams",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                    )
                                    Text(
                                        text = "Plans, creator monetization & Play Billing setup",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.85f),
                                    )
                                }
                                Icon(Icons.Rounded.ChevronRight, null, tint = Color.White)
                            }
                        }
                    }

                    // Bookmarked Messages Preview
                    val bookmarks = (savedMessagesState as? UiState.Success)?.data.orEmpty()
                    if (bookmarks.isNotEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Saved Bookmarks (${bookmarks.size})", style = MaterialTheme.typography.titleMedium, color = SignalTeal60)
                                    bookmarks.take(4).forEach { bm ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(Icons.Rounded.Bookmark, null, tint = SignalTeal60, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(bm.text.ifBlank { bm.messageType }, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(bm.senderName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            IconButton(onClick = { onDeleteSavedMessage(bm.id) }) {
                                                Icon(Icons.Rounded.Delete, contentDescription = "Remove bookmark", tint = SignalRose, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Privacy Controls
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Privacy & Discovery", style = MaterialTheme.typography.titleMedium, color = SignalTeal60)
                                val lastSeen = user?.showLastSeen ?: true
                                val showPhone = user?.showPhone ?: false
                                val readReceipts = user?.showReadReceipts ?: true
                                val discoverable = user?.discoverable ?: true
                                ToggleRow("Show last seen", lastSeen) {
                                    onUpdatePrivacy(it, showPhone, readReceipts, discoverable)
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                ToggleRow("Show phone number", showPhone) {
                                    onUpdatePrivacy(lastSeen, it, readReceipts, discoverable)
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                ToggleRow("Send read receipts", readReceipts) {
                                    onUpdatePrivacy(lastSeen, showPhone, it, discoverable)
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                ToggleRow("Discoverable in directory", discoverable) {
                                    onUpdatePrivacy(lastSeen, showPhone, readReceipts, it)
                                }
                                if ((user?.blockedUids?.size ?: 0) > 0) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Blocked users: ${user?.blockedUids?.size ?: 0}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    // Appearance & Notifications
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Appearance", style = MaterialTheme.typography.titleMedium, color = SignalTeal60)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ThemeMode.entries.forEach { mode ->
                                        FilterChip(
                                            selected = themeMode == mode,
                                            onClick = { onThemeModeChanged(mode) },
                                            label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                                        )
                                    }
                                }
                                ToggleRow("Android dynamic colors", dynamicColor, onDynamicColorChanged)
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Text("Preferences", style = MaterialTheme.typography.titleMedium, color = SignalTeal60)
                                ToggleRow("Message notifications", messageNotifications, onMessageNotifChanged)
                                ToggleRow("Call notifications", callNotifications, onCallNotifChanged)
                                ToggleRow("Auto-download media", autoDownloadMedia, onAutoDownloadChanged)
                            }
                        }
                    }

                    // Honest Security Disclosure Card
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        ) {
                            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
                                Icon(Icons.Rounded.Lock, null, tint = SignalTeal60)
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text("Transport & Security Status", style = MaterialTheme.typography.titleSmall)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Protected by Google Sign-In, owner-isolated Firestore rules, and TLS transport. " +
                                            "True E2EE (MLS/Signal Protocol), FCM push delivery, and cloud media storage are not configured in this build.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    // Sign Out
                    item {
                        Button(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SignalRose),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("sign_out_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.sign_out))
                        }
                        Spacer(Modifier.height(72.dp))
                    }
                }

                if (showEditDialog && user != null) {
                    EditProfileDialog(
                        user = user,
                        onDismiss = { showEditDialog = false },
                        onSave = { name, username, bio, phone ->
                            onUpdateProfile(name, username, bio, phone)
                            showEditDialog = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun EditProfileDialog(
    user: PrivateUser,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit,
) {
    var displayName by remember { mutableStateOf(user.displayName) }
    var username by remember { mutableStateOf(user.username) }
    var bio by remember { mutableStateOf(user.bio) }
    var phone by remember { mutableStateOf(user.phone) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it.take(80) },
                    label = { Text("Display name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it.take(40) },
                    label = { Text("Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it.take(300) },
                    label = { Text("Bio") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.take(40) },
                    label = { Text("Phone (private by default)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(displayName, username, bio, phone) },
                enabled = displayName.isNotBlank() && username.length >= 2,
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
