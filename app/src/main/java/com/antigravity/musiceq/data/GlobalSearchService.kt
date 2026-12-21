package com.antigravity.musiceq.data

import android.net.Uri
import com.antigravity.musiceq.model.SearchFilter
import com.antigravity.musiceq.model.SourceType
import com.antigravity.musiceq.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs

data class ParsedRemoteTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val playUrl: String,
    val sourceType: SourceType,
    val artworkUrl: String? = null,
    val embedUrl: String? = null,
    val externalUrl: String? = null,
    val isLiveStream: Boolean = false
)

data class GlobalSearchResults(
    val query: String,
    val tracks: List<Track>,
    val warnings: List<String> = emptyList()
)

class GlobalSearchService {

    private val accentBySource = mapOf(
        SourceType.AUDIUS to 0xFFCC0FE0L,
        SourceType.SOUNDCLOUD to 0xFFFF5500L,
        SourceType.MIXCLOUD to 0xFF5000FFL,
        SourceType.RADIO to 0xFF34D399L,
        SourceType.CATALOG to 0xFF38BDF8L,
        SourceType.YOUTUBE to 0xFFEF4444L,
        SourceType.SPOTIFY to 0xFF22C55EL,
        SourceType.DIRECT_URL to 0xFFFBBF24L,
        SourceType.CUSTOM_EMBED to 0xFF818CF8L
    )

    val featuredSoundCloudTracks: List<ParsedRemoteTrack> = listOf(
        ParsedRemoteTrack(
            id = "sc_featured_1",
            title = "Pegboard Nerds - Disconnected",
            artist = "Monstercat",
            album = "SoundCloud Featured",
            durationMs = 240_000L,
            playUrl = "https://soundcloud.com/monstercat/pegboard-nerds-disconnected",
            sourceType = SourceType.SOUNDCLOUD,
            embedUrl = MediaSourceResolver.buildSoundCloudEmbedUrl("https://soundcloud.com/monstercat/pegboard-nerds-disconnected"),
            externalUrl = "https://soundcloud.com/monstercat/pegboard-nerds-disconnected"
        ),
        ParsedRemoteTrack(
            id = "sc_featured_2",
            title = "Tristam & Braken - Flight",
            artist = "Monstercat",
            album = "SoundCloud Featured",
            durationMs = 219_000L,
            playUrl = "https://soundcloud.com/monstercat/tristam-braken-flight",
            sourceType = SourceType.SOUNDCLOUD,
            embedUrl = MediaSourceResolver.buildSoundCloudEmbedUrl("https://soundcloud.com/monstercat/tristam-braken-flight"),
            externalUrl = "https://soundcloud.com/monstercat/tristam-braken-flight"
        ),
        ParsedRemoteTrack(
            id = "sc_featured_3",
            title = "DEAF KEV - Invincible",
            artist = "NCS (NoCopyrightSounds)",
            album = "SoundCloud Featured",
            durationMs = 273_000L,
            playUrl = "https://soundcloud.com/nocopyrightsounds/deaf-kev-invincible-ncs-release",
            sourceType = SourceType.SOUNDCLOUD,
            embedUrl = MediaSourceResolver.buildSoundCloudEmbedUrl("https://soundcloud.com/nocopyrightsounds/deaf-kev-invincible-ncs-release"),
            externalUrl = "https://soundcloud.com/nocopyrightsounds/deaf-kev-invincible-ncs-release"
        ),
        ParsedRemoteTrack(
            id = "sc_featured_4",
            title = "Flickermood",
            artist = "Forss",
            album = "SoundCloud Classic",
            durationMs = 225_000L,
            playUrl = "https://soundcloud.com/forss/flickermood",
            sourceType = SourceType.SOUNDCLOUD,
            embedUrl = MediaSourceResolver.buildSoundCloudEmbedUrl("https://soundcloud.com/forss/flickermood"),
            externalUrl = "https://soundcloud.com/forss/flickermood"
        )
    )

