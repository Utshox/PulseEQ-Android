package com.antigravity.musiceq.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.antigravity.musiceq.audio.EqPresetCalculator
import com.antigravity.musiceq.model.SearchFilter
import com.antigravity.musiceq.model.SourceType
import com.antigravity.musiceq.model.Track
import com.antigravity.musiceq.ui.DiscoverUiState
import com.antigravity.musiceq.ui.components.SoundCloudSearchBrowserDialog
import com.antigravity.musiceq.ui.theme.ElectricCyan
import com.antigravity.musiceq.ui.theme.StudioEmerald
import com.antigravity.musiceq.ui.theme.StudioOutline
import com.antigravity.musiceq.ui.theme.StudioSurface
import com.antigravity.musiceq.ui.theme.StudioSurfaceElevated
import com.antigravity.musiceq.ui.theme.TextSecondary

@Composable
fun DiscoverScreen(
    discoverState: DiscoverUiState,
    savedTrackIds: Set<String>,
    currentTrackId: String?,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onFilterChange: (SearchFilter) -> Unit,
    onPlayTrack: (Track) -> Unit,
    onToggleBookmark: (Track) -> Unit,
    onResolveAndPlayUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    var showPasteUrlDialog by remember { mutableStateOf(false) }
    var showSoundCloudBrowser by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Text(
            text = "Global Discover",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Search Audius, SoundCloud, Mixcloud, Radio, Catalog & paste any embed URL",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Global Search Bar (also accepts pasted SoundCloud / YouTube / Spotify / MP3 URLs)
        OutlinedTextField(
            value = discoverState.query,
            onValueChange = onQueryChange,
            placeholder = {
                Text(
                    "Search tracks, artists, radio — or paste URL...",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = ElectricCyan)
            },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (discoverState.query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear", tint = TextSecondary)
                        }
                    }
                    IconButton(onClick = {
                        focusManager.clearFocus()
                        onSearchSubmit()
                    }) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Go", tint = ElectricCyan)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    focusManager.clearFocus()
                    onSearchSubmit()
                }
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ElectricCyan,
                unfocusedBorderColor = StudioOutline,
                focusedContainerColor = StudioSurface,
                unfocusedContainerColor = StudioSurface
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Quick Action buttons: Paste Embed/Stream URL + Live SoundCloud Search Browser
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { showPasteUrlDialog = true },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCyan,
                    contentColor = Color(0xFF04131D)
                ),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Paste URL / Embed", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }

            OutlinedButton(
                onClick = { showSoundCloudBrowser = true },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    Icons.Rounded.Cloud,
                    contentDescription = null,
                    tint = Color(0xFFFF5500),
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("SoundCloud Web", style = MaterialTheme.typography.labelLarge, color = Color(0xFFFF7A33))
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Source Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SearchFilter.entries.forEach { filter ->
                val selected = discoverState.filter == filter
                FilterChip(
                    selected = selected,
                    onClick = { onFilterChange(filter) },
                    label = { Text(filter.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricCyan.copy(alpha = 0.2f),
                        selectedLabelColor = ElectricCyan,
                        containerColor = StudioSurface,
                        labelColor = TextSecondary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = StudioOutline,
                        selectedBorderColor = ElectricCyan
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Section subtitle & warnings
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (discoverState.isTrendingMode) {
                    "TRENDING & FEATURED STREAMS"
                } else {
                    "RESULTS FOR \"${discoverState.query.uppercase()}\""
                },
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${discoverState.results.size} items",
                style = MaterialTheme.typography.labelSmall,
                color = ElectricCyan
            )
        }

        if (discoverState.warnings.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = discoverState.warnings.joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFFBBF24)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (discoverState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = ElectricCyan)
                    Text(
                        text = "Searching global sources...",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier.weight(1f)
            ) {
                // Direct SoundCloud Web Search card when user entered a query
                if (!discoverState.isTrendingMode &&
                    (discoverState.filter == SearchFilter.ALL || discoverState.filter == SearchFilter.SOUNDCLOUD)
                ) {
                    item(key = "sc_web_shortcut") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFFFF5500).copy(alpha = 0.12f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFFFF5500).copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { showSoundCloudBrowser = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TravelExplore,
                                    contentDescription = null,
                                    tint = Color(0xFFFF6E24),
                                    modifier = Modifier.size(28.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Search \"${discoverState.query}\" live on SoundCloud",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFFFB088)
                                    )
                                    Text(
                                        text = "Browse SoundCloud inside PulseEQ and load any track into the embedded player",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                if (discoverState.results.isEmpty()) {
                    item(key = "empty_results") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = StudioSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, StudioOutline, RoundedCornerShape(16.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "No tracks matched this filter",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Try switching filter to All, searching on SoundCloud Web, or pasting any audio/embed URL.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }

                items(items = discoverState.results, key = { it.id }) { track ->
                    DiscoverTrackRow(
                        track = track,
                        isPlayingCurrent = track.id == currentTrackId,
                        isSaved = track.id in savedTrackIds,
                        onPlay = { onPlayTrack(track) },
                        onToggleBookmark = { onToggleBookmark(track) }
                    )
                }
            }
        }
    }

    if (showPasteUrlDialog) {
        PasteSourceUrlDialog(
            onDismiss = { showPasteUrlDialog = false },
            onSubmit = { url ->
                showPasteUrlDialog = false
                onResolveAndPlayUrl(url)
            }
        )
    }

    if (showSoundCloudBrowser) {
        SoundCloudSearchBrowserDialog(
            initialQuery = discoverState.query,
            onDismiss = { showSoundCloudBrowser = false },
            onEmbedUrlPicked = { pickedUrl ->
                showSoundCloudBrowser = false
                onResolveAndPlayUrl(pickedUrl)
            }
        )
    }
}

@Composable
private fun DiscoverTrackRow(
    track: Track,
    isPlayingCurrent: Boolean,
    isSaved: Boolean,
    onPlay: () -> Unit,
    onToggleBookmark: () -> Unit
) {
    val accent = Color(track.accentColorHex)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isPlayingCurrent) StudioSurfaceElevated else StudioSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (isPlayingCurrent) ElectricCyan.copy(alpha = 0.7f) else StudioOutline,
                shape = RoundedCornerShape(16.dp)
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onPlay)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Artwork or fallback icon
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.18f)),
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
                        imageVector = when (track.sourceType) {
                            SourceType.RADIO -> Icons.Rounded.Radio
                            SourceType.SOUNDCLOUD -> Icons.Rounded.Cloud
                            else -> Icons.Rounded.MusicNote
                        },
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isPlayingCurrent) ElectricCyan else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SourceBadge(label = track.sourceType.badge, color = accent)
                    if (track.sourceType.supportsDirectEq) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = StudioEmerald,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "EQ",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioEmerald,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        Text(
                            text = "EMBED",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }

                    val durationLabel = when {
                        track.isLiveStream -> "LIVE"
                        track.durationMs > 0L -> EqPresetCalculator.formatDuration(track.durationMs)
                        else -> ""
                    }
                    if (durationLabel.isNotEmpty()) {
                        Text(
                            text = "· $durationLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            if (!track.isBuiltIn && track.sourceType != SourceType.LOCAL) {
                IconButton(onClick = onToggleBookmark) {
                    Icon(
                        imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = if (isSaved) "Remove bookmark" else "Save to Library",
                        tint = if (isSaved) ElectricCyan else TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun SourceBadge(label: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun PasteSourceUrlDialog(
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var input by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        title = {
            Text(
                text = "Play URL or Embed Source",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Paste a SoundCloud, YouTube, Spotify, Mixcloud, Bandcamp link, an <iframe> embed snippet, or any direct .mp3 / .m4a / .m3u8 stream URL:",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("https://soundcloud.com/artist/track") },
                    minLines = 2,
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = StudioOutline
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (input.isNotBlank()) onSubmit(input.trim()) },
                enabled = input.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCyan,
                    contentColor = Color(0xFF04131D)
                )
            ) {
                Text("Play & Save", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
