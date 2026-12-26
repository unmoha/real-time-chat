package com.example.media

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.PlaybackParams
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.min

data class VoiceRecorderState(
    val recording: Boolean = false,
    val paused: Boolean = false,
    val locked: Boolean = false,
    val elapsedMs: Long = 0L,
    val amplitudes: List<Int> = emptyList(),
    val outputPath: String? = null,
    val error: String? = null,
)

data class VoicePlaybackState(
    val playingId: String? = null,
    val playing: Boolean = false,
    val positionMs: Int = 0,
    val durationMs: Int = 1,
    val speed: Float = 1.0f,
    val error: String? = null,
)

class VoiceAudioManager(private val context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(Dispatchers.Main.immediate)

    private var recorder: MediaRecorder? = null
    private var recordStartMs: Long = 0L
    private var accumulatedMs: Long = 0L
    private var currentFile: File? = null
    private var meterJob: Job? = null

    private val _recorderState = MutableStateFlow(VoiceRecorderState())
    val recorderState: StateFlow<VoiceRecorderState> = _recorderState.asStateFlow()

    private var player: MediaPlayer? = null
    private var playbackJob: Job? = null

    private val _playbackState = MutableStateFlow(VoicePlaybackState())
    val playbackState: StateFlow<VoicePlaybackState> = _playbackState.asStateFlow()

    fun startRecording(locked: Boolean = false) {
        stopPlayback()
        releaseRecorder()
        try {
            val dir = File(appContext.cacheDir, "voice_notes").apply { mkdirs() }
            val file = File(dir, "vn_${System.currentTimeMillis()}.m4a")
            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(appContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(64000)
                setAudioSamplingRate(32000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = mediaRecorder
            currentFile = file
            accumulatedMs = 0L
            recordStartMs = System.currentTimeMillis()
            _recorderState.value = VoiceRecorderState(
                recording = true,
                paused = false,
                locked = locked,
                elapsedMs = 0L,
                amplitudes = emptyList(),
                outputPath = file.absolutePath,
            )
            startMetering()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start recording", e)
            releaseRecorder()
            _recorderState.value = VoiceRecorderState(error = e.localizedMessage ?: "Unable to access microphone")
        }
    }

    fun lockRecording() {
        _recorderState.value = _recorderState.value.copy(locked = true)
    }

    fun togglePause() {
        val active = recorder ?: return
        val state = _recorderState.value
        if (!state.recording) return
        try {
            if (state.paused) {
                active.resume()
                recordStartMs = System.currentTimeMillis()
                _recorderState.value = state.copy(paused = false)
                startMetering()
            } else {
                active.pause()
                accumulatedMs += System.currentTimeMillis() - recordStartMs
                meterJob?.cancel()
                _recorderState.value = state.copy(paused = true, elapsedMs = accumulatedMs)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Pause/resume failed", e)
        }
    }

    fun cancelRecording() {
        val file = currentFile
        releaseRecorder()
        file?.delete()
        _recorderState.value = VoiceRecorderState()
    }

    fun finishRecording(): VoiceRecorderState {
        val state = _recorderState.value
        val totalMs = if (state.paused) accumulatedMs else accumulatedMs + (System.currentTimeMillis() - recordStartMs)
        val path = currentFile?.absolutePath
        releaseRecorder()
        val finalState = VoiceRecorderState(
            recording = false,
            elapsedMs = totalMs.coerceAtLeast(0L),
            amplitudes = state.amplitudes.takeLast(32),
            outputPath = path,
        )
        _recorderState.value = VoiceRecorderState()
        return finalState
    }

    private fun startMetering() {
        meterJob?.cancel()
        meterJob = scope.launch {
            while (isActive) {
                val r = recorder ?: break
                val state = _recorderState.value
                if (!state.recording || state.paused) break
                val amp = try {
                    val raw = r.maxAmplitude
                    min(100, (raw / 280).coerceAtLeast(6))
                } catch (_: Exception) {
                    12
                }
                val elapsed = accumulatedMs + (System.currentTimeMillis() - recordStartMs)
                val updatedAmps = (state.amplitudes + amp).takeLast(48)
                _recorderState.value = state.copy(elapsedMs = elapsed, amplitudes = updatedAmps)
                delay(120L)
            }
        }
    }

    fun togglePlay(messageId: String, localPath: String, speed: Float = _playbackState.value.speed) {
        val current = _playbackState.value
        if (current.playingId == messageId && player != null) {
            if (current.playing) {
                player?.pause()
                playbackJob?.cancel()
                _playbackState.value = current.copy(playing = false)
            } else {
                player?.start()
                applySpeed(speed)
                _playbackState.value = current.copy(playing = true)
                startProgressLoop()
            }
            return
        }

        stopPlayback()
        val file = File(localPath)
        if (!file.exists()) {
            _playbackState.value = VoicePlaybackState(
                playingId = messageId,
                error = "Audio file is stored only on the sender's device until cloud storage is configured.",
            )
            return
        }

        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    playbackJob?.cancel()
                    _playbackState.value = _playbackState.value.copy(playing = false, positionMs = 0)
                }
                start()
            }
            player = mp
            applySpeed(speed)
            _playbackState.value = VoicePlaybackState(
                playingId = messageId,
                playing = true,
                positionMs = 0,
                durationMs = mp.duration.coerceAtLeast(1),
                speed = speed,
            )
            startProgressLoop()
        } catch (e: Exception) {
            Log.e(TAG, "Playback error", e)
            _playbackState.value = VoicePlaybackState(
                playingId = messageId,
                error = e.localizedMessage ?: "Unable to play voice note",
            )
        }
    }

    fun cycleSpeed(): Float {
        val next = when (_playbackState.value.speed) {
            1.0f -> 1.5f
            1.5f -> 2.0f
            else -> 1.0f
        }
        applySpeed(next)
        _playbackState.value = _playbackState.value.copy(speed = next)
        return next
    }

    private fun applySpeed(speed: Float) {
        try {
            val mp = player ?: return
            mp.playbackParams = PlaybackParams().setSpeed(speed)
        } catch (e: Exception) {
            Log.w(TAG, "Playback speed adjustment failed", e)
        }
    }

    private fun startProgressLoop() {
        playbackJob?.cancel()
        playbackJob = scope.launch {
            while (isActive) {
                val mp = player ?: break
                if (!mp.isPlaying) break
                _playbackState.value = _playbackState.value.copy(
                    positionMs = mp.currentPosition,
                    durationMs = mp.duration.coerceAtLeast(1),
                )
                delay(100L)
            }
        }
    }

    fun stopPlayback() {
        playbackJob?.cancel()
        playbackJob = null
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
        _playbackState.value = VoicePlaybackState(speed = _playbackState.value.speed)
    }

    private fun releaseRecorder() {
        meterJob?.cancel()
        meterJob = null
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        try {
            recorder?.reset()
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        currentFile = null
    }

    fun release() {
        releaseRecorder()
        stopPlayback()
    }

    companion object {
        private const val TAG = "VoiceAudioManager"
    }
}
