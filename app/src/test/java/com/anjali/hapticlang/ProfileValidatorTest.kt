package com.anjali.hapticlang

import com.anjali.hapticlang.domain.encode.HapticEncoder
import com.anjali.hapticlang.domain.encode.HapticTimings
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.model.UserProfile
import com.anjali.hapticlang.domain.profile.ProfileValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-Kotlin tests for ProfileValidator clamping, defaults, calibration context,
 * and forceFullStrength amplitude behaviour.
 */
class ProfileValidatorTest {

    @Test
    fun clamp_enforcesAllSpecBounds() {
        val tooLow = UserProfile(
            speedScale = 0.2f,
            fieldGapOffset = -20,
            tickDuration = 20,
            amplitudeScale = 0.1f,
            repeatMessage = true
        )
        val clampedLow = ProfileValidator.clamp(tooLow)
        assertEquals(HapticTimings.MIN_SPEED_SCALE, clampedLow.speedScale, 0.0001f)
        assertEquals(0, clampedLow.fieldGapOffset)
        assertEquals(HapticTimings.MIN_PULSE.toInt(), clampedLow.tickDuration)
        assertEquals(HapticTimings.MIN_AMPLITUDE_SCALE, clampedLow.amplitudeScale, 0.0001f)
        assertTrue(clampedLow.repeatMessage)

        val tooHigh = UserProfile(
            speedScale = 2.5f,
            fieldGapOffset = 500,
            tickDuration = 200,
            amplitudeScale = 3.0f,
            repeatMessage = false
        )
        val clampedHigh = ProfileValidator.clamp(tooHigh)
        assertEquals(HapticTimings.MAX_SPEED_SCALE, clampedHigh.speedScale, 0.0001f)
        assertEquals(HapticTimings.MAX_FIELD_GAP_OFFSET, clampedHigh.fieldGapOffset)
        assertEquals(HapticTimings.MAX_TICK_DURATION, clampedHigh.tickDuration)
        assertEquals(HapticTimings.MAX_AMPLITUDE_SCALE, clampedHigh.amplitudeScale, 0.0001f)
        assertFalse(clampedHigh.repeatMessage)
    }

    @Test
    fun defaultProfile_matchesSpecBaseline() {
        val defaults = ProfileValidator.defaultProfile()
        assertEquals(1.0f, defaults.speedScale, 0.0001f)
        assertEquals(0, defaults.fieldGapOffset)
        assertEquals(HapticTimings.TICK, defaults.tickDuration)
        assertEquals(1.0f, defaults.amplitudeScale, 0.0001f)
        assertFalse(defaults.repeatMessage)
    }

    @Test
    fun parseEnvironment_fallsBackToQuietOnInvalidValue() {
        assertEquals(Environment.WALKING, ProfileValidator.parseEnvironment("WALKING"))
        assertEquals(Environment.POCKET, ProfileValidator.parseEnvironment("POCKET"))
        assertEquals(Environment.QUIET, ProfileValidator.parseEnvironment("UNKNOWN_MODE"))
        assertEquals(Environment.QUIET, ProfileValidator.parseEnvironment(null))
    }

    @Test
    fun effectiveAmplitude_andCalibrationContext_respectForceFullStrengthAndTier() {
        assertEquals(
            0,
            ProfileValidator.effectiveAmplitude(1.2f, Environment.POCKET, CapabilityTier.NONE, true)
        )
        assertEquals(
            255,
            ProfileValidator.effectiveAmplitude(0.6f, Environment.QUIET, CapabilityTier.ON_OFF, false)
        )
        assertEquals(
            255,
            ProfileValidator.effectiveAmplitude(0.6f, Environment.QUIET, CapabilityTier.AMPLITUDE, true)
        )
        // 170 * 1.0 * 1.0 = 170
        assertEquals(
            170,
            ProfileValidator.effectiveAmplitude(1.0f, Environment.QUIET, CapabilityTier.AMPLITUDE, false)
        )
        // 170 * 1.5 * 1.5 = 382.5 -> clamped to 255
        assertEquals(
            255,
            ProfileValidator.effectiveAmplitude(1.5f, Environment.POCKET, CapabilityTier.AMPLITUDE, false)
        )

        val ctx = ProfileValidator.calibrationContext(
            baseProfile = UserProfile(speedScale = 1.1f),
            draftAmplitudeScale = 1.25f,
            tier = CapabilityTier.AMPLITUDE,
            environment = Environment.WALKING,
            forceFullStrength = true
        )
        val rendered = HapticEncoder.render(ProfileValidator.calibrationSampleMessage, ctx)
        val pulseAmps = rendered.amplitudes.filter { it > 0 }
        assertTrue(pulseAmps.isNotEmpty())
        assertTrue(pulseAmps.all { it == 255 })
    }
}
