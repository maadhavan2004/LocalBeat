package com.localbeat.app.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.localbeat.app.core.common.StorageStatsHelper
import com.localbeat.app.data.local.datastore.PreferencesManager
import com.localbeat.app.data.local.datastore.UserPreferences
import com.localbeat.app.data.local.scanner.LyricsLoader
import com.localbeat.app.data.repository.MusicRepository
import com.localbeat.app.data.repository.SearchResults
import com.localbeat.app.domain.model.EqPreset
import com.localbeat.app.domain.model.ListeningStats
import com.localbeat.app.domain.model.LyricLine
import com.localbeat.app.domain.model.Movie
import com.localbeat.app.domain.model.Playlist
import com.localbeat.app.domain.model.ScanProgress
import com.localbeat.app.domain.model.StorageStats
import com.localbeat.app.domain.model.Track
import com.localbeat.app.playback.controller.PlaybackController
import com.localbeat.app.playback.controller.PlaybackUiState
import com.localbeat.app.playback.effects.AudioEffectsController
import com.localbeat.app.playback.effects.AudioEffectsState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val repository: MusicRepository,
    private val preferencesManager: PreferencesManager,
    private val playbackController: PlaybackController,
    private val audioEffectsController: AudioEffectsController,
    private val lyricsLoader: LyricsLoader
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = preferencesManager.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val allTracks: StateFlow<List<Track>> = repository.allTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trackCount: StateFlow<Int> = repository.trackCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val recentlyPlayed: StateFlow<List<Track>> = repository.recentlyPlayed
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyAdded: StateFlow<List<Track>> = repository.recentlyAdded
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val likedTracks: StateFlow<List<Track>> = repository.likedTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mostPlayed: StateFlow<List<Track>> = repository.mostPlayed
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allMovies: StateFlow<List<Movie>> = repository.allMovies
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPlaylists: StateFlow<List<Playlist>> = repository.allPlaylists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val eqPresets: StateFlow<List<EqPreset>> = repository.eqPresets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val listeningStats: StateFlow<ListeningStats> = repository.listeningStats
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            ListeningStats(0L, 0, emptyList(), emptyList())
        )

    val scanProgress: StateFlow<ScanProgress> = repository.scanProgress
    val playbackState: StateFlow<PlaybackUiState> = playbackController.state
    val effectsState: StateFlow<AudioEffectsState> = audioEffectsController.state

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow(SearchResults())
    val searchResults: StateFlow<SearchResults> = _searchResults.asStateFlow()

    private val _storageStats = MutableStateFlow(StorageStats(0L, 0L))
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _lyrics = MutableStateFlow<List<LyricLine>>(emptyList())
    val lyrics: StateFlow<List<LyricLine>> = _lyrics.asStateFlow()

    private var scanJob: Job? = null
    private var searchJob: Job? = null
    private var lastLyricsTrackId: Long = -1L

    init {
        viewModelScope.launch {
            repository.ensureDefaultsSeeded()
            syncEffectsFromPreferences()
            refreshStorageStats()
        }
    }

    private suspend fun syncEffectsFromPreferences() {
        val prefs = preferencesManager.preferences.first()
        audioEffectsController.setMasterEnabled(prefs.audioEnhancementsEnabled)
        audioEffectsController.setBassBoost(prefs.bassBoostEnabled, prefs.bassBoostStrength)
        audioEffectsController.setVirtualizerEnabled(prefs.virtualizerEnabled)
        audioEffectsController.setLoudnessEnabled(prefs.loudnessEnabled)
        val presets = repository.eqPresets.first()
        val active = presets.find { it.name.equals(prefs.activeEqPresetName, ignoreCase = true) }
            ?: presets.find { it.name == "Normal" }
        if (active != null) {
            audioEffectsController.applyPreset(
                name = active.name,
                bandLevelsMb = active.bandLevelsMb,
                bass = if (prefs.bassBoostEnabled) prefs.bassBoostStrength else active.bassBoost,
                virt = if (prefs.virtualizerEnabled) 500 else active.virtualizer,
                loudness = if (prefs.loudnessEnabled) 400 else active.loudnessMb
            )
        }
    }

    fun refreshStorageStats() {
        _storageStats.value = StorageStatsHelper.readDeviceStorage()
    }

    // --- Permissions & Scanning ---
    fun markPermissionRequested() {
        viewModelScope.launch { preferencesManager.markPermissionRequested() }
    }

    fun startFullScan(includeMediaStore: Boolean = true) {
        if (scanJob?.isActive == true) return
        scanJob = viewModelScope.launch {
            repository.scanAllSources(includeMediaStore = includeMediaStore)
            refreshStorageStats()
        }
    }

    fun importSafFolder(uri: Uri) {
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            repository.scanSingleSafFolder(uri)
            refreshStorageStats()
        }
    }

    fun cancelScan() {
        scanJob?.cancel()
        scanJob = null
    }

    fun resetScanStatus() {
        repository.resetScanStatus()
    }

    // --- Playback Controls ---
    fun playTracks(tracks: List<Track>, startIndex: Int = 0) {
        playbackController.playTracks(tracks, startIndex)
    }

    fun togglePlayPause() = playbackController.togglePlayPause()
    fun seekTo(positionMs: Long) = playbackController.seekTo(positionMs)
    fun skipNext() = playbackController.skipNext()
    fun skipPrevious() = playbackController.skipPrevious()
    fun toggleShuffle() = playbackController.toggleShuffle()
    fun cycleRepeatMode() = playbackController.cycleRepeatMode()
    fun setPlaybackSpeed(speed: Float) = playbackController.setPlaybackSpeed(speed)
    fun setCrossfadeSeconds(seconds: Int) = playbackController.setCrossfadeSeconds(seconds)
    fun playNext(track: Track) = playbackController.playNext(track)
    fun addToQueue(track: Track) = playbackController.addToQueue(track)
    fun removeFromQueue(index: Int) = playbackController.removeFromQueue(index)
    fun moveQueueItem(from: Int, to: Int) = playbackController.moveQueueItem(from, to)
    fun clearQueue() = playbackController.clearQueue()
    fun startSleepTimer(minutes: Int) = playbackController.startSleepTimer(minutes)
    fun setSleepAfterCurrentTrack() = playbackController.setSleepAfterCurrentTrack()
    fun cancelSleepTimer() = playbackController.cancelSleepTimer()

    fun toggleLike(track: Track) {
        viewModelScope.launch {
            val newLiked = !track.isLiked
            repository.toggleLike(track.id, track.isLiked)
            playbackController.updateTrackLikedState(track.id, newLiked)
        }
    }

    fun loadLyricsIfNeeded(track: Track?) {
        if (track == null) {
            _lyrics.value = emptyList()
            lastLyricsTrackId = -1L
            return
        }
        if (track.id == lastLyricsTrackId) return
        lastLyricsTrackId = track.id
        viewModelScope.launch {
            _lyrics.value = lyricsLoader.loadLyricsForTrack(track)
        }
    }

    // --- Metadata Override ---
    fun overrideTrackMetadata(trackId: Long, title: String, artist: String, movieName: String) {
        viewModelScope.launch {
            repository.overrideTrackMetadata(trackId, title, artist, movieName)
        }
    }

    // --- Search (debounced FTS4) ---
    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        searchJob?.cancel()
        if (query.isBlank()) {
            _searchResults.value = SearchResults()
            return
        }
        searchJob = viewModelScope.launch {
            delay(120L)
            _searchResults.value = repository.search(query)
        }
    }

    fun commitRecentSearch(query: String) {
        viewModelScope.launch { preferencesManager.addRecentSearch(query) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { preferencesManager.clearRecentSearches() }
    }

    // --- Movies & Playlists ---
    fun observeMovie(movieId: Long): Flow<Movie?> = repository.observeMovieById(movieId)
    fun observeMovieTracks(movieId: Long): Flow<List<Track>> = repository.observeTracksByMovie(movieId)
    fun observePlaylist(playlistId: Long): Flow<Playlist?> = repository.observePlaylistById(playlistId)
    fun observePlaylistTracks(playlistId: Long): Flow<List<Track>> = repository.observePlaylistTracks(playlistId)

    fun createPlaylist(name: String) {
        viewModelScope.launch { repository.createPlaylist(name) }
    }

    fun createPlaylistAndAddTrack(name: String, trackId: Long) {
        viewModelScope.launch {
            val playlistId = repository.createPlaylist(name)
            if (playlistId > 0L) {
                repository.addTrackToPlaylist(playlistId, trackId)
            }
        }
    }

    fun renamePlaylist(playlistId: Long, name: String) {
        viewModelScope.launch { repository.renamePlaylist(playlistId, name) }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch { repository.deletePlaylist(playlistId) }
    }

    fun togglePinPlaylist(playlist: Playlist) {
        viewModelScope.launch { repository.setPlaylistPinned(playlist.id, !playlist.isPinned) }
    }

    fun setPlaylistCover(playlistId: Long, coverUri: String?) {
        viewModelScope.launch { repository.setPlaylistCover(playlistId, coverUri) }
    }

    fun addTrackToPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch { repository.addTrackToPlaylist(playlistId, trackId) }
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch { repository.removeTrackFromPlaylist(playlistId, trackId) }
    }

    fun reorderPlaylistTracks(playlistId: Long, orderedTrackIds: List<Long>) {
        viewModelScope.launch { repository.reorderPlaylistTracks(playlistId, orderedTrackIds) }
    }

    // --- Audio Effects ---
    fun setAudioEnhancementsEnabled(enabled: Boolean) {
        audioEffectsController.setMasterEnabled(enabled)
        viewModelScope.launch { preferencesManager.setAudioEnhancements(enabled) }
    }

    fun selectEqPreset(preset: EqPreset) {
        audioEffectsController.applyPreset(
            name = preset.name,
            bandLevelsMb = preset.bandLevelsMb,
            bass = preset.bassBoost,
            virt = preset.virtualizer,
            loudness = preset.loudnessMb
        )
        viewModelScope.launch {
            preferencesManager.setActiveEqPreset(preset.name)
            preferencesManager.setBassBoost(preset.bassBoost > 0, preset.bassBoost)
            preferencesManager.setVirtualizerEnabled(preset.virtualizer > 0)
            preferencesManager.setLoudnessEnabled(preset.loudnessMb > 0)
        }
    }

    fun setEqBandLevel(index: Int, levelMb: Int) {
        audioEffectsController.setBandLevel(index, levelMb)
        val s = audioEffectsController.state.value
        viewModelScope.launch {
            repository.saveCustomEqPreset(
                bandLevelsMb = s.bandLevelsMb,
                bassBoost = if (s.bassBoostEnabled) s.bassBoostStrength else 0,
                virtualizer = if (s.virtualizerEnabled) 500 else 0,
                loudnessMb = if (s.loudnessEnabled) 400 else 0
            )
        }
    }

    fun setBassBoost(enabled: Boolean, strength: Int) {
        audioEffectsController.setBassBoost(enabled, strength)
        viewModelScope.launch { preferencesManager.setBassBoost(enabled, strength) }
    }

    fun setVirtualizerEnabled(enabled: Boolean) {
        audioEffectsController.setVirtualizerEnabled(enabled)
        viewModelScope.launch { preferencesManager.setVirtualizerEnabled(enabled) }
    }

    fun setLoudnessEnabled(enabled: Boolean) {
        audioEffectsController.setLoudnessEnabled(enabled)
        viewModelScope.launch { preferencesManager.setLoudnessEnabled(enabled) }
    }

    // --- Settings ---
    fun setAutoCategorizationEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setAutoCategorization(enabled) }
    }

    fun setPureBlackTheme(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setPureBlackTheme(enabled) }
    }
}
