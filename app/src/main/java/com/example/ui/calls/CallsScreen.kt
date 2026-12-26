package com.example.ui.calls

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CallRecord
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.remote.UiState
import com.example.rtc.RtcTransportStatus
import com.example.ui.components.ConnectlyAvatar
import com.example.ui.components.ConnectlyEmptyState
import com.example.ui.components.ConnectlyErrorState
import com.example.ui.components.ConnectlyLoadingState
import com.example.ui.theme.SignalRose
import com.example.ui.theme.SignalTeal60
import com.example.util.formatDuration
import com.example.util.formatShortTime

@Composable
fun CallsScreen(
    callsState: UiState<List<CallRecord>>,
    currentUserId: String,
    rtcStatus: RtcTransportStatus,
    onRedial: (CallRecord) -> Unit,
    onOpenCall: (String) -> Unit,
) {
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Text(
                text = "Calls",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            )

            // Honest RTC infrastructure disclosure banner
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = SignalTeal60,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = rtcStatus.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            when (callsState) {
                UiState.Loading -> ConnectlyLoadingState()
                is UiState.Error -> ConnectlyErrorState(callsState.message)
                is UiState.Success -> {
                    if (callsState.data.isEmpty()) {
                        ConnectlyEmptyState(
                            icon = Icons.Rounded.Call,
                            title = stringResource(R.string.empty_calls_title),
                            body = stringResource(R.string.empty_calls_body),
                        )
                    } else {
                        LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                            items(callsState.data, key = { it.id }) { call ->
                                val outgoing = call.callerUid == currentUserId
                                val peerName = if (outgoing) call.calleeName else call.callerName
                                val missed = call.statusEnum == CallStatus.MISSED || call.statusEnum == CallStatus.REJECTED
                                val isVideo = call.callTypeEnum == CallType.VIDEO || call.callTypeEnum == CallType.GROUP_VIDEO
                                val timeMs = (call.createdAt ?: call.updatedAt)?.toDate()?.time ?: System.currentTimeMillis()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ConnectlyAvatar(name = peerName, size = 48.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(peerName, style = MaterialTheme.typography.titleMedium)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = when {
                                                    missed -> Icons.AutoMirrored.Rounded.CallMissed
                                                    outgoing -> Icons.AutoMirrored.Rounded.CallMade
                                                    else -> Icons.AutoMirrored.Rounded.CallReceived
                                                },
                                                contentDescription = null,
                                                tint = if (missed) SignalRose else SignalTeal60,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = "${call.statusEnum.name.lowercase().replaceFirstChar { it.uppercase() }} · " +
                                                    (if (call.durationSeconds > 0L) "${formatDuration(call.durationSeconds)} · " else "") +
                                                    formatShortTime(timeMs),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            if (call.statusEnum == CallStatus.RINGING || call.statusEnum == CallStatus.ACCEPTED) {
                                                onOpenCall(call.id)
                                            } else {
                                                onRedial(call)
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.Call,
                                            contentDescription = "Redial",
                                            tint = SignalTeal60,
                                        )
                                    }
                                }
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 76.dp, end = 16.dp),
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
