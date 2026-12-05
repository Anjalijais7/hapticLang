package com.anjali.hapticlang

import com.anjali.hapticlang.domain.encode.HapticDecoder
import com.anjali.hapticlang.domain.encode.HapticEncoder
import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.model.HapticMessage
import com.anjali.hapticlang.domain.model.HapticPattern
import com.anjali.hapticlang.domain.model.RenderContext
import com.anjali.hapticlang.domain.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.roundToLong
import kotlin.random.Random

/**
 * Spec Section 11.3: jitter robustness with up to +/-15% random noise
 * on every pulse duration and gap (fixed seed for reproducibility).
 */
class JitterTest {

    private fun applyJitter(pattern: HapticPattern, random: Random): HapticPattern {
        val noisyTimings = pattern.timings.mapIndexed { index, duration ->
            if (index == 0 || duration <= 0L) {
                duration
            } else {
                val factor = 1.0 + random.nextDouble(-0.15, 0.15)
                (duration * factor).roundToLong().coerceAtLeast(1L)
            }
        }.toLongArray()
        return pattern.copy(timings = noisyTimings, segments = emptyList())
    }

    @Test
    fun all72Messages_survivePlusMinus15PercentJitter() {
        val random = Random(seed = 20261204L)
        val allMessages = HapticMessage.allMessages()
        val contexts = listOf(
            RenderContext(UserProfile(speedScale = 1.0f), environment = Environment.QUIET),
            RenderContext(UserProfile(speedScale = 0.8f), environment = Environment.WALKING),
            RenderContext(UserProfile(speedScale = 1.2f), environment = Environment.POCKET)
        )

        var total = 0
        var passed = 0
        val failures = mutableListOf<String>()

        for (ctx in contexts) {
            for (message in allMessages) {
                repeat(5) { trial ->
                    total++
                    val pattern = HapticEncoder.render(message, ctx)
                    val noisy = applyJitter(pattern, random)
                    val decoded = runCatching { HapticDecoder.decode(noisy, ctx) }.getOrNull()
                    if (decoded == message) {
                        passed++
                    } else {
                        failures.add("env=${ctx.environment} speed=${ctx.profile.speedScale} trial=$trial expected=$message got=$decoded")
                    }
                }
            }
        }

        val passRate = (passed * 100.0) / total
        println("JitterTest (+/-15%): $passed/$total passed (${"%.2f".format(passRate)}%)")
        assertEquals("Failures: ${failures.take(5)}", total, passed)
    }
}
