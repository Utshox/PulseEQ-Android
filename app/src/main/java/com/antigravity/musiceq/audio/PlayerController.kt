package com.antigravity.musiceq.audio

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.antigravity.musiceq.model.PlaybackState
import com.antigravity.musiceq.model.RepeatMode
import com.antigravity.musiceq.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class PlayerController(
    context: Context,
    private val equalizerController: EqualizerController
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var positionJob: Job? = null

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val exoPlayer: ExoPlayer = ExoPlayer.Builder(context)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            true
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    private val playerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId > 0) {
                equalizerController.attachToAudioSession(audioSessionId)
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncStateFromPlayer()
            if (isPlaying) {
                attachEqualizerIfReady()
                startPositionUpdates()
            } else {
                stopPositionUpdates()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            _playbackState.value = _playbackState.value.copy(playbackError = null)
            syncStateFromPlayer()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                _playbackState.value = _playbackState.value.copy(playbackError = null)
                attachEqualizerIfReady()
            }
            syncStateFromPlayer()
        }

        override fun onPlayerError(error: PlaybackException) {
            _playbackState.value = _playbackState.value.copy(
                isPlaying = false,
                isBuffering = false,
                playbackError = error.localizedMessage ?: "Unable to stream this audio source."
            )
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            syncStateFromPlayer()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            syncStateFromPlayer()
        }
    }

    init {
        exoPlayer.repeatMode = Player.REPEAT_MODE_ALL
        exoPlayer.addListener(playerListener)
        attachEqualizerIfReady()
    }

    fun setTracks(tracks: List<Track>, autoPlay: Boolean = false) {
        val nativeTracks = tracks.filterNot { it.isEmbedded }
        val currentId = _playbackState.value.tracks.getOrNull(_playbackState.value.currentTrackIndex)?.id
        val preservedIndex = nativeTracks.indexOfFirst { it.id == currentId }.takeIf { it >= 0 } ?: 0
        val wasPlaying = exoPlayer.isPlaying
        val currentPosition = if (currentId != null && nativeTracks.getOrNull(preservedIndex)?.id == currentId) {
            exoPlayer.currentPosition.coerceAtLeast(0L)
        } else {
            0L
        }

        val mediaItems = nativeTracks.map { track ->
            MediaItem.Builder()
                .setMediaId(track.id)
                .setUri(track.uri)
                .build()
        }

        _playbackState.value = _playbackState.value.copy(
            tracks = nativeTracks,
            currentTrackIndex = preservedIndex
        )

        if (mediaItems.isEmpty()) {
            exoPlayer.clearMediaItems()
            syncStateFromPlayer()
            return
        }

        exoPlayer.setMediaItems(mediaItems, preservedIndex, currentPosition)
        exoPlayer.prepare()
        if (autoPlay || wasPlaying) {
            exoPlayer.play()
        }
        syncStateFromPlayer()
    }

    fun playExternalOrStreamTrack(track: Track) {
        if (track.isEmbedded) {
            playEmbeddedTrack(track)
            return
        }

        // Clear embedded mode and add/play in ExoPlayer queue
        val existing = _playbackState.value.tracks
        val existingIdx = existing.indexOfFirst { it.id == track.id }
        val updatedList = if (existingIdx >= 0) existing else listOf(track) + existing
        val targetIndex = if (existingIdx >= 0) existingIdx else 0

        val mediaItems = updatedList.map { item ->
            MediaItem.Builder()
                .setMediaId(item.id)
                .setUri(item.uri)
                .build()
        }

        _playbackState.value = _playbackState.value.copy(
            tracks = updatedList,
            currentTrackIndex = targetIndex,
            activeEmbeddedTrack = null,
            playbackError = null,
            isBuffering = true
        )

        exoPlayer.setMediaItems(mediaItems, targetIndex, 0L)
        exoPlayer.prepare()
        exoPlayer.play()
        attachEqualizerIfReady()
        syncStateFromPlayer()
    }

    fun playEmbeddedTrack(track: Track) {
        // Pause native ExoPlayer so embedded audio does not overlap
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        }
        stopPositionUpdates()
        _playbackState.value = _playbackState.value.copy(
            activeEmbeddedTrack = track,
            isPlaying = false,
            isBuffering = false,
            playbackError = null
        )
    }

    fun exitEmbeddedMode() {
        _playbackState.value = _playbackState.value.copy(
            activeEmbeddedTrack = null,
            playbackError = null
        )
        syncStateFromPlayer()
    }

    fun playTrackAt(index: Int) {
        val tracks = _playbackState.value.tracks
        if (index !in tracks.indices) return
        _playbackState.value = _playbackState.value.copy(
            activeEmbeddedTrack = null,
            playbackError = null
        )
        exoPlayer.seekTo(index, 0L)
        exoPlayer.prepare()
        exoPlayer.play()
        attachEqualizerIfReady()
        syncStateFromPlayer()
    }

    fun togglePlayPause() {
        if (_playbackState.value.isEmbeddedActive) return
        if (_playbackState.value.tracks.isEmpty()) return
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            if (exoPlayer.playbackState == Player.STATE_IDLE || exoPlayer.playbackState == Player.STATE_ENDED) {
                exoPlayer.prepare()
            }
            exoPlayer.play()
            attachEqualizerIfReady()
        }
        syncStateFromPlayer()
    }

    fun seekTo(positionMs: Long) {
        if (_playbackState.value.isEmbeddedActive) return
        val duration = exoPlayer.duration.takeIf { it > 0 } ?: _playbackState.value.durationMs
        val clamped = positionMs.coerceIn(0L, duration.coerceAtLeast(0L))
        exoPlayer.seekTo(clamped)
        _playbackState.value = _playbackState.value.copy(positionMs = clamped)
    }

    fun skipNext() {
        if (_playbackState.value.tracks.isEmpty()) return
        _playbackState.value = _playbackState.value.copy(activeEmbeddedTrack = null, playbackError = null)
        if (exoPlayer.hasNextMediaItem()) {
            exoPlayer.seekToNextMediaItem()
        } else {
            exoPlayer.seekTo(0, 0L)
        }
        exoPlayer.play()
        syncStateFromPlayer()
    }

    fun skipPrevious() {
        if (_playbackState.value.tracks.isEmpty()) return
        _playbackState.value = _playbackState.value.copy(activeEmbeddedTrack = null, playbackError = null)
        if (exoPlayer.currentPosition > 3_000L) {
            exoPlayer.seekTo(0L)
        } else if (exoPlayer.hasPreviousMediaItem()) {
            exoPlayer.seekToPreviousMediaItem()
        } else {
            exoPlayer.seekTo((_playbackState.value.tracks.size - 1).coerceAtLeast(0), 0L)
        }
        exoPlayer.play()
        syncStateFromPlayer()
    }

    fun toggleShuffle() {
        exoPlayer.shuffleModeEnabled = !exoPlayer.shuffleModeEnabled
        syncStateFromPlayer()
    }

    fun cycleRepeatMode() {
        exoPlayer.repeatMode = when (exoPlayer.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        syncStateFromPlayer()
    }

    fun clearError() {
        _playbackState.value = _playbackState.value.copy(playbackError = null)
    }

    fun release() {
        stopPositionUpdates()
        exoPlayer.removeListener(playerListener)
        equalizerController.release()
        exoPlayer.release()
        scope.cancel()
    }

    private fun attachEqualizerIfReady() {
        val sessionId = exoPlayer.audioSessionId
        if (sessionId != C.AUDIO_SESSION_ID_UNSET && sessionId > 0) {
            equalizerController.attachToAudioSession(sessionId)
        }
    }

    private fun startPositionUpdates() {
        if (positionJob?.isActive == true) return
        positionJob = scope.launch {
            while (isActive) {
                syncStateFromPlayer()
                delay(250L)
            }
        }
    }

    private fun stopPositionUpdates() {
        positionJob?.cancel()
        positionJob = null
    }

    private fun syncStateFromPlayer() {
        val currentTracks = _playbackState.value.tracks
        val safeIdx = exoPlayer.currentMediaItemIndex.coerceIn(0, (currentTracks.size - 1).coerceAtLeast(0))
        val fallbackDuration = currentTracks.getOrNull(safeIdx)?.durationMs ?: 0L
        val reportedDuration = exoPlayer.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: fallbackDuration
        val reportedPos = exoPlayer.currentPosition.coerceIn(0L, reportedDuration.coerceAtLeast(0L))

        val mappedRepeat = when (exoPlayer.repeatMode) {
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            Player.REPEAT_MODE_ALL -> RepeatMode.ALL
            else -> RepeatMode.OFF
        }

        _playbackState.value = _playbackState.value.copy(
            currentTrackIndex = safeIdx,
            isPlaying = exoPlayer.isPlaying,
            isBuffering = exoPlayer.playbackState == Player.STATE_BUFFERING,
            positionMs = reportedPos,
            durationMs = reportedDuration,
            shuffleEnabled = exoPlayer.shuffleModeEnabled,
            repeatMode = mappedRepeat
        )
    }
}
