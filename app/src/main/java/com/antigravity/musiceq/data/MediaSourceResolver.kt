package com.antigravity.musiceq.data

import com.antigravity.musiceq.model.SourceType
import java.net.URLEncoder

data class ResolvedMediaSource(
    val sourceType: SourceType,
    val title: String,
    val artist: String,
    val streamOrPageUrl: String,
    val embedUrl: String?,
    val externalUrl: String,
    val artworkUrl: String? = null,
    val isLiveStream: Boolean = false
)

object MediaSourceResolver {

    private val iframeSrcRegex = Regex("""src\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val youtubeIdRegex = Regex("""(?:v=|youtu\.be/|embed/|shorts/)([A-Za-z0-9_-]{11})""")
    private val spotifyPathRegex = Regex("""open\.spotify\.com/(?:intl-[a-z-]+/)?(track|album|playlist|episode|show)/([A-Za-z0-9]+)""")
    private val directAudioExtensions = listOf(
        ".mp3", ".m4a", ".aac", ".ogg", ".opus", ".wav", ".flac", ".m3u8", ".mpd"
    )

    fun isProbableUrlOrEmbed(input: String): Boolean {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed.contains("<iframe", ignoreCase = true)) return true
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            return true
        }
        val lower = trimmed.lowercase()
        return lower.startsWith("soundcloud.com/") ||
            lower.startsWith("m.soundcloud.com/") ||
            lower.startsWith("youtu.be/") ||
            lower.startsWith("youtube.com/") ||
            lower.startsWith("www.youtube.com/") ||
            lower.startsWith("open.spotify.com/") ||
            lower.startsWith("mixcloud.com/") ||
            lower.startsWith("www.mixcloud.com/")
    }

    fun extractIframeSrc(input: String): String? {
        val match = iframeSrcRegex.find(input) ?: return null
        return match.groupValues.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun normalizeUrl(rawInput: String): String {
        val trimmed = rawInput.trim()
        val fromIframe = if (trimmed.contains("<iframe", ignoreCase = true)) {
            extractIframeSrc(trimmed) ?: trimmed
        } else {
            trimmed
        }
        return when {
            fromIframe.startsWith("http://", ignoreCase = true) ||
                fromIframe.startsWith("https://", ignoreCase = true) -> fromIframe
            fromIframe.startsWith("//") -> "https:$fromIframe"
            else -> "https://$fromIframe"
        }
    }

    fun buildSoundCloudEmbedUrl(trackOrSetUrl: String): String {
        if (trackOrSetUrl.contains("w.soundcloud.com/player", ignoreCase = true)) {
            return trackOrSetUrl
        }
        val encoded = URLEncoder.encode(trackOrSetUrl, "UTF-8")
        return "https://w.soundcloud.com/player/?url=$encoded&color=%2338bdf8&auto_play=true&hide_related=false&show_comments=false&show_user=true&show_reposts=false&show_teaser=true&visual=true"
    }

    fun buildMixcloudEmbedUrl(feedKeyOrUrl: String): String {
        if (feedKeyOrUrl.contains("player-widget.mixcloud.com", ignoreCase = true)) {
            return feedKeyOrUrl
        }
        val feedPath = feedKeyOrUrl
            .removePrefix("https://www.mixcloud.com")
            .removePrefix("http://www.mixcloud.com")
            .removePrefix("https://mixcloud.com")
            .removePrefix("http://mixcloud.com")
            .let { if (it.startsWith("/")) it else "/$it" }
        val encoded = URLEncoder.encode(feedPath, "UTF-8")
        return "https://player-widget.mixcloud.com/widget/iframe/?hide_cover=1&light=0&autoplay=1&feed=$encoded"
    }

    fun extractYouTubeVideoId(url: String): String? {
        return youtubeIdRegex.find(url)?.groupValues?.getOrNull(1)
    }

    fun buildYouTubeEmbedUrl(videoId: String): String {
        return "https://www.youtube.com/embed/$videoId?autoplay=1&playsinline=1&rel=0"
    }

    fun buildSpotifyEmbedUrl(url: String): String? {
        if (url.contains("open.spotify.com/embed/", ignoreCase = true)) return url
        val match = spotifyPathRegex.find(url) ?: return null
        val kind = match.groupValues[1]
        val id = match.groupValues[2]
        return "https://open.spotify.com/embed/$kind/$id?utm_source=generator&theme=0"
    }

    fun resolveSync(rawInput: String): ResolvedMediaSource {
        val url = normalizeUrl(rawInput)
        val lower = url.lowercase()
        val pathOnly = lower.substringBefore("?").substringBefore("#")

        // 1. Direct Audio Stream (ExoPlayer + Full Hardware EQ)
        if (directAudioExtensions.any { pathOnly.endsWith(it) } || lower.contains("/v1/tracks/") && lower.contains("/stream")) {
            val inferredName = url.substringBefore("?").substringAfterLast('/')
                .substringBeforeLast('.')
                .replace('-', ' ')
                .replace('_', ' ')
                .ifBlank { "Direct Audio Stream" }
            return ResolvedMediaSource(
                sourceType = SourceType.DIRECT_URL,
                title = inferredName,
                artist = "Direct Audio Stream",
                streamOrPageUrl = url,
                embedUrl = null,
                externalUrl = url,
                isLiveStream = pathOnly.endsWith(".m3u8")
            )
        }

        // 2. SoundCloud
        if (lower.contains("soundcloud.com")) {
            val slug = url.substringBefore("?").trimEnd('/').substringAfterLast('/')
                .replace('-', ' ')
                .replaceFirstChar { it.uppercase() }
                .ifBlank { "SoundCloud Track" }
            return ResolvedMediaSource(
                sourceType = SourceType.SOUNDCLOUD,
                title = slug,
                artist = "SoundCloud",
                streamOrPageUrl = url,
                embedUrl = buildSoundCloudEmbedUrl(url),
                externalUrl = url
            )
        }

        // 3. Mixcloud
        if (lower.contains("mixcloud.com")) {
            val slug = url.substringBefore("?").trimEnd('/').substringAfterLast('/')
                .replace('-', ' ')
                .replaceFirstChar { it.uppercase() }
                .ifBlank { "Mixcloud Mix" }
            return ResolvedMediaSource(
                sourceType = SourceType.MIXCLOUD,
                title = slug,
                artist = "Mixcloud",
                streamOrPageUrl = url,
                embedUrl = buildMixcloudEmbedUrl(url),
                externalUrl = url
            )
        }

        // 4. YouTube / YouTube Music
        if (lower.contains("youtube.com") || lower.contains("youtu.be")) {
            val videoId = extractYouTubeVideoId(url)
            val embed = if (videoId != null) buildYouTubeEmbedUrl(videoId) else url
            val thumb = videoId?.let { "https://img.youtube.com/vi/$it/hqdefault.jpg" }
            return ResolvedMediaSource(
                sourceType = SourceType.YOUTUBE,
                title = "YouTube Audio",
                artist = "YouTube Embed",
                streamOrPageUrl = url,
                embedUrl = embed,
                externalUrl = url,
                artworkUrl = thumb
            )
        }

        // 5. Spotify
        if (lower.contains("spotify.com")) {
            val embed = buildSpotifyEmbedUrl(url) ?: url
            return ResolvedMediaSource(
                sourceType = SourceType.SPOTIFY,
                title = "Spotify Embed",
                artist = "Spotify",
                streamOrPageUrl = url,
                embedUrl = embed,
                externalUrl = url
            )
        }

        // 6. Generic Embedded Source (Bandcamp, Vimeo, custom iframe, web radio player)
        val host = url.substringAfter("://").substringBefore("/").removePrefix("www.")
        return ResolvedMediaSource(
            sourceType = SourceType.CUSTOM_EMBED,
            title = host.ifBlank { "Embedded Player" },
            artist = "Web Embed",
            streamOrPageUrl = url,
            embedUrl = url,
            externalUrl = url
        )
    }
}