    suspend fun loadTrendingAndFeatured(): GlobalSearchResults = withContext(Dispatchers.IO) {
        coroutineScope {
            val audiusDeferred = async {
                runCatching {
                    val body = httpGet("$AUDIUS_BASE/v1/tracks/trending?app_name=$APP_NAME&limit=10")
                    parseAudiusResponse(body)
                }
            }
            val radioDeferred = async {
                runCatching {
                    val body = fetchRadioBrowser("/json/stations/topclick/6")
                    parseRadioBrowserResponse(body)
                }
            }

            val warnings = mutableListOf<String>()
            val audius = audiusDeferred.await().getOrElse {
                warnings.add("Audius trending unavailable")
                emptyList()
            }
            val radio = radioDeferred.await().getOrElse {
                warnings.add("Live Radio directory unavailable")
                emptyList()
            }

            val combined = (audius.take(6) + featuredSoundCloudTracks + radio.take(4) + audius.drop(6))
                .map { it.toTrack() }

            GlobalSearchResults(
                query = "",
                tracks = combined,
                warnings = warnings
            )
        }
    }

    suspend fun searchGlobal(
        rawQuery: String,
        filter: SearchFilter,
        localTracks: List<Track>
    ): GlobalSearchResults = withContext(Dispatchers.IO) {
        val query = rawQuery.trim()
        if (query.isEmpty()) {
            return@withContext loadTrendingAndFeatured()
        }

        // Direct URL or iframe embed pasted into global search bar
        if (MediaSourceResolver.isProbableUrlOrEmbed(query)) {
            val resolved = resolveUrlWithOEmbed(query)
            return@withContext GlobalSearchResults(
                query = query,
                tracks = listOf(resolved)
            )
        }

        val encoded = URLEncoder.encode(query, "UTF-8")
        val wantLocal = filter == SearchFilter.ALL || filter == SearchFilter.LOCAL
        val wantAudius = filter == SearchFilter.ALL || filter == SearchFilter.AUDIUS
        val wantSoundCloud = filter == SearchFilter.ALL || filter == SearchFilter.SOUNDCLOUD
        val wantMixcloud = filter == SearchFilter.ALL || filter == SearchFilter.MIXCLOUD
        val wantRadio = filter == SearchFilter.ALL || filter == SearchFilter.RADIO
        val wantCatalog = filter == SearchFilter.ALL || filter == SearchFilter.CATALOG

        coroutineScope {
            val localMatches = if (wantLocal) {
                localTracks.filter {
                    it.title.contains(query, ignoreCase = true) ||
                        it.artist.contains(query, ignoreCase = true) ||
                        it.album.contains(query, ignoreCase = true)
                }
            } else {
                emptyList()
            }

            val audiusJob = if (wantAudius) {
                async {
                    runCatching {
                        val body = httpGet("$AUDIUS_BASE/v1/tracks/search?query=$encoded&app_name=$APP_NAME&limit=10")
                        parseAudiusResponse(body)
                    }
                }
            } else null

            val mixcloudJob = if (wantMixcloud) {
                async {
                    runCatching {
                        val body = httpGet("https://api.mixcloud.com/search/?q=$encoded&type=cloudcast&limit=6")
                        parseMixcloudResponse(body)
                    }
                }
            } else null

            val radioJob = if (wantRadio) {
                async {
                    runCatching {
                        val body = fetchRadioBrowser("/json/stations/search?name=$encoded&limit=6&hidebroken=true&order=clickcount&reverse=true")
                        parseRadioBrowserResponse(body)
                    }
                }
            } else null

            val catalogJob = if (wantCatalog) {
                async {
                    runCatching {
                        val body = httpGet("https://itunes.apple.com/search?term=$encoded&media=music&entity=song&limit=8")
                        parseItunesResponse(body)
                    }
                }
            } else null

            val warnings = mutableListOf<String>()
            val audius = audiusJob?.await()?.getOrElse {
                warnings.add("Audius search offline")
                emptyList()
            } ?: emptyList()

            val mixcloud = mixcloudJob?.await()?.getOrElse {
                warnings.add("Mixcloud search offline")
                emptyList()
            } ?: emptyList()

            val radio = radioJob?.await()?.getOrElse {
                warnings.add("Radio search offline")
                emptyList()
            } ?: emptyList()

            val catalog = catalogJob?.await()?.getOrElse {
                warnings.add("Catalog search offline")
                emptyList()
            } ?: emptyList()

            val soundCloudMatches = if (wantSoundCloud) {
                featuredSoundCloudTracks.filter {
                    it.title.contains(query, ignoreCase = true) ||
                        it.artist.contains(query, ignoreCase = true)
                }
            } else {
                emptyList()
            }

            // Interleave remote results nicely so user sees variety when filter == ALL
            val remoteTracks = buildList {
                if (filter == SearchFilter.ALL) {
                    val maxLen = maxOf(audius.size, catalog.size, mixcloud.size, radio.size, soundCloudMatches.size)
                    for (i in 0 until maxLen) {
                        audius.getOrNull(i)?.let { add(it.toTrack()) }
                        soundCloudMatches.getOrNull(i)?.let { add(it.toTrack()) }
                        catalog.getOrNull(i)?.let { add(it.toTrack()) }
                        mixcloud.getOrNull(i)?.let { add(it.toTrack()) }
                        radio.getOrNull(i)?.let { add(it.toTrack()) }
                    }
                } else {
                    (audius + soundCloudMatches + mixcloud + radio + catalog).forEach { add(it.toTrack()) }
                }
            }

            GlobalSearchResults(
                query = query,
                tracks = localMatches + remoteTracks,
                warnings = warnings
            )
        }
    }

