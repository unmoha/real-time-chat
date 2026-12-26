package com.example.ui.calls

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.rtc.RtcCallController
import com.example.ui.ConnectlyViewModel
import com.example.ui.components.ConnectlyAvatar
import com.example.ui.theme.CallNightBg
import com.example.ui.theme.SignalIndigo60
import com.example.ui.theme.SignalRose
import com.example.ui.theme.SignalTeal60
import com.example.util.formatDuration
import kotlinx.coroutines.delay

@Composable
fun ActiveCallScreen(
    callId: String,
    viewModel: ConnectlyViewModel,
    onClose: () -> Unit,
) {
    BackHandler { onClose() }

    val context = LocalContext.current
    val rtcController = remember(context) { RtcCallController(context) }
    val call by viewModel.observeCall(callId).collectAsStateWithLifecycle(initialValue = null)

    var muted by remember { mutableStateOf(false) }
    var speakerOn by remember { mutableStateOf(false) }
    var videoEnabled by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableLongStateOf(0L) }

    DisposableEffect(rtcController) {
        onDispose { rtcController.restoreAudioMode() }
    }

    val activeCall = call
    val status = activeCall?.statusEnum ?: CallStatus.RINGING
    val isIncoming = activeCall != null && activeCall.callerUid != viewModel.currentUserId && status == CallStatus.RINGING

    LaunchedEffect(activeCall?.callTypeEnum) {
        videoEnabled = activeCall?.callTypeEnum == CallType.VIDEO || activeCall?.callTypeEnum == CallType.GROUP_VIDEO
    }

    LaunchedEffect(status) {
        if (status == CallStatus.ACCEPTED) {
            while (true) {
                delay(1000L)
                elapsedSec += 1L
            }
        }
        if (status in setOf(CallStatus.ENDED, CallStatus.REJECTED, CallStatus.MISSED, CallStatus.FAILED)) {
            delay(800L)
            onClose()
        }
    }

    val peerName = when {
        activeCall == null -> "Connecting…"
        activeCall.callerUid == viewModel.currentUserId -> activeCall.calleeName
        else -> activeCall.callerName
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0E1B33), CallNightBg, CallNightBg)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top transport honesty pill
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.08f),
            ) {
                Text(
                    text = if (rtcController.transportStatus.liveKitConfigured && rtcController.transportStatus.tokenEndpointConfigured) {
                        "Signaling live · LiveKit configured"
                    } else {
                        "Firestore Signaling Active · Media requires LiveKit backend"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF94A3B8),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            // Center identity
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ConnectlyAvatar(name = peerName, size = 112.dp, online = status == CallStatus.ACCEPTED)
                Spacer(Modifier.height(22.dp))
                Text(
                    text = peerName,
                    style = MaterialTheme.typography.displaySmall,
                    color = Color.White,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = when (status) {
                        CallStatus.RINGING -> if (isIncoming) "Incoming ${activeCall?.callType?.lowercase()} call…" else "Ringing…"
                        CallStatus.ACCEPTED -> "Signaling connected · ${formatDuration(elapsedSec)}"
                        CallStatus.REJECTED -> "Call declined"
                        CallStatus.ENDED -> "Call ended"
                        CallStatus.MISSED -> "Missed call"
                        CallStatus.FAILED -> "Call failed"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (status == CallStatus.ACCEPTED) SignalTeal60 else Color(0xFF94A3B8),
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Room: ${activeCall?.roomName.orEmpty().ifBlank { "pending" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF64748B),
                )
            }

            // Controls
            if (isIncoming) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    IconButton(
                        onClick = { viewModel.updateCallStatus(callId, CallStatus.REJECTED) },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = SignalRose,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier
                            .size(68.dp)
                            .testTag("decline_call_button"),
                    ) {
                        Icon(Icons.Rounded.CallEnd, contentDescription = "Decline", modifier = Modifier.size(32.dp))
                    }
                    IconButton(
                        onClick = { viewModel.updateCallStatus(callId, CallStatus.ACCEPTED) },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = SignalTeal60,
                            contentColor = CallNightBg,
                        ),
                        modifier = Modifier
                            .size(68.dp)
                            .testTag("accept_call_button"),
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = "Accept", modifier = Modifier.size(32.dp))
                    }
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        IconButton(
                            onClick = {
                                muted = !muted
                                rtcController.setMicrophoneMuted(muted)
                            },
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = if (muted) Color.White else Color.White.copy(alpha = 0.14f),
                                contentColor = if (muted) CallNightBg else Color.White,
                            ),
                            modifier = Modifier.size(58.dp),
                        ) {
                            Icon(if (muted) Icons.Rounded.MicOff else Icons.Rounded.Mic, contentDescription = "Toggle mic")
                        }
                        IconButton(
                            onClick = { videoEnabled = !videoEnabled },
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = if (videoEnabled) SignalIndigo60 else Color.White.copy(alpha = 0.14f),
                                contentColor = Color.White,
                            ),
                            modifier = Modifier.size(58.dp),
                        ) {
                            Icon(if (videoEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff, contentDescription = "Toggle video")
                        }
                        IconButton(
                            onClick = {
                                speakerOn = !speakerOn
                                rtcController.setSpeakerphone(speakerOn)
                            },
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = if (speakerOn) SignalTeal60 else Color.White.copy(alpha = 0.14f),
                                contentColor = if (speakerOn) CallNightBg else Color.White,
                            ),
                            modifier = Modifier.size(58.dp),
                        ) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = "Toggle speaker")
                        }
                    }
                    Spacer(Modifier.height(26.dp))
                    IconButton(
                        onClick = {
                            viewModel.updateCallStatus(
                                callId,
                                if (status == CallStatus.ACCEPTED) CallStatus.ENDED else CallStatus.MISSED,
                                durationSeconds = elapsedSec,
                            )
                            onClose()
                        },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = SignalRose,
                            contentColor = Color.White,
                        ),
                        modifier = Modifier
                            .size(68.dp)
                            .testTag("end_call_button"),
                    ) {
                        Icon(Icons.Rounded.CallEnd, contentDescription = "End call", modifier = Modifier.size(32.dp))
                    }
                }
            }
        }
    }
}
