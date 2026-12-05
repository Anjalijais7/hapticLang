package com.anjali.hapticlang

import com.anjali.hapticlang.domain.encode.HapticTimings
import com.anjali.hapticlang.domain.model.UserProfile
import com.anjali.hapticlang.domain.profile.PersonalisationEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-Kotlin unit tests for PersonalisationEngine rules, clamping,
 * device amplitude preservation, and human-readable adaptation reasons.
 */
class PersonalisationEngineTest {

    @Test
    fun singleFieldBelow70_slowsDownAndWidensGapsWithClearReason() {
        val start = UserProfile(
            speedScale = 1.0f,
            fieldGapOffset = 0,
            tickDuration = 70,
            amplitudeScale = 1.35f,
            repeatMessage = false
        )

        val result = PersonalisationEngine.adapt(
            profile = start,
            urgencyAccuracy = 0.80,
            directionAccuracy = 0.40,
            distanceAccuracy = 0.80,
            confirmAccuracy = 0.90
        )

        assertEquals(1.1f, result.updatedProfile.speedScale, 0.0001f)
        assertEquals(50, result.updatedProfile.fieldGapOffset)
        assertEquals(70, result.updatedProfile.tickDuration)
        assertFalse(result.updatedProfile.repeatMessage)
        assertEquals(1.35f, result.updatedProfile.amplitudeScale, 0.0001f)
        assertEquals(
            listOf("Direction accuracy was 40%, so messages now play 10% slower with wider gaps."),
            result.reasons
        )
    }

    @Test
    fun distanceBelow70_alsoIncreasesTickDuration() {
        val start = UserProfile(speedScale = 1.0f, fieldGapOffset = 0, tickDuration = 70)

        val result = PersonalisationEngine.adapt(
            profile = start,
            urgencyAccuracy = 0.80,
            directionAccuracy = 0.80,
            distanceAccuracy = 0.60,
            confirmAccuracy = 0.80
        )

        assertEquals(1.1f, result.updatedProfile.speedScale, 0.0001f)
        assertEquals(50, result.updatedProfile.fieldGapOffset)
        assertEquals(80, result.updatedProfile.tickDuration)
        assertFalse(result.updatedProfile.repeatMessage)
        assertEquals(2, result.reasons.size)
        assertTrue(result.reasons[1].contains("80 ms"))
    }

    @Test
    fun overallBelow60_enablesRepeatMessage() {
        val start = UserProfile(speedScale = 1.0f, fieldGapOffset = 0, tickDuration = 70, repeatMessage = false)

        val result = PersonalisationEngine.adapt(
            profile = start,
            urgencyAccuracy = 0.50,
            directionAccuracy = 0.40,
            distanceAccuracy = 0.60,
            confirmAccuracy = 0.50
        )

        assertEquals(1.1f, result.updatedProfile.speedScale, 0.0001f)
        assertEquals(50, result.updatedProfile.fieldGapOffset)
        assertEquals(80, result.updatedProfile.tickDuration)
        assertTrue(result.updatedProfile.repeatMessage)
        assertEquals(3, result.reasons.size)
        assertTrue(result.reasons.last().contains("repeat"))
    }

    @Test
    fun allFieldsAtOrAbove90_speedsUpTightensGapsAndTurnsOffRepeat() {
        val start = UserProfile(
            speedScale = 1.1f,
            fieldGapOffset = 100,
            tickDuration = 90,
            amplitudeScale = 0.75f,
            repeatMessage = true
        )

        val result = PersonalisationEngine.adapt(
            profile = start,
            urgencyAccuracy = 0.90,
            directionAccuracy = 1.00,
            distanceAccuracy = 0.90,
            confirmAccuracy = 1.00
        )

        assertEquals(1.0f, result.updatedProfile.speedScale, 0.0001f)
        assertEquals(50, result.updatedProfile.fieldGapOffset)
        assertEquals(90, result.updatedProfile.tickDuration)
        assertFalse(result.updatedProfile.repeatMessage)
        assertEquals(0.75f, result.updatedProfile.amplitudeScale, 0.0001f)
        assertEquals(1, result.reasons.size)
        assertTrue(result.reasons.first().contains("90%"))
    }

    @Test
    fun intermediateAccuracies_produceNoChanges() {
        val start = UserProfile(speedScale = 1.0f, fieldGapOffset = 50, tickDuration = 80, repeatMessage = true)

        val result = PersonalisationEngine.adapt(
            profile = start,
            urgencyAccuracy = 0.70,
            directionAccuracy = 0.80,
            distanceAccuracy = 0.80,
            confirmAccuracy = 0.89
        )

        assertEquals(start, result.updatedProfile)
        assertTrue(result.reasons.isEmpty())
    }

    @Test
    fun boundsAreClampedAtUpperAndLowerLimits() {
        val atMax = UserProfile(
            speedScale = HapticTimings.MAX_SPEED_SCALE,
            fieldGapOffset = HapticTimings.MAX_FIELD_GAP_OFFSET,
            tickDuration = HapticTimings.MAX_TICK_DURATION,
            repeatMessage = true
        )
        val maxedResult = PersonalisationEngine.adapt(
            profile = atMax,
            urgencyAccuracy = 0.40,
            directionAccuracy = 0.40,
            distanceAccuracy = 0.40,
            confirmAccuracy = 0.40
        )
        assertEquals(atMax, maxedResult.updatedProfile)
        assertTrue(maxedResult.reasons.isEmpty())

        val atMin = UserProfile(
            speedScale = HapticTimings.MIN_SPEED_SCALE,
            fieldGapOffset = 0,
            tickDuration = 70,
            repeatMessage = false
        )
        val minResult = PersonalisationEngine.adapt(
            profile = atMin,
            urgencyAccuracy = 1.0,
            directionAccuracy = 1.0,
            distanceAccuracy = 1.0,
            confirmAccuracy = 1.0
        )
        assertEquals(atMin, minResult.updatedProfile)
        assertTrue(minResult.reasons.isEmpty())
    }
}