    suspend fun resolveUrlWithOEmbed(rawInput: String): Track = withContext(Dispatchers.IO) {
        val base = MediaSourceResolver.resolveSync(rawInput)
        val enriched = when (base.sourceType) {
            SourceType.SOUNDCLOUD -> enrichWithSoundCloudOEmbed(base)
            SourceType.YOUTUBE -> enrichWithYouTubeOEmbed(base)
            else -> base
        }

        val accent = accentBySource[enriched.sourceType] ?: 0xFF38BDF8L
        Track(
            id = "url_${abs(enriched.externalUrl.hashCode())}",
            title = enriched.title,
            artist = enriched.artist,
            album = enriched.sourceType.displayName,
            durationMs = 0L,
            uri = Uri.parse(enriched.streamOrPageUrl),
            isBuiltIn = false,
            accentColorHex = accent,
            sourceType = enriched.sourceType,
            artworkUrl = enriched.artworkUrl,
            embedUrl = enriched.embedUrl,
            externalUrl = enriched.externalUrl,
            isLiveStream = enriched.isLiveStream
        )
    }

    private fun enrichWithSoundCloudOEmbed(base: ResolvedMediaSource): ResolvedMediaSource {
        return runCatching {
            val encoded = URLEncoder.encode(base.externalUrl, "UTF-8")
            val body = httpGet("https://soundcloud.com/oembed?format=json&url=$encoded")
            parseSoundCloudOEmbed(body, base)
        }.getOrDefault(base)
    }

    private fun enrichWithYouTubeOEmbed(base: ResolvedMediaSource): ResolvedMediaSource {
        return runCatching {
            val encoded = URLEncoder.encode(base.externalUrl, "UTF-8")
            val body = httpGet("https://www.youtube.com/oembed?format=json&url=$encoded")
            val obj = JSONObject(body)
            base.copy(
                title = obj.optString("title").ifBlank { base.title },
                artist = obj.optString("author_name").ifBlank { base.artist },
                artworkUrl = obj.optString("thumbnail_url").ifBlank { base.artworkUrl ?: "" }.ifBlank { null }
            )
        }.getOrDefault(base)
    }

    private fun fetchRadioBrowser(pathAndQuery: String): String {
        var lastError: Exception? = null
        for (host in RADIO_HOSTS) {
            try {
                return httpGet("$host$pathAndQuery")
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("No radio directory host reachable")
    }

    private fun httpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 9_000
            readTimeout = 9_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "PulseEQ-Android/2.0")
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code for $urlString")
            }
            BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun ParsedRemoteTrack.toTrack(): Track {
        val accent = accentBySource[sourceType] ?: 0xFF38BDF8L
        return Track(
            id = id,
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            uri = Uri.parse(playUrl),
            isBuiltIn = false,
            accentColorHex = accent,
            sourceType = sourceType,
            artworkUrl = artworkUrl,
            embedUrl = embedUrl,
            externalUrl = externalUrl,
            isLiveStream = isLiveStream
        )
    }

