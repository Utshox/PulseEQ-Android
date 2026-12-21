package com.antigravity.musiceq.audio

import com.antigravity.musiceq.model.EqPreset
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

object EqPresetCalculator {

    const val CUSTOM_PRESET_ID = "custom"
    const val MAX_PREAMP_MB = 1200

    val BUILT_IN_PRESETS: List<EqPreset> = listOf(
        EqPreset(
            id = "flat",
            name = "Flat",
            gainsDb = listOf(0f, 0f, 0f, 0f, 0f),
            bassBoost = 0,
            virtualizer = 0,
            preampMb = 0
        ),
        EqPreset(
            id = "bass_boost",
            name = "Bass Boost",
            gainsDb = listOf(6.5f, 4.0f, 0.5f, -0.5f, 1.0f),
            bassBoost = 650,
            virtualizer = 150,
            preampMb = 200
        ),
        EqPreset(
            id = "club_sub",
            name = "Club Sub",
            gainsDb = listOf(8.0f, 5.0f, -1.0f, 2.0f, 4.5f),
            bassBoost = 800,
            virtualizer = 350,
            preampMb = 300
        ),
        EqPreset(
            id = "vocal",
            name = "Vocal",
            gainsDb = listOf(-2.0f, 0.5f, 4.5f, 3.5f, 1.0f),
            bassBoost = 0,
            virtualizer = 200,
            preampMb = 150
        ),
        EqPreset(
            id = "rock",
            name = "Rock",
            gainsDb = listOf(4.5f, 2.0f, -1.5f, 3.0f, 5.0f),
            bassBoost = 350,
            virtualizer = 250,
            preampMb = 150
        ),
        EqPreset(
            id = "electronic",
            name = "Electronic",
            gainsDb = listOf(5.5f, 2.5f, 0.0f, 2.5f, 5.5f),
            bassBoost = 550,
            virtualizer = 450,
            preampMb = 250
        ),
        EqPreset(
            id = "classical",
            name = "Classical",
            gainsDb = listOf(1.5f, 0.5f, -0.5f, 2.5f, 4.0f),
            bassBoost = 100,
            virtualizer = 400,
            preampMb = 100
        ),
        EqPreset(
            id = "late_night",
            name = "Late Night",
            gainsDb = listOf(3.0f, 2.0f, 1.0f, -1.5f, -2.5f),
            bassBoost = 250,
            virtualizer = 100,
            preampMb = 0
        )
    )

    /**
     * Resamples a preset's gain curve (in dB) to match the device's actual band count
     * and converts each value to clamped millibels.
     */
    fun mapGainsToBands(
        presetGainsDb: List<Float>,
        bandCount: Int,
        minLevelMb: Int,
        maxLevelMb: Int
    ): List<Int> {
        if (bandCount <= 0) return emptyList()
        if (presetGainsDb.isEmpty()) return List(bandCount) { 0.coerceIn(minLevelMb, maxLevelMb) }
        if (presetGainsDb.size == 1) {
            val mb = (presetGainsDb.first() * 100f).roundToInt().coerceIn(minLevelMb, maxLevelMb)
            return List(bandCount) { mb }
        }
        if (bandCount == 1) {
            val avg = presetGainsDb.average().toFloat()
            return listOf((avg * 100f).roundToInt().coerceIn(minLevelMb, maxLevelMb))
        }

        val lastSourceIdx = presetGainsDb.size - 1
        return List(bandCount) { targetIdx ->
            val ratio = targetIdx.toFloat() / (bandCount - 1).toFloat()
            val pos = ratio * lastSourceIdx
            val lowIdx = floor(pos).toInt().coerceIn(0, lastSourceIdx)
            val highIdx = (lowIdx + 1).coerceIn(0, lastSourceIdx)
            val frac = pos - lowIdx
            val interpolatedDb = presetGainsDb[lowIdx] + (presetGainsDb[highIdx] - presetGainsDb[lowIdx]) * frac
            (interpolatedDb * 100f).roundToInt().coerceIn(minLevelMb, maxLevelMb)
        }
    }

    fun formatFrequency(hz: Int): String {
        return when {
            hz >= 1000 -> {
                val khz = hz / 1000.0
                if (abs(khz - khz.roundToInt()) < 0.05) {
                    "${khz.roundToInt()}kHz"
                } else {
                    String.format(Locale.US, "%.1fkHz", khz)
                }
            }
            else -> "${hz}Hz"
        }
    }

    fun formatDecibels(millibels: Int): String {
        val db = millibels / 100.0
        val sign = if (db > 0.05) "+" else ""
        return String.format(Locale.US, "%s%.1f dB", sign, db)
    }

    fun formatDuration(durationMs: Long): String {
        val safeMs = durationMs.coerceAtLeast(0L)
        val totalSeconds = safeMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun clampEffectStrength(value: Int): Int = value.coerceIn(0, 1000)

    fun clampPreampMb(value: Int): Int = value.coerceIn(0, MAX_PREAMP_MB)
}
