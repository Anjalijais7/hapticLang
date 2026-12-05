package com.anjali.hapticlang

import com.anjali.hapticlang.domain.encode.HapticDecoder
import com.anjali.hapticlang.domain.encode.HapticEncoder
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.model.HapticMessage
import com.anjali.hapticlang.domain.model.RenderContext
import com.anjali.hapticlang.domain.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Spec Section 11.1 (v0.3): decode(render(m, ctx), ctx) == m across all 72 messages,
 * all 3 environments, speedScale 0.8/1.0/1.2, and tiers ON_OFF, AMPLITUDE, and PRIMITIVES.
 */
class ConformanceTest {

    @Test
    fun all72Messages_roundTripAcrossEnvironmentsSpeedsAndTiers() {
        val allMessages = HapticMessage.allMessages()
        assertEquals(72, allMessages.size)

        val environments = Environment.entries
        val speedScales = listOf(0.8f, 1.0f, 1.2f)
        val tiers = listOf(
            CapabilityTier.ON_OFF,
            CapabilityTier.AMPLITUDE,
            CapabilityTier.PRIMITIVES
        )

        for (env in environments) {
            for (speed in speedScales) {
                for (tier in tiers) {
                    val ctx = RenderContext(
                        profile = UserProfile(speedScale = speed),
                        tier = tier,
                        environment = env
                    )
                    for (message in allMessages) {
                        val pattern = HapticEncoder.render(message, ctx)
                        // Strip segments to verify decoder uses only timings and amplitudes
                        val decoded = HapticDecoder.decode(pattern.copy(segments = emptyList()), ctx)
                        assertEquals(
                            "Mismatch for $message in env=$env, speed=$speed, tier=$tier",
                            message,
                            decoded
                        )
                    }
                }
            }
        }
    }

    @Test
    fun all72Messages_roundTripWithAdaptiveOffsetsAndTickDuration() {
        val allMessages = HapticMessage.allMessages()
        val ctx = RenderContext(
            profile = UserProfile(
                speedScale = 1.2f,
                fieldGapOffset = 100,
                tickDuration = 100,
                amplitudeScale = 1.4f,
                repeatMessage = true
            ),
            tier = CapabilityTier.AMPLITUDE,
            environment = Environment.QUIET
        )

        for (message in allMessages) {
            val pattern = HapticEncoder.render(message, ctx)
            val decoded = HapticDecoder.decode(pattern.copy(segments = emptyList()), ctx)
            assertEquals("Adaptive mismatch for $message", message, decoded)
        }
    }
}
