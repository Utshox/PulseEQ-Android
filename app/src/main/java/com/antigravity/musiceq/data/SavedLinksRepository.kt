package com.antigravity.musiceq.data

import android.content.Context
import android.net.Uri
import com.antigravity.musiceq.model.SourceType
import com.antigravity.musiceq.model.Track
import org.json.JSONArray
import org.json.JSONObject

class SavedLinksRepository(context: Context) {
    private val prefs = context.getSharedPreferences("pulse_saved_sources", Context.MODE_PRIVATE)

    fun loadSavedTracks(): List<Track> {
        val raw = prefs.getString(KEY_SAVED_TRACKS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val sourceName = obj.optString("sourceType", SourceType.CUSTOM_EMBED.name)
                    val sourceType = runCatching { SourceType.valueOf(sourceName) }
                        .getOrDefault(SourceType.CUSTOM_EMBED)
                    val uriStr = obj.optString("uri").trim()
                    if (uriStr.isEmpty()) continue
                    add(
                        Track(
                            id = obj.optString("id", "saved_$i"),
                            title = obj.optString("title", "Saved Track"),
                            artist = obj.optString("artist", sourceType.displayName),
                            album = obj.optString("album", "Saved Stream"),
                            durationMs = obj.optLong("durationMs", 0L),
                            uri = Uri.parse(uriStr),
                            isBuiltIn = false,
                            accentColorHex = obj.optLong("accentColorHex", 0xFF38BDF8L),
                            sourceType = sourceType,
                            artworkUrl = obj.optString("artworkUrl").ifBlank { null },
                            embedUrl = obj.optString("embedUrl").ifBlank { null },
                            externalUrl = obj.optString("externalUrl").ifBlank { null },
                            isLiveStream = obj.optBoolean("isLiveStream", false)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveTrack(track: Track): List<Track> {
        val existing = loadSavedTracks().filterNot { it.id == track.id }
        val updated = listOf(track) + existing
        persist(updated)
        return updated
    }

    fun removeTrack(trackId: String): List<Track> {
        val updated = loadSavedTracks().filterNot { it.id == trackId }
        persist(updated)
        return updated
    }

    private fun persist(tracks: List<Track>) {
        val array = JSONArray()
        tracks.forEach { t ->
            array.put(
                JSONObject()
                    .put("id", t.id)
                    .put("title", t.title)
                    .put("artist", t.artist)
                    .put("album", t.album)
                    .put("durationMs", t.durationMs)
                    .put("uri", t.uri.toString())
                    .put("accentColorHex", t.accentColorHex)
                    .put("sourceType", t.sourceType.name)
                    .put("artworkUrl", t.artworkUrl ?: "")
                    .put("embedUrl", t.embedUrl ?: "")
                    .put("externalUrl", t.externalUrl ?: "")
                    .put("isLiveStream", t.isLiveStream)
            )
        }
        prefs.edit().putString(KEY_SAVED_TRACKS, array.toString()).apply()
    }

    private companion object {
        const val KEY_SAVED_TRACKS = "saved_online_tracks_json"
    }
}
