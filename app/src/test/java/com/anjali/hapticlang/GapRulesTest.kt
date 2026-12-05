package com.anjali.hapticlang

import com.anjali.hapticlang.domain.encode.HapticTimings
import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.model.RenderContext
import com.anjali.hapticlang.domain.model.UserProfile
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Spec Section 2, 8 & 11.5 (v0.3): FIELD_GAP >= 2.5x DIR_GAP and >= 3.5x TICK_GAP,
 * FIELD_GAP <= 600, and REPEAT_GAP >= max(1000, 3x FIELD_GAP).
 */
class GapRulesTest {

    @Test
    fun gapRatiosAndCaps_holdAcrossAllContexts() {
        val speedScales = listOf(0.8f, 1.0f, 1.2f)
        val fieldGapOffsets = listOf(0, 50, 100)

        for (env in Environment.entries) {
            for (speed in speedScales) {
                for (offset in fieldGapOffsets) {
                    val ctx = RenderContext(
                        profile = UserProfile(speedScale = speed, fieldGapOffset = offset),
                        environment = env
                    )
                    val dirGap = HapticTimings.effectiveDirGapMs(ctx)
                    val tickGap = HapticTimings.effectiveTickGapMs(ctx)
                    val fieldGap = HapticTimings.effectiveFieldGapMs(ctx)
                    val repeatGap = HapticTimings.repeatGapMs(fieldGap)

                    assertTrue(
                        "FIELD_GAP ($fieldGap) must be >= 2.5x DIR_GAP ($dirGap) for env=$env speed=$speed offset=$offset",
                        fieldGap >= 2.5 * dirGap
                    )
                    assertTrue(
                        "FIELD_GAP ($fieldGap) must be >= 3.5x TICK_GAP ($tickGap) for env=$env speed=$speed offset=$offset",
                        fieldGap >= 3.5 * tickGap
                    )
                    assertTrue(
                        "FIELD_GAP ($fieldGap) must be <= 600 for env=$env speed=$speed offset=$offset",
                        fieldGap <= 600L
                    )
                    assertTrue(
                        "REPEAT_GAP ($repeatGap) must be >= 3x FIELD_GAP ($fieldGap)",
                        repeatGap >= 3L * fieldGap
                    )
                    assertTrue(
                        "REPEAT_GAP ($repeatGap) must be >= 1000",
                        repeatGap >= 1000L
                    )
                }
            }
        }
    }
}
