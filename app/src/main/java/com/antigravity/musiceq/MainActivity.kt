package com.antigravity.musiceq

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.antigravity.musiceq.model.PlaybackState
import com.antigravity.musiceq.ui.MusicPlayerViewModel
import com.antigravity.musiceq.ui.screens.DiscoverScreen
import com.antigravity.musiceq.ui.screens.EqualizerScreen
import com.antigravity.musiceq.ui.screens.LibraryScreen
import com.antigravity.musiceq.ui.screens.PlayerScreen
import com.antigravity.musiceq.ui.screens.SourceBadge
import com.antigravity.musiceq.ui.theme.ElectricCyan
import com.antigravity.musiceq.ui.theme.PulseEqTheme
import com.antigravity.musiceq.ui.theme.StudioBackground
import com.antigravity.musiceq.ui.theme.StudioOutline
import com.antigravity.musiceq.ui.theme.StudioSurface
import com.antigravity.musiceq.ui.theme.StudioSurfaceElevated
import com.antigravity.musiceq.ui.theme.TextSecondary

private enum class AppTab(val label: String, val icon: ImageVector) {
    PLAYER("Player", Icons.Rounded.MusicNote),
    DISCOVER("Discover", Icons.Rounded.Explore),
    EQUALIZER("Equalizer", Icons.Rounded.GraphicEq),
    LIBRARY("Library", Icons.Rounded.LibraryMusic)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PulseEqTheme {
                PulseEqApp()
            }
        }
    }
}

@Composable
private fun PulseEqApp(
    viewModel: MusicPlayerViewModel = viewModel()
) {
    val context = LocalContext.current
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val eqState by viewModel.eqState.collectAsStateWithLifecycle()
    val discoverState by viewModel.discoverState.collectAsStateWithLifecycle()
    val savedOnlineTracks by viewModel.savedOnlineTracks.collectAsStateWithLifecycle()
    val libraryMessage by viewModel.libraryMessage.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(AppTab.PLAYER) }

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.scanDeviceLibrary()
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importAudioFiles(uris)
        }
    }

    val savedIds = savedOnlineTracks.map { it.id }.toSet()
    val allPresets = viewModel.builtInPresets + eqState.customPresets
    val activePresetName = allPresets
        .find { it.id == eqState.selectedPresetId }
        ?.name ?: "Custom"

    Scaffold(
        containerColor = StudioBackground,
        bottomBar = {
            Column {
                if (currentTab != AppTab.PLAYER && playbackState.currentTrack != null) {
                    MiniPlayerBar(
                        playbackState = playbackState,
                        onOpenPlayer = { currentTab = AppTab.PLAYER },
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onSkipNext = viewModel::skipNext
                    )
                }
                HorizontalDivider(color = StudioOutline, thickness = 1.dp)
                NavigationBar(
                    containerColor = StudioSurface,
                    tonalElevation = 0.dp
                ) {
                    AppTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentTab == tab,
                            onClick = { currentTab = tab },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ElectricCyan,
                                selectedTextColor = ElectricCyan,
                                indicatorColor = ElectricCyan.copy(alpha = 0.14f),
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                AppTab.PLAYER -> PlayerScreen(
                    playbackState = playbackState,
                    eqState = eqState,
                    activePresetName = activePresetName,
                    isCurrentBookmarked = playbackState.currentTrack?.id in savedIds,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onSkipNext = viewModel::skipNext,
                    onSkipPrevious = viewModel::skipPrevious,
                    onSeekTo = viewModel::seekTo,
                    onToggleShuffle = viewModel::toggleShuffle,
                    onCycleRepeat = viewModel::cycleRepeatMode,
                    onToggleBookmark = viewModel::toggleBookmark,
                    onExitEmbeddedMode = viewModel::exitEmbeddedMode,
                    onOpenEqualizer = { currentTab = AppTab.EQUALIZER }
                )

                AppTab.DISCOVER -> DiscoverScreen(
                    discoverState = discoverState,
                    savedTrackIds = savedIds,
                    currentTrackId = playbackState.currentTrack?.id,
                    onQueryChange = viewModel::updateSearchQuery,
                    onSearchSubmit = { viewModel.executeGlobalSearch() },
                    onFilterChange = viewModel::updateSearchFilter,
                    onPlayTrack = { track ->
                        viewModel.playAnyTrack(track)
                        currentTab = AppTab.PLAYER
                    },
                    onToggleBookmark = viewModel::toggleBookmark,
                    onResolveAndPlayUrl = { url ->
                        viewModel.resolveAndPlayUrl(url, saveBookmark = true) {
                            currentTab = AppTab.PLAYER
                        }
                    }
                )

                AppTab.EQUALIZER -> EqualizerScreen(
                    eqState = eqState,
                    builtInPresets = viewModel.builtInPresets,
                    onToggleEnabled = viewModel::setEqEnabled,
                    onBandLevelChange = viewModel::setBandLevel,
                    onSelectPreset = viewModel::applyPreset,
                    onSaveCustomPreset = viewModel::saveCustomPreset,
                    onDeleteCustomPreset = viewModel::deleteCustomPreset,
                    onBassBoostChange = viewModel::setBassBoost,
                    onVirtualizerChange = viewModel::setVirtualizer,
                    onPreampChange = viewModel::setPreampGain,
                    onToggleGlobalMix = viewModel::setGlobalOutputMixEnabled,
                    onReset = viewModel::resetEqualizer
                )

                AppTab.LIBRARY -> LibraryScreen(
                    playbackState = playbackState,
                    savedOnlineTracks = savedOnlineTracks,
                    statusMessage = libraryMessage,
                    onSelectNativeTrack = { index ->
                        viewModel.playTrackAt(index)
                        currentTab = AppTab.PLAYER
                    },
                    onPlayTrack = { track ->
                        viewModel.playAnyTrack(track)
                        currentTab = AppTab.PLAYER
                    },
                    onRemoveSavedTrack = viewModel::toggleBookmark,
                    onResolveAndPlayUrl = { url ->
                        viewModel.resolveAndPlayUrl(url, saveBookmark = true) {
                            currentTab = AppTab.PLAYER
                        }
                    },
                    onImportFilesClick = {
                        filePickerLauncher.launch(arrayOf("audio/*"))
                    },
                    onScanDeviceClick = {
                        val hasPermission = ContextCompat.checkSelfPermission(
                            context,
                            audioPermission
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasPermission) {
                            viewModel.scanDeviceLibrary()
                        } else {
                            permissionLauncher.launch(audioPermission)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun MiniPlayerBar(
    playbackState: PlaybackState,
    onOpenPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit
) {
    val track = playbackState.currentTrack ?: return
    val accent = Color(track.accentColorHex)

    Surface(
        color = StudioSurfaceElevated,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenPlayer)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (!track.artworkUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = track.artworkUrl,
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (playbackState.isEmbeddedActive) {
                            SourceBadge(label = track.sourceType.badge, color = accent)
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (playbackState.isEmbeddedActive) {
                    IconButton(onClick = onOpenPlayer) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = "Open Embedded Player",
                            tint = ElectricCyan
                        )
                    }
                } else {
                    IconButton(onClick = onTogglePlayPause) {
                        Icon(
                            imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                            tint = ElectricCyan
                        )
                    }
                    IconButton(onClick = onSkipNext) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
