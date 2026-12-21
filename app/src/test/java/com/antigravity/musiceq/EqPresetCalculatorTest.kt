package com.antigravity.musiceq

import com.antigravity.musiceq.audio.EqPresetCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EqPresetCalculatorTest {

    @Test
    fun mapGainsToBands_exactFiveBandMatch() {
        val gains = listOf(6.0f, 3.0f, 0.0f, -2.5f, 4.5f)
        val mapped = EqPresetCalculator.mapGainsToBands(
            presetGainsDb = gains,
            bandCount = 5,
            minLevelMb = -1500,
            maxLevelMb = 1500
        )
        assertEquals(listOf(600, 300, 0, -250, 450), mapped)
    }

    @Test
    fun mapGainsToBands_clampsOutOfRangeValues() {
        val gains = listOf(20.0f, -25.0f, 5.0f)
        val mapped = EqPresetCalculator.mapGainsToBands(
            presetGainsDb = gains,
            bandCount = 3,
            minLevelMb = -1200,
            maxLevelMb = 1200
        )
        assertEquals(listOf(1200, -1200, 500), mapped)
    }

    @Test
    fun mapGainsToBands_interpolatesToHigherBandCount() {
        val gains = listOf(0.0f, 10.0f)
        val mapped = EqPresetCalculator.mapGainsToBands(
            presetGainsDb = gains,
            bandCount = 5,
            minLevelMb = -1500,
            maxLevelMb = 1500
        )
        assertEquals(listOf(0, 250, 500, 750, 1000), mapped)
    }

    @Test
    fun formatFrequency_handlesHzAndKHz() {
        assertEquals("60Hz", EqPresetCalculator.formatFrequency(60))
        assertEquals("910Hz", EqPresetCalculator.formatFrequency(910))
        assertEquals("1kHz", EqPresetCalculator.formatFrequency(1000))
        assertEquals("3.6kHz", EqPresetCalculator.formatFrequency(3600))
        assertEquals("14kHz", EqPresetCalculator.formatFrequency(14000))
    }

    @Test
    fun formatDecibels_includesSignForPositiveValues() {
        assertEquals("+4.5 dB", EqPresetCalculator.formatDecibels(450))
        assertEquals("0.0 dB", EqPresetCalculator.formatDecibels(0))
        assertEquals("-3.0 dB", EqPresetCalculator.formatDecibels(-300))
    }

    @Test
    fun formatDuration_formatsMinutesAndSeconds() {
        assertEquals("0:00", EqPresetCalculator.formatDuration(0L))
        assertEquals("0:12", EqPresetCalculator.formatDuration(12_000L))
        assertEquals("3:05", EqPresetCalculator.formatDuration(185_000L))
        assertEquals("0:00", EqPresetCalculator.formatDuration(-500L))
    }

    @Test
    fun builtInPresets_areAllValid() {
        assertTrue(EqPresetCalculator.BUILT_IN_PRESETS.size >= 7)
        assertEquals("flat", EqPresetCalculator.BUILT_IN_PRESETS.first().id)
        EqPresetCalculator.BUILT_IN_PRESETS.forEach { preset ->
            assertEquals(5, preset.gainsDb.size)
            assertTrue(preset.bassBoost in 0..1000)
            assertTrue(preset.virtualizer in 0..1000)
        }
    }
}
