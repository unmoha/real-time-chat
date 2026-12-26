package com.example.rtc

import android.content.Context
import android.media.AudioManager
import android.os.Build
import com.example.BuildConfig

data class RtcTransportStatus(
    val liveKitConfigured: Boolean,
    val liveKitUrl: String,
    val tokenEndpointConfigured: Boolean,
    val summary: String,
)

/**
 * Abstraction for real-time media transport (LiveKit recommended).
 * Call signaling lives in Firestore (/calls/{callId}).
 * Remote audio/video streaming requires a backend token-minting endpoint
 * and LiveKit server URL — API secrets are NEVER embedded in the APK.
 */
class RtcCallController(context: Context) {
    private val audioManager = context.applicationContext.getSystemService(AudioManager::class.java)

    val transportStatus: RtcTransportStatus
        get() {
            val url = BuildConfig.LIVEKIT_URL.trim()
            val endpoint = BuildConfig.CALL_TOKEN_ENDPOINT.trim()
            val configured = url.isNotBlank() && endpoint.isNotBlank()
            return RtcTransportStatus(
                liveKitConfigured = url.isNotBlank(),
                liveKitUrl = url,
                tokenEndpointConfigured = endpoint.isNotBlank(),
                summary = if (configured) {
                    "LiveKit endpoint configured ($url). Remote media requires an authenticated token server response."
                } else {
                    "Signaling is live via Firestore. Configure LIVEKIT_URL and CALL_TOKEN_ENDPOINT in Secrets to enable remote audio/video streaming."
                },
            )
        }

    fun setMicrophoneMuted(muted: Boolean) {
        try {
            audioManager?.isMicrophoneMute = muted
        } catch (_: Exception) {
        }
    }

    fun setSpeakerphone(enabled: Boolean) {
        try {
            val am = audioManager ?: return
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val devices = am.availableCommunicationDevices
                val target = if (enabled) {
                    devices.firstOrNull { it.type == android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                } else {
                    devices.firstOrNull { it.type == android.media.AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
                        ?: devices.firstOrNull { it.type == android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET }
                }
                if (target != null) {
                    am.setCommunicationDevice(target)
                }
            } else {
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = enabled
            }
        } catch (_: Exception) {
        }
    }

    fun restoreAudioMode() {
        try {
            val am = audioManager ?: return
            am.isMicrophoneMute = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = false
            }
            am.mode = AudioManager.MODE_NORMAL
        } catch (_: Exception) {
        }
    }
}
