package com.antigravity.musiceq.model

import android.net.Uri

enum class SourceType(val displayName: String, val badge: String, val supportsDirectEq: Boolean) {
    BUILT_IN("Demo", "DEMO", true),
    LOCAL("Local", "LOCAL", true),
    AUDIUS("Audius", "AUDIUS", true),
    RADIO("Live Radio", "RADIO", true),
    CATALOG("Catalog", "PREVIEW", true),
    DIRECT_URL("Direct Stream", "STREAM", true),
    SOUNDCLOUD("SoundCloud", "SOUNDCLOUD", false),
    MIXCLOUD("Mixcloud", "MIXCLOUD", false),
    YOUTUBE("YouTube", "YOUTUBE", false),
    SPOTIFY("Spotify", "SPOTIFY", false),
    CUSTOM_EMBED("Web Embed", "EMBED", false);

    val isEmbedded: Boolean
        get() = !supportsDirectEq
}

enum class SearchFilter(val label: String) {
    ALL("All"),
    AUDIUS("Audius"),
    SOUNDCLOUD("SoundCloud"),
    MIXCLOUD("Mixcloud"),
    RADIO("Radio"),
    CATALOG("Catalog"),
    LOCAL("Local")
}

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val uri: Uri,
    val isBuiltIn: Boolean = false,
    val accentColorHex: Long = 0xFF38BDF8L,
    val sourceType: SourceType = if (isBuiltIn) SourceType.BUILT_IN else SourceType.LOCAL,
    val artworkUrl: String? = null,
    val embedUrl: String? = null,
    val externalUrl: String? = null,
    val isLiveStream: Boolean = false
) {
    val isEmbedded: Boolean
        get() = sourceType.isEmbedded || !embedUrl.isNullOrBlank()
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

data class PlaybackState(
    val tracks: List<Track> = emptyList(),
    val currentTrackIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.ALL,
    val activeEmbeddedTrack: Track? = null,
    val playbackError: String? = null
) {
    val currentTrack: Track?
        get() = activeEmbeddedTrack ?: tracks.getOrNull(currentTrackIndex)

    val isEmbeddedActive: Boolean
        get() = activeEmbeddedTrack != null
}
