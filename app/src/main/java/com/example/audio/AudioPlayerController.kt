package com.example.audio

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class PlaybackUiState(
    val loadedFilePath: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val errorMessage: String? = null
)

class AudioPlayerController(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var exoPlayer: ExoPlayer? = null
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private fun ensurePlayer(): ExoPlayer {
        exoPlayer?.let { return it }
        return ExoPlayer.Builder(context.applicationContext).build().apply {
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _state.value = _state.value.copy(isPlaying = isPlaying)
                    if (isPlaying) startProgressUpdates() else progressJob?.cancel()
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY) {
                        _state.value = _state.value.copy(
                            durationMs = duration.coerceAtLeast(0L),
                            errorMessage = null
                        )
                    } else if (playbackState == Player.STATE_ENDED) {
                        _state.value = _state.value.copy(isPlaying = false, positionMs = 0L)
                        seekTo(0L)
                        pause()
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        errorMessage = error.localizedMessage ?: "تعذّر تشغيل الملف الصوتي."
                    )
                }
            })
            exoPlayer = this
        }
    }

    fun load(filePath: String, autoPlay: Boolean = false) {
        val file = File(filePath)
        if (!file.exists()) {
            _state.value = PlaybackUiState(
                loadedFilePath = filePath,
                errorMessage = "الملف الصوتي غير موجود على الجهاز."
            )
            return
        }
        val player = ensurePlayer()
        if (_state.value.loadedFilePath == filePath && _state.value.errorMessage == null) {
            if (autoPlay && !player.isPlaying) player.play()
            return
        }
        player.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
        player.prepare()
        player.playbackParameters = PlaybackParameters(_state.value.playbackSpeed)
        _state.value = PlaybackUiState(
            loadedFilePath = filePath,
            playbackSpeed = _state.value.playbackSpeed
        )
        if (autoPlay) player.play()
    }

    fun togglePlayPause() {
        val player = exoPlayer ?: return
        if (player.isPlaying) player.pause() else player.play()
    }

    fun seekTo(positionMs: Long) {
        val player = exoPlayer ?: return
        val clamped = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(0L))
        player.seekTo(clamped)
        _state.value = _state.value.copy(positionMs = clamped)
    }

    fun seekBy(deltaMs: Long) {
        seekTo(_state.value.positionMs + deltaMs)
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.5f)
        exoPlayer?.playbackParameters = PlaybackParameters(clamped)
        _state.value = _state.value.copy(playbackSpeed = clamped)
    }

    private fun startProgressUpdates() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val player = exoPlayer
                if (player != null) {
                    _state.value = _state.value.copy(
                        positionMs = player.currentPosition.coerceAtLeast(0L),
                        durationMs = player.duration.coerceAtLeast(0L)
                    )
                }
                delay(200L)
            }
        }
    }

    fun release() {
        progressJob?.cancel()
        exoPlayer?.release()
        exoPlayer = null
    }
}
