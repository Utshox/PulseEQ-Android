package com.antigravity.musiceq.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.antigravity.musiceq.audio.EqPresetCalculator
import com.antigravity.musiceq.model.EqState
import com.antigravity.musiceq.model.PlaybackState
import com.antigravity.musiceq.model.RepeatMode
import com.antigravity.musiceq.model.SourceType
import com.antigravity.musiceq.model.Track
import com.antigravity.musiceq.ui.components.EmbeddedPlayerView
import com.antigravity.musiceq.ui.theme.ElectricCyan
import com.antigravity.musiceq.ui.theme.ElectricViolet
import com.antigravity.musiceq.ui.theme.StudioEmerald
import com.antigravity.musiceq.ui.theme.StudioOutline
import com.antigravity.musiceq.ui.theme.StudioSurface
import com.antigravity.musiceq.ui.theme.StudioSurfaceElevated
import com.antigravity.musiceq.ui.theme.TextSecondary

@Composable
fun PlayerScreen(
    playbackState: PlaybackState,
    eqState: EqState,
    activePresetName: String,
    isCurrentBookmarked: Boolean,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleBookmark: (Track) -> Unit,
    onExitEmbeddedMode: () -> Unit,
    onOpenEqualizer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val embeddedTrack = playbackState.activeEmbeddedTrack
    val track = playbackState.currentTrack
    val accentColor = Color(track?.accentColorHex ?: 0xFF38BDF8L)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top header with source + EQ status pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (embeddedTrack != null) "EMBEDDED STREAM" else "NOW PLAYING",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = track?.album ?: "PulseEQ Studio",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = RoundedCornerShape(50),
                color = if (eqState.enabled) ElectricCyan.copy(alpha = 0.14f) else StudioSurfaceElevated,
                modifier = Modifier
                    .border(
                        width = 1.dp,
                        color = if (eqState.enabled) ElectricCyan.copy(alpha = 0.5f) else StudioOutline,
                        shape = RoundedCornerShape(50)
                    )
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onOpenEqualizer)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = "Open Equalizer",
                        tint = if (eqState.enabled) ElectricCyan else TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (eqState.enabled) "EQ: $activePresetName" else "EQ Off",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (eqState.enabled) ElectricCyan else TextSecondary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        if (embeddedTrack != null && !embeddedTrack.embedUrl.isNullOrBlank()) {
            // === EMBEDDED MEDIA PLAYER MODE (SoundCloud, Mixcloud, YouTube, Spotify, etc.) ===
            EmbeddedPlayerView(
                embedUrl = embeddedTrack.embedUrl,
                sourceType = embeddedTrack.sourceType
            )

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SourceBadge(label = embeddedTrack.sourceType.badge, color = accentColor)
                        if (eqState.globalOutputMixEnabled && eqState.enabled) {
                            SourceBadge(label = "GLOBAL EQ", color = StudioEmerald)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = embeddedTrack.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = embeddedTrack.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(onClick = { onToggleBookmark(embeddedTrack) }) {
                    Icon(
                        imageVector = if (isCurrentBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = "Save bookmark",
                        tint = if (isCurrentBookmarked) ElectricCyan else TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Hint card for applying Global Output Mix EQ to embedded streams
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = StudioSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, StudioOutline, RoundedCornerShape(14.dp))
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenEqualizer)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = if (eqState.globalOutputMixEnabled) StudioEmerald else ElectricCyan
                    )
                    Text(
                        text = if (eqState.globalOutputMixEnabled) {
                            "Global Output Mix EQ is enabled for embedded playback. Tap to tune bands."
                        } else {
                            "Tip: Enable Global Output Mix in Equalizer to apply EQ & Bass Boost to embedded players."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onExitEmbeddedMode,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.QueueMusic, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Native Queue")
                }

                if (!embeddedTrack.externalUrl.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(embeddedTrack.externalUrl))
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open Source")
                    }
                }
            }
        } else {
            // === NATIVE EXOPLAYER MODE (Local, Demo, Audius, Live Radio, Catalog, Direct Stream) ===
            val durationMs = playbackState.durationMs.coerceAtLeast(1L)
            var isScrubbing by remember { mutableStateOf(false) }
            var scrubPosition by remember { mutableFloatStateOf(0f) }

            val sliderValue = if (isScrubbing) {
                scrubPosition
            } else {
                (playbackState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            }

            // Dynamic Artwork Card with real album art or studio spectrum
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.35f),
                                StudioSurface,
                                ElectricViolet.copy(alpha = 0.28f)
                            )
                        )
                    )
                    .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(28.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (!track?.artworkUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = track?.artworkUrl,
                        contentDescription = track?.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Subtle bottom scrim + spectrum bar overlay
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color(0xCC0B0E14))
                                )
                            )
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedSpectrumBars(
                            isPlaying = playbackState.isPlaying,
                            accentColor = accentColor,
                            bandBoosts = eqState.bands.map { it.levelMb }
                        )
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(88.dp)
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (track?.sourceType == SourceType.RADIO) {
                                    Icons.Rounded.Radio
                                } else {
                                    Icons.Rounded.MusicNote
                                },
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(46.dp)
                            )
                        }

                        AnimatedSpectrumBars(
                            isPlaying = playbackState.isPlaying,
                            accentColor = accentColor,
                            bandBoosts = eqState.bands.map { it.levelMb }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Track metadata + source badge + bookmark button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (track != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SourceBadge(label = track.sourceType.badge, color = accentColor)
                            SourceBadge(label = "HARDWARE EQ", color = StudioEmerald)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    Text(
                        text = track?.title ?: "No Track Selected",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = track?.artist ?: "Pick a song from Discover or Library",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (track != null && !track.isBuiltIn && track.sourceType != SourceType.LOCAL) {
                    IconButton(onClick = { onToggleBookmark(track) }) {
                        Icon(
                            imageVector = if (isCurrentBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "Bookmark stream",
                            tint = if (isCurrentBookmarked) ElectricCyan else TextSecondary
                        )
                    }
                }
            }

            if (!playbackState.playbackError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFEF4444).copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = playbackState.playbackError,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFCA5A5),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Seek bar & timestamps (or Live Stream indicator)
            if (track?.isLiveStream == true) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StudioSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, StudioOutline, RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(if (playbackState.isPlaying) Color(0xFFEF4444) else TextSecondary)
                            )
                            Text(
                                text = if (playbackState.isBuffering) "Connecting live stream..." else "LIVE RADIO STREAM",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = EqPresetCalculator.formatDuration(playbackState.positionMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                Slider(
                    value = sliderValue,
                    onValueChange = {
                        isScrubbing = true
                        scrubPosition = it
                    },
                    onValueChangeFinished = {
                        isScrubbing = false
                        onSeekTo((scrubPosition * durationMs).toLong())
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = ElectricCyan,
                        activeTrackColor = ElectricCyan,
                        inactiveTrackColor = StudioOutline
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val displayedPos = if (isScrubbing) (scrubPosition * durationMs).toLong() else playbackState.positionMs
                    Text(
                        text = EqPresetCalculator.formatDuration(displayedPos),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    Text(
                        text = EqPresetCalculator.formatDuration(playbackState.durationMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Playback Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleShuffle) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (playbackState.shuffleEnabled) ElectricCyan else TextSecondary
                    )
                }

                IconButton(
                    onClick = onSkipPrevious,
                    modifier = Modifier.size(52.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(34.dp)
                    )
                }

                FilledIconButton(
                    onClick = onTogglePlayPause,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = ElectricCyan,
                        contentColor = Color(0xFF04131D)
                    ),
                    modifier = Modifier.size(72.dp)
                ) {
                    if (playbackState.isBuffering) {
                        CircularProgressIndicator(
                            color = Color(0xFF04131D),
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(28.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier.size(52.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(34.dp)
                    )
                }

                IconButton(onClick = onCycleRepeat) {
                    Icon(
                        imageVector = when (playbackState.repeatMode) {
                            RepeatMode.ONE -> Icons.Rounded.RepeatOne
                            else -> Icons.Rounded.Repeat
                        },
                        contentDescription = "Repeat Mode",
                        tint = if (playbackState.repeatMode != RepeatMode.OFF) ElectricCyan else TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimatedSpectrumBars(
    isPlaying: Boolean,
    accentColor: Color,
    bandBoosts: List<Int>
) {
    val transition = rememberInfiniteTransition(label = "spectrum")
    val barDurations = listOf(460, 620, 410, 560, 490, 670, 430)
    val animatedHeights = barDurations.mapIndexed { idx, duration ->
        val bandMb = if (bandBoosts.isNotEmpty()) {
            bandBoosts[idx * bandBoosts.size / barDurations.size]
        } else {
            0
        }
        val boostFactor = ((bandMb + 1500f) / 3000f).coerceIn(0.35f, 1.0f)
        if (isPlaying) {
            transition.animateFloat(
                initialValue = 0.22f,
                targetValue = (0.45f + 0.55f * boostFactor).coerceIn(0.45f, 1f),
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = duration, easing = LinearEasing),
                    repeatMode = AnimRepeatMode.Reverse
                ),
                label = "bar_$idx"
            ).value
        } else {
            0.22f + 0.28f * boostFactor
        }
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(36.dp)
    ) {
        animatedHeights.forEach { frac ->
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height((36f * frac).dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(accentColor.copy(alpha = if (isPlaying) 0.92f else 0.45f))
            )
        }
    }
}
