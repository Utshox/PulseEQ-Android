package com.antigravity.musiceq.data

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.antigravity.musiceq.R
import com.antigravity.musiceq.model.Track
import kotlin.math.abs

class TrackRepository(private val context: Context) {

    private val accentPalette = listOf(
        0xFF38BDF8L, // Electric Cyan
        0xFF818CF8L, // Indigo
        0xFFA855F7L, // Violet
        0xFFF472B6L, // Rose
        0xFF34D399L, // Emerald
        0xFFFBBF24L  // Amber
    )

    fun getBuiltInDemoTracks(): List<Track> {
        val pkg = context.packageName
        return listOf(
            Track(
                id = "demo_1",
                title = "Midnight Synthwave",
                artist = "PulseEQ Studio",
                album = "Built-in Demo",
                durationMs = 12_000L,
                uri = Uri.parse("android.resource://$pkg/${R.raw.demo_midnight_synth}"),
                isBuiltIn = true,
                accentColorHex = 0xFF38BDF8L
            ),
            Track(
                id = "demo_2",
                title = "Lo-Fi Horizon",
                artist = "PulseEQ Studio",
                album = "Built-in Demo",
                durationMs = 12_000L,
                uri = Uri.parse("android.resource://$pkg/${R.raw.demo_lofi_horizon}"),
                isBuiltIn = true,
                accentColorHex = 0xFFA855F7L
            ),
            Track(
                id = "demo_3",
                title = "Deep Bass Groove",
                artist = "PulseEQ Studio",
                album = "Built-in Demo",
                durationMs = 10_000L,
                uri = Uri.parse("android.resource://$pkg/${R.raw.demo_bass_groove}"),
                isBuiltIn = true,
                accentColorHex = 0xFF34D399L
            )
        )
    }

    fun loadDeviceTracks(): List<Track> {
        val tracks = mutableListOf<Track>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 3000"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        try {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol).orEmpty().ifBlank { "Unknown Track" }
                    val artist = cursor.getString(artistCol).orEmpty()
                        .takeUnless { it == "<unknown>" || it.isBlank() } ?: "Unknown Artist"
                    val album = cursor.getString(albumCol).orEmpty().ifBlank { "Device Library" }
                    val duration = cursor.getLong(durationCol).coerceAtLeast(0L)
                    val contentUri = ContentUris.withAppendedId(collection, id)
                    val accent = accentPalette[abs(title.hashCode()) % accentPalette.size]

                    tracks.add(
                        Track(
                            id = "media_$id",
                            title = title,
                            artist = artist,
                            album = album,
                            durationMs = duration,
                            uri = contentUri,
                            isBuiltIn = false,
                            accentColorHex = accent
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            // Permission not granted yet; caller can still use demo tracks or SAF picker.
        }
        return tracks
    }

    fun resolveImportedTrack(uri: Uri): Track {
        var displayName = "Imported Audio"
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            displayName = cursor.getString(idx)
                                ?.substringBeforeLast('.')
                                ?.ifBlank { displayName }
                                ?: displayName
                        }
                    }
                }
        } catch (_: Exception) {
            // Keep default display name
        }

        var title = displayName
        var artist = "Local File"
        var album = "Imported"
        var durationMs = 0L

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }?.let { title = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() }?.let { artist = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.takeIf { it.isNotBlank() }?.let { album = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.let { durationMs = it }
        } catch (_: Exception) {
            // Fallback to display name metadata
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }

        val accent = accentPalette[abs(uri.toString().hashCode()) % accentPalette.size]
        return Track(
            id = "saf_${uri.toString().hashCode()}",
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            uri = uri,
            isBuiltIn = false,
            accentColorHex = accent
        )
    }
}
