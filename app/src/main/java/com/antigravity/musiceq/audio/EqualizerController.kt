package com.antigravity.musiceq.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import com.antigravity.musiceq.data.EqPreferences
import com.antigravity.musiceq.model.EqBand
import com.antigravity.musiceq.model.EqPreset
import com.antigravity.musiceq.model.EqState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Suppress("DEPRECATION")
class EqualizerController(
    private val preferences: EqPreferences
) {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var attachedSessionId: Int = -1
    private var lastPlayerSessionId: Int = 0

    private val _state = MutableStateFlow(loadInitialState())
    val state: StateFlow<EqState> = _state.asStateFlow()

    val builtInPresets: List<EqPreset> = EqPresetCalculator.BUILT_IN_PRESETS

    fun allPresets(): List<EqPreset> = builtInPresets + _state.value.customPresets

    private fun loadInitialState(): EqState {
        val saved = preferences.load()
        val defaultBands = EqState.defaultBands()
        val restoredBands = defaultBands.mapIndexed { idx, band ->
            val savedLevel = saved.bandLevelsMb.getOrElse(idx) { 0 }
                .coerceIn(band.minLevelMb, band.maxLevelMb)
            band.copy(levelMb = savedLevel)
        }
        return EqState(
            enabled = saved.enabled,
            bands = restoredBands,
            minLevelMb = -1500,
            maxLevelMb = 1500,
            selectedPresetId = saved.selectedPresetId,
            bassBoostStrength = saved.bassBoostStrength,
            virtualizerStrength = saved.virtualizerStrength,
            preampGainMb = saved.preampGainMb,
            globalOutputMixEnabled = saved.globalOutputMixEnabled,
            isHardwareAttached = false,
            dspModeLabel = if (saved.globalOutputMixEnabled) "Global Output Mix" else "ExoPlayer Audio Session",
            customPresets = saved.customPresets
        )
    }

    fun attachToAudioSession(audioSessionId: Int) {
        if (audioSessionId > 0) {
            lastPlayerSessionId = audioSessionId
        }
        val desiredSession = if (_state.value.globalOutputMixEnabled) 0 else lastPlayerSessionId
        if (desiredSession < 0) return
        if (desiredSession == 0 && !_state.value.globalOutputMixEnabled) return
        if (desiredSession == attachedSessionId && equalizer != null) return

        attachInternal(desiredSession)
    }

    fun setGlobalOutputMixEnabled(enabled: Boolean) {
        val current = _state.value
        val updated = current.copy(globalOutputMixEnabled = enabled)
        _state.value = updated
        persist(updated)

        val targetSession = if (enabled) 0 else lastPlayerSessionId
        if (enabled) {
            val ok = attachInternal(0)
            if (!ok && lastPlayerSessionId > 0) {
                // Device blocked session 0; fall back safely to ExoPlayer session
                attachInternal(lastPlayerSessionId)
                val fallback = _state.value.copy(
                    globalOutputMixEnabled = false,
                    dspModeLabel = "Session-only (Global Mix blocked by OS)"
                )
                _state.value = fallback
                persist(fallback)
            }
        } else if (targetSession > 0) {
            attachInternal(targetSession)
        } else {
            releaseEffectsOnly()
            attachedSessionId = -1
            _state.value = _state.value.copy(
                isHardwareAttached = false,
                dspModeLabel = "Ready — Start playback to attach DSP"
            )
        }
    }

    private fun attachInternal(sessionId: Int): Boolean {
        releaseEffectsOnly()
        val current = _state.value

        return try {
            val eq = Equalizer(0, sessionId)
            val numBands = eq.numberOfBands.toInt().coerceAtLeast(1)
            val range = eq.bandLevelRange
            val minMb = range.getOrNull(0)?.toInt() ?: -1500
            val maxMb = range.getOrNull(1)?.toInt() ?: 1500

            val initialLevels = if (current.bands.size == numBands) {
                current.bands.map { it.levelMb.coerceIn(minMb, maxMb) }
            } else {
                val matchedPreset = allPresets().find { it.id == current.selectedPresetId }
                if (matchedPreset != null) {
                    EqPresetCalculator.mapGainsToBands(matchedPreset.gainsDb, numBands, minMb, maxMb)
                } else {
                    val currentDb = current.bands.map { it.levelMb / 100f }
                    EqPresetCalculator.mapGainsToBands(currentDb, numBands, minMb, maxMb)
                }
            }

            val hwBands = (0 until numBands).map { idx ->
                val centerHz = (eq.getCenterFreq(idx.toShort()) / 1000).coerceAtLeast(20)
                val targetMb = initialLevels.getOrElse(idx) { 0 }.coerceIn(minMb, maxMb)
                eq.setBandLevel(idx.toShort(), targetMb.toShort())
                EqBand(
                    index = idx,
                    centerFreqHz = centerHz,
                    levelMb = targetMb,
                    minLevelMb = minMb,
                    maxLevelMb = maxMb
                )
            }
            eq.enabled = current.enabled
            equalizer = eq

            bassBoost = runCatching {
                BassBoost(0, sessionId).apply {
                    if (strengthSupported) {
                        setStrength(current.bassBoostStrength.toShort())
                    }
                    enabled = current.enabled && current.bassBoostStrength > 0
                }
            }.getOrNull()

            virtualizer = runCatching {
                Virtualizer(0, sessionId).apply {
                    if (strengthSupported) {
                        setStrength(current.virtualizerStrength.toShort())
                    }
                    enabled = current.enabled && current.virtualizerStrength > 0
                }
            }.getOrNull()

            loudnessEnhancer = runCatching {
                LoudnessEnhancer(sessionId).apply {
                    setTargetGain(current.preampGainMb)
                    enabled = current.enabled && current.preampGainMb > 0
                }
            }.getOrNull()

            attachedSessionId = sessionId
            _state.value = current.copy(
                bands = hwBands,
                minLevelMb = minMb,
                maxLevelMb = maxMb,
                isHardwareAttached = true,
                dspModeLabel = if (sessionId == 0) {
                    "Global Output Mix Active (Covers Embeds)"
                } else {
                    "Hardware DSP Active (Session #$sessionId)"
                }
            )
            true
        } catch (_: Exception) {
            releaseEffectsOnly()
            attachedSessionId = -1
            _state.value = current.copy(
                isHardwareAttached = false,
                dspModeLabel = "DSP standby"
            )
            false
        }
    }

    fun setEnabled(enabled: Boolean) {
        val current = _state.value
        runCatching { equalizer?.enabled = enabled }
        runCatching { bassBoost?.enabled = enabled && current.bassBoostStrength > 0 }
        runCatching { virtualizer?.enabled = enabled && current.virtualizerStrength > 0 }
        runCatching { loudnessEnhancer?.enabled = enabled && current.preampGainMb > 0 }

        val updated = current.copy(enabled = enabled)
        _state.value = updated
        persist(updated)
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int) {
        val current = _state.value
        if (bandIndex !in current.bands.indices) return
        val clamped = levelMb.coerceIn(current.minLevelMb, current.maxLevelMb)

        runCatching {
            equalizer?.setBandLevel(bandIndex.toShort(), clamped.toShort())
        }

        val updatedBands = current.bands.mapIndexed { idx, band ->
            if (idx == bandIndex) band.copy(levelMb = clamped) else band
        }
        val updated = current.copy(
            bands = updatedBands,
            selectedPresetId = EqPresetCalculator.CUSTOM_PRESET_ID
        )
        _state.value = updated
        persist(updated)
    }

    fun applyPreset(preset: EqPreset) {
        val current = _state.value
        val mappedLevels = EqPresetCalculator.mapGainsToBands(
            presetGainsDb = preset.gainsDb,
            bandCount = current.bands.size,
            minLevelMb = current.minLevelMb,
            maxLevelMb = current.maxLevelMb
        )

        val updatedBands = current.bands.mapIndexed { idx, band ->
            val level = mappedLevels.getOrElse(idx) { 0 }
            runCatching {
                equalizer?.setBandLevel(idx.toShort(), level.toShort())
            }
            band.copy(levelMb = level)
        }

        val clampedBass = EqPresetCalculator.clampEffectStrength(preset.bassBoost)
        val clampedVirt = EqPresetCalculator.clampEffectStrength(preset.virtualizer)
        val clampedPreamp = EqPresetCalculator.clampPreampMb(preset.preampMb)
        applyBassBoostHardware(clampedBass, current.enabled)
        applyVirtualizerHardware(clampedVirt, current.enabled)
        applyPreampHardware(clampedPreamp, current.enabled)

        val updated = current.copy(
            bands = updatedBands,
            selectedPresetId = preset.id,
            bassBoostStrength = clampedBass,
            virtualizerStrength = clampedVirt,
            preampGainMb = clampedPreamp
        )
        _state.value = updated
        persist(updated)
    }

    fun saveCustomPreset(rawName: String) {
        val cleanName = rawName.trim().take(24)
        if (cleanName.isEmpty()) return
        val current = _state.value
        val id = "user_${System.currentTimeMillis()}"
        val newPreset = EqPreset(
            id = id,
            name = cleanName,
            gainsDb = current.bands.map { it.levelMb / 100f },
            bassBoost = current.bassBoostStrength,
            virtualizer = current.virtualizerStrength,
            preampMb = current.preampGainMb,
            isUserCustom = true
        )
        val updated = current.copy(
            selectedPresetId = id,
            customPresets = current.customPresets + newPreset
        )
        _state.value = updated
        persist(updated)
    }

    fun deleteCustomPreset(presetId: String) {
        val current = _state.value
        val remaining = current.customPresets.filterNot { it.id == presetId }
        val newSelected = if (current.selectedPresetId == presetId) {
            EqPresetCalculator.CUSTOM_PRESET_ID
        } else {
            current.selectedPresetId
        }
        val updated = current.copy(
            selectedPresetId = newSelected,
            customPresets = remaining
        )
        _state.value = updated
        persist(updated)
    }

    fun setBassBoost(strength: Int) {
        val clamped = EqPresetCalculator.clampEffectStrength(strength)
        val current = _state.value
        applyBassBoostHardware(clamped, current.enabled)
        val updated = current.copy(
            bassBoostStrength = clamped,
            selectedPresetId = EqPresetCalculator.CUSTOM_PRESET_ID
        )
        _state.value = updated
        persist(updated)
    }

    fun setVirtualizer(strength: Int) {
        val clamped = EqPresetCalculator.clampEffectStrength(strength)
        val current = _state.value
        applyVirtualizerHardware(clamped, current.enabled)
        val updated = current.copy(
            virtualizerStrength = clamped,
            selectedPresetId = EqPresetCalculator.CUSTOM_PRESET_ID
        )
        _state.value = updated
        persist(updated)
    }

    fun setPreampGain(gainMb: Int) {
        val clamped = EqPresetCalculator.clampPreampMb(gainMb)
        val current = _state.value
        applyPreampHardware(clamped, current.enabled)
        val updated = current.copy(
            preampGainMb = clamped,
            selectedPresetId = EqPresetCalculator.CUSTOM_PRESET_ID
        )
        _state.value = updated
        persist(updated)
    }

    fun resetToFlat() {
        applyPreset(builtInPresets.first())
    }

    fun release() {
        releaseEffectsOnly()
        attachedSessionId = -1
        _state.value = _state.value.copy(isHardwareAttached = false)
    }

    private fun applyBassBoostHardware(strength: Int, masterEnabled: Boolean) {
        runCatching {
            bassBoost?.let { bb ->
                if (bb.strengthSupported) {
                    bb.setStrength(strength.toShort())
                }
                bb.enabled = masterEnabled && strength > 0
            }
        }
    }

    private fun applyVirtualizerHardware(strength: Int, masterEnabled: Boolean) {
        runCatching {
            virtualizer?.let { virt ->
                if (virt.strengthSupported) {
                    virt.setStrength(strength.toShort())
                }
                virt.enabled = masterEnabled && strength > 0
            }
        }
    }

    private fun applyPreampHardware(gainMb: Int, masterEnabled: Boolean) {
        runCatching {
            loudnessEnhancer?.let { le ->
                le.setTargetGain(gainMb)
                le.enabled = masterEnabled && gainMb > 0
            }
        }
    }

    private fun persist(eqState: EqState) {
        preferences.save(
            enabled = eqState.enabled,
            selectedPresetId = eqState.selectedPresetId,
            bandLevelsMb = eqState.bands.map { it.levelMb },
            bassBoostStrength = eqState.bassBoostStrength,
            virtualizerStrength = eqState.virtualizerStrength,
            preampGainMb = eqState.preampGainMb,
            globalOutputMixEnabled = eqState.globalOutputMixEnabled,
            customPresets = eqState.customPresets
        )
    }

    private fun releaseEffectsOnly() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
    }
}