    companion object {
        private const val AUDIUS_BASE = "https://api.audius.co"
        private const val APP_NAME = "PulseEQ"
        private val RADIO_HOSTS = listOf(
            "https://de1.api.radio-browser.info",
            "https://nl1.api.radio-browser.info",
            "https://at1.api.radio-browser.info"
        )

        fun parseAudiusResponse(json: String): List<ParsedRemoteTrack> {
            val root = JSONObject(json)
            val data = root.optJSONArray("data") ?: return emptyList()
            return buildList {
                for (i in 0 until data.length()) {
                    val item = data.optJSONObject(i) ?: continue
                    val id = item.optString("id").trim()
                    if (id.isEmpty()) continue
                    if (item.has("is_streamable") && !item.optBoolean("is_streamable", true)) continue

                    val title = item.optString("title").ifBlank { "Untitled Track" }
                    val user = item.optJSONObject("user")
                    val artist = user?.optString("name")?.ifBlank { null }
                        ?: user?.optString("handle")?.ifBlank { null }
                        ?: "Audius Artist"
                    val genre = item.optString("genre").ifBlank { "Audius" }
                    val durationSec = item.optLong("duration", 0L).coerceAtLeast(0L)
                    val artworkObj = item.optJSONObject("artwork")
                    val artwork = artworkObj?.optString("480x480")?.ifBlank { null }
                        ?: artworkObj?.optString("150x150")?.ifBlank { null }
                    val permalink = item.optString("permalink").ifBlank { "" }
                    val external = if (permalink.startsWith("/")) "https://audius.co$permalink" else "https://audius.co"

                    add(
                        ParsedRemoteTrack(
                            id = "audius_$id",
                            title = title,
                            artist = artist,
                            album = "Audius · $genre",
                            durationMs = durationSec * 1000L,
                            playUrl = "$AUDIUS_BASE/v1/tracks/$id/stream?app_name=$APP_NAME",
                            sourceType = SourceType.AUDIUS,
                            artworkUrl = artwork,
                            embedUrl = null,
                            externalUrl = external
                        )
                    )
                }
            }
        }

        fun parseItunesResponse(json: String): List<ParsedRemoteTrack> {
            val root = JSONObject(json)
            val results = root.optJSONArray("results") ?: return emptyList()
            return buildList {
                for (i in 0 until results.length()) {
                    val item = results.optJSONObject(i) ?: continue
                    val previewUrl = item.optString("previewUrl").trim()
                    if (previewUrl.isEmpty()) continue
                    val trackId = item.optLong("trackId", i.toLong())
                    val title = item.optString("trackName").ifBlank { "Unknown Track" }
                    val artist = item.optString("artistName").ifBlank { "Unknown Artist" }
                    val album = item.optString("collectionName").ifBlank { "Catalog Preview" }
                    val artwork = item.optString("artworkUrl100")
                        .replace("100x100bb", "600x600bb")
                        .ifBlank { null }
                    val viewUrl = item.optString("trackViewUrl").ifBlank { previewUrl }

                    add(
                        ParsedRemoteTrack(
                            id = "itunes_$trackId",
                            title = title,
                            artist = artist,
                            album = "$album (30s Preview)",
                            durationMs = 30_000L,
                            playUrl = previewUrl,
                            sourceType = SourceType.CATALOG,
                            artworkUrl = artwork,
                            embedUrl = null,
                            externalUrl = viewUrl
                        )
                    )
                }
            }
        }

        fun parseRadioBrowserResponse(json: String): List<ParsedRemoteTrack> {
            val array = JSONArray(json)
            return buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val streamUrl = item.optString("url_resolved").ifBlank { item.optString("url") }.trim()
                    if (streamUrl.isEmpty()) continue
                    val uuid = item.optString("stationuuid").ifBlank { "radio_$i" }
                    val name = item.optString("name").trim().ifBlank { "Internet Radio" }
                    val country = item.optString("country").trim()
                    val codec = item.optString("codec").trim()
                    val bitrate = item.optInt("bitrate", 0)
                    val subtitle = buildList {
                        if (country.isNotEmpty()) add(country)
                        if (codec.isNotEmpty()) add(codec)
                        if (bitrate > 0) add("${bitrate}kbps")
                    }.joinToString(" · ").ifBlank { "Live Radio Stream" }
                    val favicon = item.optString("favicon").trim().takeIf { it.startsWith("http") }

                    add(
                        ParsedRemoteTrack(
                            id = "radio_$uuid",
                            title = name,
                            artist = subtitle,
                            album = "Live Global Radio",
                            durationMs = 0L,
                            playUrl = streamUrl,
                            sourceType = SourceType.RADIO,
                            artworkUrl = favicon,
                            embedUrl = null,
                            externalUrl = streamUrl,
                            isLiveStream = true
                        )
                    )
                }
            }
        }

        fun parseMixcloudResponse(json: String): List<ParsedRemoteTrack> {
            val root = JSONObject(json)
            val data = root.optJSONArray("data") ?: return emptyList()
            return buildList {
                for (i in 0 until data.length()) {
                    val item = data.optJSONObject(i) ?: continue
                    val key = item.optString("key").trim()
                    val pageUrl = item.optString("url").trim()
                    if (key.isEmpty() && pageUrl.isEmpty()) continue
                    val name = item.optString("name").ifBlank { "Mixcloud Set" }
                    val user = item.optJSONObject("user")
                    val creator = user?.optString("name")?.ifBlank { null }
                        ?: user?.optString("username")?.ifBlank { null }
                        ?: "Mixcloud DJ"
                    val durationSec = item.optLong("audio_length", 0L).coerceAtLeast(0L)
                    val pics = item.optJSONObject("pictures")
                    val artwork = pics?.optString("extra_large")?.ifBlank { null }
                        ?: pics?.optString("large")?.ifBlank { null }
                        ?: pics?.optString("medium")?.ifBlank { null }
                        ?: pics?.optString("thumbnail")?.ifBlank { null }
                    val feed = key.ifBlank { pageUrl }

                    add(
                        ParsedRemoteTrack(
                            id = "mixcloud_${abs(feed.hashCode())}",
                            title = name,
                            artist = creator,
                            album = "Mixcloud Embedded Mix",
                            durationMs = durationSec * 1000L,
                            playUrl = pageUrl.ifBlank { "https://www.mixcloud.com$key" },
                            sourceType = SourceType.MIXCLOUD,
                            artworkUrl = artwork,
                            embedUrl = MediaSourceResolver.buildMixcloudEmbedUrl(feed),
                            externalUrl = pageUrl.ifBlank { "https://www.mixcloud.com$key" }
                        )
                    )
                }
            }
        }

        fun parseSoundCloudOEmbed(json: String, fallback: ResolvedMediaSource): ResolvedMediaSource {
            val obj = JSONObject(json)
            val rawTitle = obj.optString("title").trim()
            val author = obj.optString("author_name").trim().ifBlank { fallback.artist }
            val cleanTitle = if (rawTitle.isNotEmpty()) {
                rawTitle.removeSuffix(" by $author").trim().ifBlank { rawTitle }
            } else {
                fallback.title
            }
            val thumb = obj.optString("thumbnail_url").trim().ifBlank { null }
            val iframeHtml = obj.optString("html")
            val embedFromOEmbed = MediaSourceResolver.extractIframeSrc(iframeHtml)?.let { src ->
                if (src.contains("auto_play=")) src else "$src&auto_play=true&color=%2338bdf8"
            } ?: fallback.embedUrl

            return fallback.copy(
                title = cleanTitle,
                artist = author,
                artworkUrl = thumb ?: fallback.artworkUrl,
                embedUrl = embedFromOEmbed
            )
        }
    }
}
