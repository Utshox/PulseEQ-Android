package com.antigravity.musiceq.data

import android.content.Context
import com.antigravity.musiceq.audio.EqPresetCalculator
import com.antigravity.musiceq.model.EqPreset
import org.json.JSONArray
import org.json.JSONObject

data class SavedEqConfig(
    val enabled: Boolean,
    val selectedPresetId: String,
    val bandLevelsMb: List<Int>,
    val bassBoostStrength: Int,
    val virtualizerStrength: Int,
    val preampGainMb: Int,
    val globalOutputMixEnabled: Boolean,
    val customPresets: List<EqPreset>
)

class EqPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("pulse_eq_prefs", Context.MODE_PRIVATE)

    fun load(): SavedEqConfig {
        val enabled = prefs.getBoolean(KEY_ENABLED, true)
        val presetId = prefs.getString(KEY_PRESET_ID, "flat") ?: "flat"
        val rawBands = prefs.getString(KEY_BAND_LEVELS, "") ?: ""
        val bandLevels = rawBands
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
        val bassBoost = EqPresetCalculator.clampEffectStrength(prefs.getInt(KEY_BASS_BOOST, 0))
        val virtualizer = EqPresetCalculator.clampEffectStrength(prefs.getInt(KEY_VIRTUALIZER, 0))
        val preampMb = EqPresetCalculator.clampPreampMb(prefs.getInt(KEY_PREAMP_MB, 0))
        val globalMix = prefs.getBoolean(KEY_GLOBAL_MIX, false)
        val customPresets = parseCustomPresets(prefs.getString(KEY_CUSTOM_PRESETS, null))
        return SavedEqConfig(
            enabled = enabled,
            selectedPresetId = presetId,
            bandLevelsMb = bandLevels,
            bassBoostStrength = bassBoost,
            virtualizerStrength = virtualizer,
            preampGainMb = preampMb,
            globalOutputMixEnabled = globalMix,
            customPresets = customPresets
        )
    }

    fun save(
        enabled: Boolean,
        selectedPresetId: String,
        bandLevelsMb: List<Int>,
        bassBoostStrength: Int,
        virtualizerStrength: Int,
        preampGainMb: Int,
        globalOutputMixEnabled: Boolean,
        customPresets: List<EqPreset>
    ) {
        prefs.edit()
            .putBoolean(KEY_ENABLED, enabled)
            .putString(KEY_PRESET_ID, selectedPresetId)
            .putString(KEY_BAND_LEVELS, bandLevelsMb.joinToString(","))
            .putInt(KEY_BASS_BOOST, EqPresetCalculator.clampEffectStrength(bassBoostStrength))
            .putInt(KEY_VIRTUALIZER, EqPresetCalculator.clampEffectStrength(virtualizerStrength))
            .putInt(KEY_PREAMP_MB, EqPresetCalculator.clampPreampMb(preampGainMb))
            .putBoolean(KEY_GLOBAL_MIX, globalOutputMixEnabled)
            .putString(KEY_CUSTOM_PRESETS, serializeCustomPresets(customPresets))
            .apply()
    }

    private fun serializeCustomPresets(presets: List<EqPreset>): String {
        val array = JSONArray()
        presets.forEach { preset ->
            val gains = JSONArray()
            preset.gainsDb.forEach { gains.put(it.toDouble()) }
            array.put(
                JSONObject()
                    .put("id", preset.id)
                    .put("name", preset.name)
                    .put("gainsDb", gains)
                    .put("bassBoost", preset.bassBoost)
                    .put("virtualizer", preset.virtualizer)
                    .put("preampMb", preset.preampMb)
            )
        }
        return array.toString()
    }

    private fun parseCustomPresets(raw: String?): List<EqPreset> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val gainsArr = obj.optJSONArray("gainsDb") ?: continue
                    val gains = (0 until gainsArr.length()).map { idx ->
                        gainsArr.optDouble(idx, 0.0).toFloat()
                    }
                    if (gains.isEmpty()) continue
                    add(
                        EqPreset(
                            id = obj.optString("id", "user_$i"),
                            name = obj.optString("name", "Custom ${i + 1}"),
                            gainsDb = gains,
                            bassBoost = EqPresetCalculator.clampEffectStrength(obj.optInt("bassBoost", 0)),
                            virtualizer = EqPresetCalculator.clampEffectStrength(obj.optInt("virtualizer", 0)),
                            preampMb = EqPresetCalculator.clampPreampMb(obj.optInt("preampMb", 0)),
                            isUserCustom = true
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private companion object {
        const val KEY_ENABLED = "eq_enabled"
        const val KEY_PRESET_ID = "eq_preset_id"
        const val KEY_BAND_LEVELS = "eq_band_levels_mb"
        const val KEY_BASS_BOOST = "eq_bass_boost"
        const val KEY_VIRTUALIZER = "eq_virtualizer"
        const val KEY_PREAMP_MB = "eq_preamp_mb"
        const val KEY_GLOBAL_MIX = "eq_global_mix"
        const val KEY_CUSTOM_PRESETS = "eq_custom_presets"
    }
}
