package com.localbeat.app.playback.controller

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.localbeat.app.data.local.datastore.PreferencesManager
import com.localbeat.app.data.repository.MusicRepository
import com.localbeat.app.domain.model.RepeatMode
import com.localbeat.app.domain.model.Track
import com.localbeat.app.playback.service.LocalBeatMediaService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class PlaybackUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val playbackSpeed: Float = 1.0f,
    val crossfadeSeconds: Int = 0,
    val sleepTimerRemainingMinutes: Int? = null,
    val sleepAfterCurrentTrack: Boolean = false
) {
    val progress: Float
        get() = if (durationMs <= 0L) 0f else (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
}

@Singleton
class PlaybackController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: MusicRepository,
    private val preferencesManager: PreferencesManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaController: MediaController? = null
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var unshuffledQueue: List<Track> = emptyList()
    private var lastReportedTrackId: Long = -1L

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    init {
        scope.launch {
            restorePreferences()
            connect()
        }
    }

    private suspend fun restorePreferences() {
        val prefs = preferencesManager.preferences.first()
        val repeat = runCatching { RepeatMode.valueOf(prefs.repeatModeName) }.getOrDefault(RepeatMode.OFF)
        val restoredTrack = if (prefs.lastTrackId > 0L) repository.getTrackById(prefs.lastTrackId) else null
        _state.value = _state.value.copy(
            currentTrack = restoredTrack,
            queue = listOfNotNull(restoredTrack),
            currentIndex = if (restoredTrack != null) 0 else -1,
            positionMs = prefs.lastPositionMs,
            durationMs = restoredTrack?.durationMs ?: 0L,
            shuffleEnabled = prefs.shuffleEnabled,
            repeatMode = repeat,
            playbackSpeed = prefs.playbackSpeed,
            crossfadeSeconds = prefs.crossfadeSeconds
        )
    }

    private suspend fun connect() {
        if (mediaController != null) return
        try {
            val token = SessionToken(context, ComponentName(context, LocalBeatMediaService::class.java))
            val controller = MediaController.Builder(context, token).buildAsync().await()
            mediaController = controller
            applyPlayerModes(controller)
            controller.addListener(playerListener)
            startProgressTicker()
        } catch (_: Throwable) {
            // Will reconnect on user play action
        }
    }

    private suspend fun ensureController(): MediaController? {
        if (mediaController == null) {
            connect()
        }
        return mediaController
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.value = _state.value.copy(isPlaying = isPlaying)
            if (!isPlaying) {
                persistCurrentPosition()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val controller = mediaController ?: return
            val current = _state.value
            if (current.sleepAfterCurrentTrack && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                controller.pause()
                _state.value = current.copy(sleepAfterCurrentTrack = false)
            }
            val idx = controller.currentMediaItemIndex
            val track = current.queue.getOrNull(idx)
            _state.value = _state.value.copy(
                currentIndex = idx,
                currentTrack = track,
                durationMs = controller.duration.takeIf { it > 0L } ?: track?.durationMs ?: 0L,
                positionMs = 0L
            )
            if (track != null && track.id != lastReportedTrackId) {
                lastReportedTrackId = track.id
                scope.launch {
                    repository.recordTrackPlayed(track.id, track.durationMs)
                    preferencesManager.savePlaybackState(track.id, 0L)
                }
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val controller = mediaController ?: return
            if (playbackState == Player.STATE_READY) {
                _state.value = _state.value.copy(
                    durationMs = controller.duration.takeIf { it > 0L } ?: _state.value.currentTrack?.durationMs ?: 0L
                )
            }
        }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            var tick = 0
            while (isActive) {
                val controller = mediaController
                if (controller != null && controller.isPlaying) {
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    val dur = controller.duration.takeIf { it > 0L } ?: _state.value.durationMs
                    _state.value = _state.value.copy(positionMs = pos, durationMs = dur)
                    if (++tick % 10 == 0) {
                        persistCurrentPosition()
                    }
                }
                delay(500L)
            }
        }
    }

    private fun persistCurrentPosition() {
        val track = _state.value.currentTrack ?: return
        val pos = _state.value.positionMs
        scope.launch { preferencesManager.savePlaybackState(track.id, pos) }
    }

    fun playTracks(tracks: List<Track>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        scope.launch {
            val controller = ensureController() ?: return@launch
            unshuffledQueue = tracks
            val safeIndex = startIndex.coerceIn(tracks.indices)
            val ordered = if (_state.value.shuffleEnabled) {
                val picked = tracks[safeIndex]
                val rest = tracks.filterIndexed { i, _ -> i != safeIndex }.shuffled()
                listOf(picked) + rest
            } else {
                tracks
            }
            val startPos = if (_state.value.shuffleEnabled) 0 else safeIndex
            _state.value = _state.value.copy(
                queue = ordered,
                currentIndex = startPos,
                currentTrack = ordered[startPos],
                durationMs = ordered[startPos].durationMs,
                positionMs = 0L
            )
            controller.setMediaItems(ordered.map { it.toMediaItem() }, startPos, 0L)
            applyPlayerModes(controller)
            controller.prepare()
            controller.play()

            val playingTrack = ordered[startPos]
            lastReportedTrackId = playingTrack.id
            repository.recordTrackPlayed(playingTrack.id, playingTrack.durationMs)
            preferencesManager.savePlaybackState(playingTrack.id, 0L)
        }
    }

    fun togglePlayPause() {
        scope.launch {
            val controller = ensureController() ?: return@launch
            if (controller.mediaItemCount == 0 && _state.value.currentTrack != null) {
                playTracks(listOf(_state.value.currentTrack!!), 0)
                return@launch
            }
            if (controller.isPlaying) {
                controller.pause()
            } else {
                controller.play()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        _state.value = _state.value.copy(positionMs = clamped)
        mediaController?.seekTo(clamped)
    }

    fun skipNext() {
        scope.launch {
            val controller = ensureController() ?: return@launch
            if (controller.hasNextMediaItem()) {
                controller.seekToNextMediaItem()
            } else if (_state.value.queue.isNotEmpty()) {
                controller.seekTo(0, 0L)
            }
        }
    }

    fun skipPrevious() {
        scope.launch {
            val controller = ensureController() ?: return@launch
            if (controller.currentPosition > 3_000L) {
                controller.seekTo(0L)
            } else if (controller.hasPreviousMediaItem()) {
                controller.seekToPreviousMediaItem()
            } else {
                controller.seekTo(0L)
            }
        }
    }

    fun toggleShuffle() {
        val current = _state.value
        val newShuffle = !current.shuffleEnabled
        val currentTrack = current.currentTrack
        val newQueue = if (newShuffle && current.queue.size > 1 && currentTrack != null) {
            unshuffledQueue = current.queue
            val rest = current.queue.filter { it.id != currentTrack.id }.shuffled()
            listOf(currentTrack) + rest
        } else if (!newShuffle && unshuffledQueue.isNotEmpty()) {
            unshuffledQueue
        } else {
            current.queue
        }
        val newIndex = currentTrack?.let { t -> newQueue.indexOfFirst { it.id == t.id }.coerceAtLeast(0) } ?: 0
        _state.value = current.copy(
            shuffleEnabled = newShuffle,
            queue = newQueue,
            currentIndex = newIndex
        )
        scope.launch {
            preferencesManager.setShuffleEnabled(newShuffle)
            val controller = mediaController ?: return@launch
            if (newQueue.isNotEmpty()) {
                val pos = controller.currentPosition
                val wasPlaying = controller.isPlaying
                controller.setMediaItems(newQueue.map { it.toMediaItem() }, newIndex, pos)
                controller.prepare()
                if (wasPlaying) controller.play()
            }
        }
    }

    fun cycleRepeatMode() {
        val next = when (_state.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        _state.value = _state.value.copy(repeatMode = next)
        mediaController?.let { applyPlayerModes(it) }
        scope.launch { preferencesManager.setRepeatMode(next.name) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        _state.value = _state.value.copy(playbackSpeed = clamped)
        mediaController?.setPlaybackSpeed(clamped)
        scope.launch { preferencesManager.setPlaybackSpeed(clamped) }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(0, 12)
        _state.value = _state.value.copy(crossfadeSeconds = clamped)
        scope.launch { preferencesManager.setCrossfadeSeconds(clamped) }
    }

    fun playNext(track: Track) {
        scope.launch {
            val controller = ensureController() ?: return@launch
            val current = _state.value
            if (current.queue.isEmpty()) {
                playTracks(listOf(track), 0)
                return@launch
            }
            val insertIndex = (current.currentIndex + 1).coerceIn(0, current.queue.size)
            val updated = current.queue.toMutableList().apply { add(insertIndex, track) }
            _state.value = current.copy(queue = updated)
            controller.addMediaItem(insertIndex, track.toMediaItem())
        }
    }

    fun addToQueue(track: Track) {
        scope.launch {
            val controller = ensureController() ?: return@launch
            val current = _state.value
            if (current.queue.isEmpty()) {
                playTracks(listOf(track), 0)
                return@launch
            }
            val updated = current.queue + track
            _state.value = current.copy(queue = updated)
            controller.addMediaItem(track.toMediaItem())
        }
    }

    fun removeFromQueue(index: Int) {
        val current = _state.value
        if (index !in current.queue.indices) return
        val updated = current.queue.toMutableList().apply { removeAt(index) }
        val newIndex = when {
            updated.isEmpty() -> -1
            index < current.currentIndex -> current.currentIndex - 1
            index == current.currentIndex -> current.currentIndex.coerceAtMost(updated.lastIndex)
            else -> current.currentIndex
        }
        _state.value = current.copy(
            queue = updated,
            currentIndex = newIndex,
            currentTrack = updated.getOrNull(newIndex)
        )
        mediaController?.removeMediaItem(index)
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val current = _state.value
        if (fromIndex !in current.queue.indices || toIndex !in current.queue.indices || fromIndex == toIndex) return
        val updated = current.queue.toMutableList()
        val item = updated.removeAt(fromIndex)
        updated.add(toIndex, item)
        val newCurrentIdx = current.currentTrack?.let { ct -> updated.indexOfFirst { it.id == ct.id } } ?: -1
        _state.value = current.copy(queue = updated, currentIndex = newCurrentIdx)
        mediaController?.moveMediaItem(fromIndex, toIndex)
    }

    fun clearQueue() {
        mediaController?.stop()
        mediaController?.clearMediaItems()
        unshuffledQueue = emptyList()
        _state.value = _state.value.copy(
            queue = emptyList(),
            currentIndex = -1,
            currentTrack = null,
            isPlaying = false,
            positionMs = 0L,
            durationMs = 0L
        )
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            _state.value = _state.value.copy(sleepTimerRemainingMinutes = null, sleepAfterCurrentTrack = false)
            return
        }
        _state.value = _state.value.copy(sleepTimerRemainingMinutes = minutes, sleepAfterCurrentTrack = false)
        sleepTimerJob = scope.launch {
            var remaining = minutes
            while (remaining > 0 && isActive) {
                delay(60_000L)
                remaining--
                _state.value = _state.value.copy(sleepTimerRemainingMinutes = if (remaining > 0) remaining else null)
            }
            mediaController?.pause()
            _state.value = _state.value.copy(sleepTimerRemainingMinutes = null)
        }
    }

    fun setSleepAfterCurrentTrack() {
        sleepTimerJob?.cancel()
        _state.value = _state.value.copy(sleepTimerRemainingMinutes = null, sleepAfterCurrentTrack = true)
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        _state.value = _state.value.copy(sleepTimerRemainingMinutes = null, sleepAfterCurrentTrack = false)
    }

    fun updateTrackLikedState(trackId: Long, isLiked: Boolean) {
        val current = _state.value
        val updatedQueue = current.queue.map { if (it.id == trackId) it.copy(isLiked = isLiked) else it }
        val updatedCurrent = current.currentTrack?.let { if (it.id == trackId) it.copy(isLiked = isLiked) else it }
        _state.value = current.copy(queue = updatedQueue, currentTrack = updatedCurrent)
    }

    private fun applyPlayerModes(controller: MediaController) {
        controller.repeatMode = when (_state.value.repeatMode) {
            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
        }
        controller.setPlaybackSpeed(_state.value.playbackSpeed)
    }

    private fun Track.toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(movieName ?: album)
            .build()
        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(Uri.parse(contentUri))
            .setMediaMetadata(metadata)
            .build()
    }
}
