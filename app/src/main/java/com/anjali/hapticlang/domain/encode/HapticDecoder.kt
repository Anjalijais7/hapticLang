package com.anjali.hapticlang.domain.encode

import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.HapticMessage
import com.anjali.hapticlang.domain.model.HapticPattern
import com.anjali.hapticlang.domain.model.RenderContext
import com.anjali.hapticlang.domain.model.Urgency
import kotlin.math.abs

/**
 * Decodes a HapticPattern back into a HapticMessage using ONLY timings and amplitudes
 * (never segments), verifying that the waveform itself carries the full message.
 */
object HapticDecoder {

    fun decode(pattern: HapticPattern, ctx: RenderContext): HapticMessage {
        require(ctx.tier != CapabilityTier.NONE) {
            "Cannot decode visual-only pattern (CapabilityTier.NONE has zero amplitudes)"
        }
        require(pattern.timings.size == pattern.amplitudes.size) {
            "timings and amplitudes must have equal length"
        }

        // Largest intra-field gap is DIR_GAP (150 ms > TICK_GAP 110 ms)
        val maxIntraGap = HapticTimings.effectiveDirGapMs(ctx).toDouble()
        val fieldGap = HapticTimings.effectiveFieldGapMs(ctx).toDouble()
        val repeatGap = HapticTimings.repeatGapMs(fieldGap.toLong()).toDouble()

        val fieldSplitThreshold = (maxIntraGap + fieldGap) / 2.0
        val repeatStopThreshold = (fieldGap + repeatGap) / 2.0

        val fields = mutableListOf<MutableList<Double>>()
        var currentField = mutableListOf<Double>()

        for (i in pattern.timings.indices) {
            val duration = pattern.timings[i]
            val amplitude = pattern.amplitudes[i]

            if (duration <= 0L) continue

            if (amplitude > 0) {
                // Undo speedScale to classify against baseline spec durations
                currentField.add(duration / ctx.profile.speedScale.toDouble())
            } else {
                val gapMs = duration.toDouble()
                if (gapMs >= repeatStopThreshold) {
                    // Stop at the first gap close to REPEAT_GAP (first play is complete)
                    break
                } else if (gapMs > fieldSplitThreshold) {
                    if (currentField.isNotEmpty()) {
                        fields.add(currentField)
                        currentField = mutableListOf()
                    }
                }
            }
        }

        if (currentField.isNotEmpty()) {
            fields.add(currentField)
        }

        require(fields.size == 3 || fields.size == 4) {
            "Expected 3 or 4 fields, found ${fields.size}"
        }

        val urgency = classifyUrgency(fields[0])
        val direction = classifyDirection(fields[1])
        val distance = classifyDistance(fields[2])
        val confirm = if (fields.size == 4) {
            classifyConfirm(fields[3])
        } else {
            Confirm.NONE
        }

        return HapticMessage(
            urgency = urgency,
            direction = direction,
            distance = distance,
            confirm = confirm
        )
    }

    private fun classifyUrgency(pulses: List<Double>): Urgency {
        require(pulses.size == 1) { "Urgency field must have 1 pulse, got ${pulses.size}" }
        val d = pulses[0]
        val candidates = listOf(
            Urgency.LOW to HapticTimings.URGENCY_LOW.toDouble(),
            Urgency.MEDIUM to HapticTimings.URGENCY_MEDIUM.toDouble(),
            Urgency.HIGH to HapticTimings.URGENCY_HIGH.toDouble()
        )
        return candidates.minBy { (_, target) -> abs(d - target) }.first
    }

    // Distinguishes directions by both pulse count and pulse length (TAP vs LONG).
    private fun classifyDirection(pulses: List<Double>): Direction {
        val tapLongMidpoint = (HapticTimings.TAP + HapticTimings.LONG) / 2.0
        val meanPulse = pulses.average()

        return when (pulses.size) {
            1 -> {
                require(meanPulse >= tapLongMidpoint) {
                    "Single-pulse direction must be LONG, got ${pulses[0]} ms"
                }
                Direction.RIGHT
            }
            2 -> if (meanPulse < tapLongMidpoint) {
                Direction.LEFT
            } else {
                Direction.TURN_AROUND
            }
            3 -> {
                require(meanPulse < tapLongMidpoint) {
                    "Three-pulse direction must be TAPs, got average $meanPulse ms"
                }
                Direction.STRAIGHT
            }
            else -> throw IllegalArgumentException(
                "Direction field must have 1, 2, or 3 pulses, got ${pulses.size}"
            )
        }
    }

    private fun classifyDistance(pulses: List<Double>): Distance = when (pulses.size) {
        1 -> Distance.FAR
        2 -> Distance.MID
        3 -> Distance.NEAR
        else -> throw IllegalArgumentException(
            "Distance field must have 1, 2, or 3 pulses, got ${pulses.size}"
        )
    }

    private fun classifyConfirm(pulses: List<Double>): Confirm {
        require(pulses.size == 2) { "Confirm field must have 2 pulses, got ${pulses.size}" }
        return Confirm.ACTION_REQUIRED
    }
}
