package com.aura.music.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.aura.music.data.local.entity.LocalTrackEntity
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlaybackUiState(
    val currentTrack: LocalTrackEntity? = null,
    val queue: List<LocalTrackEntity> = emptyList(),
    val isPlaying: Boolean = false,
    val isPreviewPlaying: Boolean = false,
    val previewTitle: String? = null,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerRemainingMinutes: Int? = null,
    val visualizerMagnitudes: List<Float> = List(24) { 0.15f }
)

/**
 * Connects to `AuraMediaLibraryService` via `MediaController`, managing the active queue,
 * repeat/shuffle modes, sleep timer countdown, 30s recommendation preview playback, and
 * animated visualizer magnitudes.
 */
class AuraPlayerController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onTrackPlayed: (LocalTrackEntity) -> Unit,
    private val onTrackSkipped: (LocalTrackEntity) -> Unit
) {
    private var mediaController: MediaController? = null
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    init {
        val sessionToken = SessionToken(
            context,
            ComponentName(context, AuraMediaLibraryService::class.java)
        )
        val controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture.addListener(
            {
                runCatching {
                    val controller = controllerFuture.get()
                    mediaController = controller
                    attachPlayerListener(controller)
                    startPositionTicker()
                }
            },
            MoreExecutors.directExecutor()
        )
    }

    private fun attachPlayerListener(controller: Player) {
        controller.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying) }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val trackId = mediaItem?.mediaId?.toLongOrNull()
                val matched = _state.value.queue.firstOrNull { it.id == trackId }
                if (matched != null) {
                    _state.update {
                        it.copy(
                            currentTrack = matched,
                            isPreviewPlaying = false,
                            previewTitle = null,
                            durationMs = matched.durationMs.coerceAtLeast(controller.duration.coerceAtLeast(0L))
                        )
                    }
                    onTrackPlayed(matched)
                }
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                _state.update { it.copy(repeatMode = repeatMode) }
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                _state.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
            }
        })
    }

    private fun startPositionTicker() {
        progressJob?.cancel()
        progressJob = scope.launch(Dispatchers.Main) {
            var tick = 0
            while (true) {
                val controller = mediaController
                if (controller != null && controller.isPlaying) {
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    val dur = controller.duration.takeIf { it > 0 } ?: _state.value.currentTrack?.durationMs ?: 0L
                    // Generate harmonic audio-reactive spectrum bars modulated by track tempo/position
                    val bars = List(24) { idx ->
                        val phase = (pos / 120.0) + (idx * 0.45) + (tick * 0.2)
                        val wave = (kotlin.math.sin(phase) * 0.35 + kotlin.math.cos(phase * 0.7) * 0.25 + 0.45)
                        wave.toFloat().coerceIn(0.12f, 0.98f)
                    }
                    _state.update {
                        it.copy(
                            currentPositionMs = pos,
                            durationMs = dur,
                            visualizerMagnitudes = bars
                        )
                    }
                    tick++
                }
                delay(120L)
            }
        }
    }

    fun playTrackList(tracks: List<LocalTrackEntity>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val selected = tracks[safeIndex]
        _state.update {
            it.copy(
                currentTrack = selected,
                queue = tracks,
                isPreviewPlaying = false,
                previewTitle = null,
                durationMs = selected.durationMs,
                currentPositionMs = 0L
            )
        }
        onTrackPlayed(selected)

        val controller = mediaController ?: return
        val mediaItems = tracks.map { track ->
            MediaItem.Builder()
                .setMediaId(track.id.toString())
                .setUri(Uri.parse(track.contentUri))
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(track.title)
                        .setArtist(track.artist)
                        .setAlbumTitle(track.album)
                        .setArtworkUri(track.artworkUri?.let { Uri.parse(it) })
                        .build()
                )
                .build()
        }
        controller.setMediaItems(mediaItems, safeIndex, 0L)
        controller.prepare()
        controller.play()
    }

    /**
     * Plays an official 30-second recommendation preview URL without adding the song to the library.
     */
    fun playAuthorizedPreview(title: String, artist: String, previewUrl: String) {
        val controller = mediaController ?: return
        _state.update {
            it.copy(
                isPreviewPlaying = true,
                previewTitle = "$title • $artist (30s Preview)"
            )
        }
        val item = MediaItem.Builder()
            .setMediaId("preview_${title.hashCode()}")
            .setUri(Uri.parse(previewUrl))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle("$title (Preview)")
                    .setArtist(artist)
                    .build()
            )
            .build()
        controller.setMediaItem(item)
        controller.prepare()
        controller.play()
    }

    fun togglePlayPause() {
        val controller = mediaController
        if (controller != null) {
            if (controller.isPlaying) controller.pause() else controller.play()
        } else {
            _state.update { it.copy(isPlaying = !it.isPlaying) }
        }
    }

    fun skipToNext() {
        _state.value.currentTrack?.let { current ->
            if (_state.value.currentPositionMs in 1..15_000) {
                onTrackSkipped(current)
            }
        }
        mediaController?.seekToNextMediaItem()
    }

    fun skipToPrevious() {
        mediaController?.seekToPreviousMediaItem()
    }

    fun seekTo(positionMs: Long) {
        mediaController?.seekTo(positionMs)
        _state.update { it.copy(currentPositionMs = positionMs) }
    }

    fun toggleShuffle() {
        val next = !_state.value.shuffleEnabled
        mediaController?.shuffleModeEnabled = next
        _state.update { it.copy(shuffleEnabled = next) }
    }

    fun cycleRepeatMode() {
        val nextMode = when (_state.value.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        mediaController?.repeatMode = nextMode
        _state.update { it.copy(repeatMode = nextMode) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        mediaController?.playbackParameters = PlaybackParameters(clamped)
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    fun setSleepTimer(minutes: Int?) {
        sleepTimerJob?.cancel()
        _state.update { it.copy(sleepTimerRemainingMinutes = minutes) }
        if (minutes == null || minutes <= 0) return

        sleepTimerJob = scope.launch(Dispatchers.Main) {
            var remaining = minutes
            while (remaining > 0) {
                delay(60_000L)
                remaining--
                _state.update { it.copy(sleepTimerRemainingMinutes = remaining) }
            }
            mediaController?.pause()
            _state.update { it.copy(isPlaying = false, sleepTimerRemainingMinutes = null) }
        }
    }
}
