package com.anjali.hapticlang

import com.anjali.hapticlang.domain.encode.HapticEncoder
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.model.HapticMessage
import com.anjali.hapticlang.domain.model.RenderContext
import com.anjali.hapticlang.domain.model.SegmentType
import com.anjali.hapticlang.domain.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Spec Section 9 & 11.7: equal array lengths, leading off period, no zero/negative
 * durations after index 0, valid amplitudes, and tier/forceFullStrength behaviour.
 */
class PatternValidityTest {

    @Test
    fun allPatterns_haveValidTimingsAmplitudesAndSegments() {
        val allMessages = HapticMessage.allMessages()
        val tiers = CapabilityTier.entries
        val environments = Environment.entries

        for (tier in tiers) {
            for (env in environments) {
                for (forceFull in listOf(false, true)) {
                    val ctx = RenderContext(
                        profile = UserProfile(amplitudeScale = 0.8f),
                        tier = tier,
                        environment = env,
                        forceFullStrength = forceFull
                    )
                    for (message in allMessages) {
                        val pattern = HapticEncoder.render(message, ctx)

                        assertEquals(pattern.timings.size, pattern.amplitudes.size)
                        assertTrue(pattern.timings.isNotEmpty())
                        assertEquals(0L, pattern.timings[0])
                        assertEquals(0, pattern.amplitudes[0])

                        for (i in 1 until pattern.timings.size) {
                            assertTrue(
                                "Non-positive timing at index $i: ${pattern.timings[i]}",
                                pattern.timings[i] > 0L
                            )
                            assertTrue(
                                "Amplitude out of bounds at index $i: ${pattern.amplitudes[i]}",
                                pattern.amplitudes[i] in 0..255
                            )
                        }

                        assertEquals(
                            pattern.totalDurationMs,
                            pattern.segments.sumOf { it.durationMs }
                        )

                        val pulseAmplitudes = pattern.amplitudes.filterIndexed { index, _ ->
                            index > 0 && pattern.amplitudes[index] > 0
                        }
                        when {
                            tier == CapabilityTier.NONE -> assertTrue(pulseAmplitudes.isEmpty())
                            tier == CapabilityTier.ON_OFF || forceFull -> {
                                assertTrue(pulseAmplitudes.isNotEmpty())
                                assertTrue(pulseAmplitudes.all { it == 255 })
                            }
                            else -> {
                                assertTrue(pulseAmplitudes.isNotEmpty())
                                assertTrue(pulseAmplitudes.all { it in 1..255 })
                            }
                        }

                        if (env != Environment.QUIET) {
                            assertTrue(
                                "Non-quiet environment should unroll a repeat gap",
                                pattern.segments.any { it.type == SegmentType.REPEAT_GAP }
                            )
                        }
                    }
                }
            }
        }
    }
}
