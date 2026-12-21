package com.antigravity.musiceq.model

data class EqBand(
    val index: Int,
    val centerFreqHz: Int,
    val levelMb: Int,
    val minLevelMb: Int,
    val maxLevelMb: Int
)

data class EqPreset(
    val id: String,
    val name: String,
    val gainsDb: List<Float>,
    val bassBoost: Int = 0,
    val virtualizer: Int = 0,
    val preampMb: Int = 0,
    val isUserCustom: Boolean = false
)

data class EqState(
    val enabled: Boolean = true,
    val bands: List<EqBand> = defaultBands(),
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val selectedPresetId: String = "flat",
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    val preampGainMb: Int = 0,
    val globalOutputMixEnabled: Boolean = false,
    val isHardwareAttached: Boolean = false,
    val dspModeLabel: String = "ExoPlayer Audio Session",
    val customPresets: List<EqPreset> = emptyList()
) {
    companion object {
        val DEFAULT_FREQUENCIES_HZ = listOf(60, 230, 910, 3600, 14000)

        fun defaultBands(minMb: Int = -1500, maxMb: Int = 1500): List<EqBand> =
            DEFAULT_FREQUENCIES_HZ.mapIndexed { idx, freq ->
                EqBand(
                    index = idx,
                    centerFreqHz = freq,
                    levelMb = 0,
                    minLevelMb = minMb,
                    maxLevelMb = maxMb
                )
            }
    }
}
