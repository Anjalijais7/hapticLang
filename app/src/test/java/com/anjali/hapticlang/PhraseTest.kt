package com.anjali.hapticlang

import com.anjali.hapticlang.domain.codec.HapticCodec
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.model.RenderContext
import com.anjali.hapticlang.domain.model.SegmentType
import com.anjali.hapticlang.domain.model.UserProfile
import com.anjali.hapticlang.domain.phrase.PhraseCatalog
import com.anjali.hapticlang.domain.phrase.PhraseEncoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-Kotlin tests for PhraseCatalog, PhraseEncoder, and HapticCodec domain 1 (phrases).
 */
class PhraseTest {

    @Test
    fun catalog_has8PhrasesWithIds0To7() {
        val phrases = PhraseCatalog.phrases
        assertEquals(8, phrases.size)
        assertEquals((0..7).toList(), phrases.map { it.id })
        assertEquals(
            listOf(
                "Yes",
                "No",
                "Thank you",
                "Slow down",
                "Need water",
                "Come here",
                "Stop",
                "I need help"
            ),
            phrases.map { it.label }
        )
        for (id in 0..7) {
            assertEquals(phrases[id], PhraseCatalog.byId(id))
        }
        assertNull(PhraseCatalog.byId(-1))
        assertNull(PhraseCatalog.byId(8))
    }

    @Test
    fun all8Patterns_arePairwiseDifferent() {
        val ctx = RenderContext()
        val rendered = PhraseCatalog.phrases.map { it to PhraseEncoder.render(it, ctx) }

        for (i in rendered.indices) {
            for (j in i + 1 until rendered.size) {
                val (phraseA, patternA) = rendered[i]
                val (phraseB, patternB) = rendered[j]
                assertNotEquals(
                    "Phrases '${phraseA.label}' and '${phraseB.label}' must have distinct timings",
                    patternA.timings.toList(),
                    patternB.timings.toList()
                )
            }
        }
    }

    @Test
    fun all8Patterns_stayUnder3SecondsInQuietModeAtSpeed1() {
        val ctx = RenderContext(
            profile = UserProfile(speedScale = 1.0f),
            environment = Environment.QUIET
        )
        for (phrase in PhraseCatalog.phrases) {
            val totalMs = PhraseEncoder.render(phrase, ctx).totalDurationMs
            assertTrue(
                "Phrase '${phrase.label}' exceeded 3000 ms in Quiet mode: $totalMs ms",
                totalMs < 3000L
            )
        }
    }

    @Test
    fun all8Phrases_renderValidPatternsAcrossAllEnvironmentsAndTiers() {
        for (tier in CapabilityTier.entries) {
            for (env in Environment.entries) {
                for (forceFull in listOf(false, true)) {
                    val ctx = RenderContext(
                        profile = UserProfile(amplitudeScale = 0.8f),
                        tier = tier,
                        environment = env,
                        forceFullStrength = forceFull
                    )
                    for (phrase in PhraseCatalog.phrases) {
                        val pattern = PhraseEncoder.render(phrase, ctx)

                        assertEquals(pattern.timings.size, pattern.amplitudes.size)
                        assertTrue(pattern.timings.isNotEmpty())
                        assertEquals(0L, pattern.timings[0])
                        assertEquals(0, pattern.amplitudes[0])

                        for (i in 1 until pattern.timings.size) {
                            assertTrue(
                                "Non-positive timing at index $i for ${phrase.label}: ${pattern.timings[i]}",
                                pattern.timings[i] > 0L
                            )
                            assertTrue(
                                "Amplitude out of bounds at index $i for ${phrase.label}: ${pattern.amplitudes[i]}",
                                pattern.amplitudes[i] in 0..255
                            )
                        }

                        assertEquals(
                            pattern.totalDurationMs,
                            pattern.segments.sumOf { it.durationMs }
                        )

                        val pulseAmplitudes = pattern.amplitudes.filterIndexed { index, amp ->
                            index > 0 && amp > 0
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
                                "Non-quiet environment $env should unroll a repeat gap for ${phrase.label}",
                                pattern.segments.any { it.type == SegmentType.REPEAT_GAP }
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun codec_roundTripsAll8PhraseIdsInDomain1() {
        val uniquePayloads = mutableSetOf<Pair<Byte, Byte>>()
        for (phrase in PhraseCatalog.phrases) {
            val bytes = HapticCodec.encode(phrase)
            assertEquals(2, bytes.size)
            assertEquals(0x11.toByte(), bytes[0])
            assertEquals(phrase.id.toByte(), bytes[1])
            uniquePayloads.add(bytes[0] to bytes[1])

            val decoded = HapticCodec.decode(bytes)
            assertEquals(HapticCodec.DecodeResult.PhraseSuccess(phrase), decoded)
        }
        assertEquals(8, uniquePayloads.size)
    }

    @Test
    fun codec_rejectsUnknownPhraseIdsInDomain1() {
        val invalidIds = listOf(8, 9, 15, 127, 255)
        for (id in invalidIds) {
            val bytes = byteArrayOf(0x11, id.toByte())
            val result = HapticCodec.decode(bytes)
            assertTrue(
                "Expected Error for unknown phrase id $id, got $result",
                result is HapticCodec.DecodeResult.Error
            )
        }
    }
}
