package com.antigravity.musiceq.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.antigravity.musiceq.audio.EqualizerController
import com.antigravity.musiceq.audio.PlayerController
import com.antigravity.musiceq.data.EqPreferences
import com.antigravity.musiceq.data.GlobalSearchService
import com.antigravity.musiceq.data.SavedLinksRepository
import com.antigravity.musiceq.data.TrackRepository
import com.antigravity.musiceq.model.EqPreset
import com.antigravity.musiceq.model.EqState
import com.antigravity.musiceq.model.PlaybackState
import com.antigravity.musiceq.model.SearchFilter
import com.antigravity.musiceq.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DiscoverUiState(
    val query: String = "",
    val filter: SearchFilter = SearchFilter.ALL,
    val isLoading: Boolean = false,
    val results: List<Track> = emptyList(),
    val warnings: List<String> = emptyList(),
    val isTrendingMode: Boolean = true
)

class MusicPlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val trackRepository = TrackRepository(application)
    private val savedLinksRepository = SavedLinksRepository(application)
    private val eqPreferences = EqPreferences(application)
    private val globalSearchService = GlobalSearchService()
    private val equalizerController = EqualizerController(eqPreferences)
    private val playerController = PlayerController(application, equalizerController)

    val playbackState: StateFlow<PlaybackState> = playerController.playbackState
    val eqState: StateFlow<EqState> = equalizerController.state
    val builtInPresets: List<EqPreset> = equalizerController.builtInPresets

    private val _discoverState = MutableStateFlow(DiscoverUiState(isLoading = true))
    val discoverState: StateFlow<DiscoverUiState> = _discoverState.asStateFlow()

    private val _savedOnlineTracks = MutableStateFlow<List<Track>>(emptyList())
    val savedOnlineTracks: StateFlow<List<Track>> = _savedOnlineTracks.asStateFlow()

    private val _libraryMessage = MutableStateFlow<String?>(null)
    val libraryMessage: StateFlow<String?> = _libraryMessage.asStateFlow()

    private var demoTracks: List<Track> = emptyList()
    private var deviceTracks: List<Track> = emptyList()
    private val importedTracks = mutableListOf<Track>()
    private var searchJob: Job? = null

    init {
        demoTracks = trackRepository.getBuiltInDemoTracks()
        _savedOnlineTracks.value = savedLinksRepository.loadSavedTracks()
        publishMergedTracks(autoPlay = false)
        loadTrendingFeed()
    }

    fun allPresets(): List<EqPreset> = equalizerController.allPresets()

    fun loadTrendingFeed() {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _discoverState.value = _discoverState.value.copy(
                isLoading = true,
                isTrendingMode = true,
                warnings = emptyList()
            )
            val result = globalSearchService.loadTrendingAndFeatured()
            _discoverState.value = _discoverState.value.copy(
                isLoading = false,
                results = result.tracks,
                warnings = result.warnings,
                isTrendingMode = true
            )
        }
    }

    fun updateSearchQuery(query: String) {
        _discoverState.value = _discoverState.value.copy(query = query)
        if (query.isBlank()) {
            loadTrendingFeed()
        }
    }

    fun updateSearchFilter(filter: SearchFilter) {
        _discoverState.value = _discoverState.value.copy(filter = filter)
        val currentQuery = _discoverState.value.query
        if (currentQuery.isNotBlank()) {
            executeGlobalSearch(currentQuery, filter)
        }
    }

    fun executeGlobalSearch(
        queryOverride: String? = null,
        filterOverride: SearchFilter? = null
    ) {
        val query = (queryOverride ?: _discoverState.value.query).trim()
        val filter = filterOverride ?: _discoverState.value.filter
        _discoverState.value = _discoverState.value.copy(query = query, filter = filter)

        if (query.isEmpty()) {
            loadTrendingFeed()
            return
        }

        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _discoverState.value = _discoverState.value.copy(
                isLoading = true,
                isTrendingMode = false,
                warnings = emptyList()
            )
            val localPool = importedTracks + deviceTracks + demoTracks + _savedOnlineTracks.value
            val result = globalSearchService.searchGlobal(
                rawQuery = query,
                filter = filter,
                localTracks = localPool.distinctBy { it.id }
            )
            _discoverState.value = _discoverState.value.copy(
                isLoading = false,
                results = result.tracks,
                warnings = result.warnings,
                isTrendingMode = false
            )
        }
    }

    fun resolveAndPlayUrl(
        rawUrlOrIframe: String,
        saveBookmark: Boolean = true,
        onReady: () -> Unit = {}
    ) {
        val trimmed = rawUrlOrIframe.trim()
        if (trimmed.isEmpty()) return

        viewModelScope.launch {
            _libraryMessage.value = "Resolving audio source..."
            val resolvedTrack = globalSearchService.resolveUrlWithOEmbed(trimmed)
            if (saveBookmark) {
                _savedOnlineTracks.value = savedLinksRepository.saveTrack(resolvedTrack)
                publishMergedTracks(autoPlay = false)
            }
            playerController.playExternalOrStreamTrack(resolvedTrack)
            _libraryMessage.value = "Loaded ${resolvedTrack.sourceType.displayName}: ${resolvedTrack.title}"
            onReady()
        }
    }

    fun playAnyTrack(track: Track) {
        if (track.isEmbedded) {
            playerController.playEmbeddedTrack(track)
        } else {
            val nativeIdx = playbackState.value.tracks.indexOfFirst { it.id == track.id }
            if (nativeIdx >= 0) {
                playerController.playTrackAt(nativeIdx)
            } else {
                playerController.playExternalOrStreamTrack(track)
            }
        }
    }

    fun toggleBookmark(track: Track) {
        val existing = _savedOnlineTracks.value.any { it.id == track.id }
        _savedOnlineTracks.value = if (existing) {
            savedLinksRepository.removeTrack(track.id)
        } else {
            savedLinksRepository.saveTrack(track)
        }
        publishMergedTracks(autoPlay = false)
        _libraryMessage.value = if (existing) {
            "Removed '${track.title}' from saved streams."
        } else {
            "Saved '${track.title}' to Library."
        }
    }

    fun scanDeviceLibrary() {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                trackRepository.loadDeviceTracks()
            }
            deviceTracks = loaded
            publishMergedTracks(autoPlay = false)
            _libraryMessage.value = if (loaded.isEmpty()) {
                "No local music files found on device. Demo & online sources remain ready."
            } else {
                "Found ${loaded.size} track${if (loaded.size == 1) "" else "s"} on device."
            }
        }
    }

    fun importAudioFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val contentResolver = getApplication<Application>().contentResolver
        viewModelScope.launch {
            val newlyAdded = withContext(Dispatchers.IO) {
                uris.map { uri ->
                    runCatching {
                        contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                    trackRepository.resolveImportedTrack(uri)
                }
            }
            val existingIds = importedTracks.map { it.id }.toSet()
            val uniqueNew = newlyAdded.filterNot { it.id in existingIds }
            importedTracks.addAll(0, uniqueNew)
            publishMergedTracks(autoPlay = false)
            _libraryMessage.value = "Added ${uniqueNew.size} audio file${if (uniqueNew.size == 1) "" else "s"}."
        }
    }

    fun clearLibraryMessage() {
        _libraryMessage.value = null
    }

    // Playback actions
    fun playTrackAt(index: Int) = playerController.playTrackAt(index)
    fun togglePlayPause() = playerController.togglePlayPause()
    fun seekTo(positionMs: Long) = playerController.seekTo(positionMs)
    fun skipNext() = playerController.skipNext()
    fun skipPrevious() = playerController.skipPrevious()
    fun toggleShuffle() = playerController.toggleShuffle()
    fun cycleRepeatMode() = playerController.cycleRepeatMode()
    fun exitEmbeddedMode() = playerController.exitEmbeddedMode()
    fun clearPlaybackError() = playerController.clearError()

    // Equalizer actions
    fun setEqEnabled(enabled: Boolean) = equalizerController.setEnabled(enabled)
    fun setBandLevel(bandIndex: Int, levelMb: Int) = equalizerController.setBandLevel(bandIndex, levelMb)
    fun applyPreset(preset: EqPreset) = equalizerController.applyPreset(preset)
    fun saveCustomPreset(name: String) = equalizerController.saveCustomPreset(name)
    fun deleteCustomPreset(presetId: String) = equalizerController.deleteCustomPreset(presetId)
    fun setBassBoost(strength: Int) = equalizerController.setBassBoost(strength)
    fun setVirtualizer(strength: Int) = equalizerController.setVirtualizer(strength)
    fun setPreampGain(gainMb: Int) = equalizerController.setPreampGain(gainMb)
    fun setGlobalOutputMixEnabled(enabled: Boolean) = equalizerController.setGlobalOutputMixEnabled(enabled)
    fun resetEqualizer() = equalizerController.resetToFlat()

    private fun publishMergedTracks(autoPlay: Boolean) {
        val savedDirectStreams = _savedOnlineTracks.value.filterNot { it.isEmbedded }
        val merged = (savedDirectStreams + importedTracks + deviceTracks + demoTracks).distinctBy { it.id }
        playerController.setTracks(merged, autoPlay = autoPlay)
    }

    override fun onCleared() {
        playerController.release()
        super.onCleared()
    }
}
