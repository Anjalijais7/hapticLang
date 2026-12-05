package com.anjali.hapticlang

import com.anjali.hapticlang.domain.encode.HapticEncoder
import com.anjali.hapticlang.domain.model.HapticMessage
import com.anjali.hapticlang.domain.model.HapticPattern
import com.anjali.hapticlang.domain.model.RenderContext
import com.anjali.hapticlang.domain.model.SegmentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import kotlin.math.abs

/**
 * Spec Section 11.2: pairwise distinguishability across all 72 messages
 * (default profile, Quiet mode) and summary of the closest pair.
 */
class DistinguishabilityTest {

    // Structural field signature: list of fields, each represented by its pulse durations.
    private fun fieldSignature(pattern: HapticPattern): List<List<Long>> {
        val fields = mutableListOf<MutableList<Long>>()
        var current = mutableListOf<Long>()
        for (segment in pattern.segments) {
            when (segment.type) {
                SegmentType.PULSE -> current.add(segment.durationMs)
                SegmentType.FIELD_GAP -> {
                    fields.add(current)
                    current = mutableListOf()
                }
                SegmentType.REPEAT_GAP -> break
                SegmentType.GAP -> Unit
            }
        }
        if (current.isNotEmpty()) fields.add(current)
        return fields
    }

    @Test
    fun all72Messages_differStructurallyPairwise() {
        val ctx = RenderContext()
        val messages = HapticMessage.allMessages()
        assertEquals(72, messages.size)

        val rendered = messages.map { it to HapticEncoder.render(it, ctx) }
        val signatures = rendered.map { (msg, pat) -> msg to fieldSignature(pat) }

        var pairCount = 0
        var closestPairSummary = ""
        var minSameShapeDiffMs = Long.MAX_VALUE
        var closestSameShapePair: Pair<HapticMessage, HapticMessage>? = null

        for (i in signatures.indices) {
            for (j in i + 1 until signatures.size) {
                pairCount++
                val (msgA, sigA) = signatures[i]
                val (msgB, sigB) = signatures[j]

                assertNotEquals(
                    "Messages $msgA and $msgB share identical field signature $sigA",
                    sigA,
                    sigB
                )

                // Check same field count and same pulse counts per field to find nearest duration pair
                if (sigA.size == sigB.size && sigA.zip(sigB).all { (a, b) -> a.size == b.size }) {
                    val l1Diff = sigA.flatten().zip(sigB.flatten()).sumOf { (a, b) -> abs(a - b) }
                    if (l1Diff < minSameShapeDiffMs) {
                        minSameShapeDiffMs = l1Diff
                        closestSameShapePair = msgA to msgB
                        closestPairSummary =
                            "Closest pair (same pulse counts): $msgA vs $msgB, pulse L1 diff = ${l1Diff} ms"
                    }
                }
            }
        }

        assertEquals(72 * 71 / 2, pairCount)
        checkNotNull(closestSameShapePair)
        println("DistinguishabilityTest: checked $pairCount pairs, all structurally distinct.")
        println(closestPairSummary)
    }
}
