package com.antigravity.musiceq

import com.antigravity.musiceq.data.GlobalSearchService
import com.antigravity.musiceq.data.MediaSourceResolver
import com.antigravity.musiceq.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaSourceAndSearchTest {

    @Test
    fun resolveSoundCloudUrl_buildsOfficialWidgetEmbed() {
        val resolved = MediaSourceResolver.resolveSync("https://soundcloud.com/monstercat/tristam-braken-flight")
        assertEquals(SourceType.SOUNDCLOUD, resolved.sourceType)
        assertNotNull(resolved.embedUrl)
        assertTrue(resolved.embedUrl!!.startsWith("https://w.soundcloud.com/player/?url="))
        assertTrue(resolved.embedUrl!!.contains("auto_play=true"))
    }

    @Test
    fun resolveYouTubeUrl_supportsWatchAndShortLinks() {
        val watch = MediaSourceResolver.resolveSync("https://www.youtube.com/watch?v=jfKfPfyJRdk")
        assertEquals(SourceType.YOUTUBE, watch.sourceType)
        assertEquals("https://www.youtube.com/embed/jfKfPfyJRdk?autoplay=1&playsinline=1&rel=0", watch.embedUrl)

        val short = MediaSourceResolver.resolveSync("https://youtu.be/jfKfPfyJRdk?t=42")
        assertEquals(SourceType.YOUTUBE, short.sourceType)
        assertEquals("https://www.youtube.com/embed/jfKfPfyJRdk?autoplay=1&playsinline=1&rel=0", short.embedUrl)
    }

    @Test
    fun resolveSpotifyUrl_buildsDarkEmbed() {
        val spotify = MediaSourceResolver.resolveSync("https://open.spotify.com/track/4cOdK2wGLETKBW3PvgPWqT?si=1234")
        assertEquals(SourceType.SPOTIFY, spotify.sourceType)
        assertEquals("https://open.spotify.com/embed/track/4cOdK2wGLETKBW3PvgPWqT?utm_source=generator&theme=0", spotify.embedUrl)
    }

    @Test
    fun resolveMixcloudUrl_buildsWidgetIframe() {
        val mix = MediaSourceResolver.resolveSync("https://www.mixcloud.com/thefaceradiobk/synth-waves/")
        assertEquals(SourceType.MIXCLOUD, mix.sourceType)
        assertTrue(mix.embedUrl!!.startsWith("https://player-widget.mixcloud.com/widget/iframe/"))
    }

    @Test
    fun resolveDirectAudioAndHls_routesToDirectExoPlayer() {
        val mp3 = MediaSourceResolver.resolveSync("https://example.com/music/night-drive.mp3")
        assertEquals(SourceType.DIRECT_URL, mp3.sourceType)
        assertNull(mp3.embedUrl)
        assertFalse(mp3.isLiveStream)

        val hls = MediaSourceResolver.resolveSync("https://stream.example.com/live/radio.m3u8")
        assertEquals(SourceType.DIRECT_URL, hls.sourceType)
        assertNull(hls.embedUrl)
        assertTrue(hls.isLiveStream)
    }

    @Test
    fun resolveIframeHtml_extractsEmbeddedSrc() {
        val iframe = """<iframe width="100%" height="300" src="https://w.soundcloud.com/player/?url=https%3A//api.soundcloud.com/tracks/293"></iframe>"""
        assertTrue(MediaSourceResolver.isProbableUrlOrEmbed(iframe))
        val resolved = MediaSourceResolver.resolveSync(iframe)
        assertEquals(SourceType.SOUNDCLOUD, resolved.sourceType)
        assertEquals("https://w.soundcloud.com/player/?url=https%3A//api.soundcloud.com/tracks/293", resolved.embedUrl)
    }

    @Test
    fun parseAudiusResponse_filtersUnstreamableAndMapsStreamUrl() {
        val sampleJson = """
            {
              "data": [
                {
                  "id": "93v00",
                  "title": "Star Hunter",
                  "duration": 292,
                  "genre": "Synthwave",
                  "is_streamable": true,
                  "permalink": "/artist/star-hunter",
                  "user": { "name": "Cyber Artist", "handle": "cyber" },
                  "artwork": { "480x480": "https://img.example/480.jpg" }
                },
                {
                  "id": "blocked1",
                  "title": "Gated Track",
                  "duration": 100,
                  "is_streamable": false
                }
              ]
            }
        """.trimIndent()

        val parsed = GlobalSearchService.parseAudiusResponse(sampleJson)
        assertEquals(1, parsed.size)
        assertEquals("audius_93v00", parsed[0].id)
        assertEquals("Star Hunter", parsed[0].title)
        assertEquals("Cyber Artist", parsed[0].artist)
        assertEquals(292_000L, parsed[0].durationMs)
        assertEquals("https://api.audius.co/v1/tracks/93v00/stream?app_name=PulseEQ", parsed[0].playUrl)
        assertEquals("https://img.example/480.jpg", parsed[0].artworkUrl)
    }

    @Test
    fun parseItunesResponse_upgradesArtworkResolution() {
        val sampleJson = """
            {
              "results": [
                {
                  "trackId": 12345,
                  "trackName": "Instant Crush",
                  "artistName": "Daft Punk",
                  "collectionName": "Random Access Memories",
                  "previewUrl": "https://audio.example/preview.m4a",
                  "artworkUrl100": "https://img.example/100x100bb.jpg"
                }
              ]
            }
        """.trimIndent()

        val parsed = GlobalSearchService.parseItunesResponse(sampleJson)
        assertEquals(1, parsed.size)
        assertEquals(SourceType.CATALOG, parsed[0].sourceType)
        assertEquals("https://img.example/600x600bb.jpg", parsed[0].artworkUrl)
    }

    @Test
    fun parseRadioBrowserAndMixcloudAndSoundCloudOEmbed() {
        val radioJson = """
            [
              {
                "stationuuid": "abc-1",
                "name": "Nightwave Plaza",
                "url_resolved": "https://radio.plaza.one/mp3",
                "country": "Japan",
                "codec": "MP3",
                "bitrate": 128,
                "favicon": "https://plaza.one/icon.png"
              }
            ]
        """.trimIndent()
        val stations = GlobalSearchService.parseRadioBrowserResponse(radioJson)
        assertEquals(1, stations.size)
        assertTrue(stations[0].isLiveStream)
        assertEquals("Japan · MP3 · 128kbps", stations[0].artist)

        val mixJson = """
            {
              "data": [
                {
                  "key": "/dj/set-1/",
                  "url": "https://www.mixcloud.com/dj/set-1/",
                  "name": "Deep House Session",
                  "audio_length": 3600,
                  "user": { "name": "DJ Nova" },
                  "pictures": { "large": "https://img.mix/large.jpg" }
                }
              ]
            }
        """.trimIndent()
        val mixes = GlobalSearchService.parseMixcloudResponse(mixJson)
        assertEquals(1, mixes.size)
        assertEquals(SourceType.MIXCLOUD, mixes[0].sourceType)
        assertEquals(3_600_000L, mixes[0].durationMs)

        val baseSc = MediaSourceResolver.resolveSync("https://soundcloud.com/forss/flickermood")
        val oembedJson = """
            {
              "title": "Flickermood by Forss",
              "author_name": "Forss",
              "thumbnail_url": "https://i1.sndcdn.com/artworks-test.jpg",
              "html": "<iframe src=\"https://w.soundcloud.com/player/?visual=true&url=https%3A%2F%2Fapi.soundcloud.com%2Ftracks%2F293\"></iframe>"
            }
        """.trimIndent()
        val enriched = GlobalSearchService.parseSoundCloudOEmbed(oembedJson, baseSc)
        assertEquals("Flickermood", enriched.title)
        assertEquals("Forss", enriched.artist)
        assertEquals("https://i1.sndcdn.com/artworks-test.jpg", enriched.artworkUrl)
        assertTrue(enriched.embedUrl!!.contains("auto_play=true"))
    }
}
