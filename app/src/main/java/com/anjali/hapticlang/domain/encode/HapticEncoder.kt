package com.anjali.hapticlang.domain.encode

import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.model.HapticField
import com.anjali.hapticlang.domain.model.HapticMessage
import com.anjali.hapticlang.domain.model.HapticPattern
import com.anjali.hapticlang.domain.model.RenderContext
import com.anjali.hapticlang.domain.model.Segment
import com.anjali.hapticlang.domain.model.SegmentType
import com.anjali.hapticlang.domain.model.Urgency
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Converts a semantic HapticMessage and RenderContext into a HapticPattern
 * following HAPTIC_SPEC.md v0.3 Sections 1 to 9.
 */
object HapticEncoder {

    fun renderSinglePlay(message: HapticMessage, ctx: RenderContext): HapticPattern =
        render(message, ctx, includeRepeat = false)

    fun render(
        message: HapticMessage,
        ctx: RenderContext,
        includeRepeat: Boolean = true
    ): HapticPattern {
        val amplitude = computeAmplitude(ctx)
        val dirGap = HapticTimings.effectiveDirGapMs(ctx)
        val tickGap = HapticTimings.effectiveTickGapMs(ctx)
        val fieldGap = HapticTimings.effectiveFieldGapMs(ctx)
        val repeatGap = HapticTimings.repeatGapMs(fieldGap)

        val shouldRepeat = includeRepeat &&
            (ctx.environment != Environment.QUIET || ctx.profile.repeatMessage)
        val playCount = if (shouldRepeat) 2 else 1

        val timings = ArrayList<Long>(32)
        val amplitudes = ArrayList<Int>(32)
        val segments = ArrayList<Segment>(32)

        // Android waveform convention: start with a 0 ms off period.
        timings.add(0L)
        amplitudes.add(0)

        for (playIndex in 0 until playCount) {
            if (playIndex > 0) {
                timings.add(repeatGap)
                amplitudes.add(0)
                segments.add(Segment(SegmentType.REPEAT_GAP, repeatGap, field = null))
            }

            appendSinglePlay(
                message = message,
                ctx = ctx,
                amplitude = amplitude,
                dirGap = dirGap,
                tickGap = tickGap,
                fieldGap = fieldGap,
                timings = timings,
                amplitudes = amplitudes,
                segments = segments
            )
        }

        return HapticPattern(
            timings = timings.toLongArray(),
            amplitudes = amplitudes.toIntArray(),
            segments = segments
        )
    }

    private fun appendSinglePlay(
        message: HapticMessage,
        ctx: RenderContext,
        amplitude: Int,
        dirGap: Long,
        tickGap: Long,
        fieldGap: Long,
        timings: MutableList<Long>,
        amplitudes: MutableList<Int>,
        segments: MutableList<Segment>
    ) {
        // Field 1: Urgency (1 pulse)
        val urgencyMs = when (message.urgency) {
            Urgency.LOW -> HapticTimings.URGENCY_LOW
            Urgency.MEDIUM -> HapticTimings.URGENCY_MEDIUM
            Urgency.HIGH -> HapticTimings.URGENCY_HIGH
        }
        appendFieldPulses(
            pulses = listOf(scalePulse(urgencyMs, ctx.profile.speedScale)),
            field = HapticField.URGENCY,
            amplitude = amplitude,
            intraGap = tickGap,
            timings = timings,
            amplitudes = amplitudes,
            segments = segments
        )

        appendFieldGap(fieldGap, timings, amplitudes, segments)

        // Field 2: Direction (pulse count + pulse length)
        val directionPulses = when (message.direction) {
            Direction.RIGHT -> listOf(HapticTimings.LONG)
            Direction.LEFT -> listOf(HapticTimings.TAP, HapticTimings.TAP)
            Direction.STRAIGHT -> listOf(HapticTimings.TAP, HapticTimings.TAP, HapticTimings.TAP)
            Direction.TURN_AROUND -> listOf(HapticTimings.LONG, HapticTimings.LONG)
        }.map { scalePulse(it, ctx.profile.speedScale) }

        appendFieldPulses(
            pulses = directionPulses,
            field = HapticField.DIRECTION,
            amplitude = amplitude,
            intraGap = dirGap,
            timings = timings,
            amplitudes = amplitudes,
            segments = segments
        )

        appendFieldGap(fieldGap, timings, amplitudes, segments)

        // Field 3: Distance (tap count: 1=Far, 2=Mid, 3=Near)
        val tickCount = when (message.distance) {
            Distance.FAR -> 1
            Distance.MID -> 2
            Distance.NEAR -> 3
        }
        val tickBaseMs = ctx.profile.tickDuration.coerceAtLeast(HapticTimings.MIN_PULSE.toInt())
        val tickMs = scalePulse(tickBaseMs, ctx.profile.speedScale)
        appendFieldPulses(
            pulses = List(tickCount) { tickMs },
            field = HapticField.DISTANCE,
            amplitude = amplitude,
            intraGap = tickGap,
            timings = timings,
            amplitudes = amplitudes,
            segments = segments
        )

        // Field 4: Confirmation (optional, uses TICK_GAP)
        if (message.confirm == Confirm.ACTION_REQUIRED) {
            appendFieldGap(fieldGap, timings, amplitudes, segments)
            val confirmPulse = scalePulse(HapticTimings.CONFIRM_PULSE, ctx.profile.speedScale)
            appendFieldPulses(
                pulses = listOf(confirmPulse, confirmPulse),
                field = HapticField.CONFIRM,
                amplitude = amplitude,
                intraGap = tickGap,
                timings = timings,
                amplitudes = amplitudes,
                segments = segments
            )
        }
    }

    private fun appendFieldPulses(
        pulses: List<Long>,
        field: HapticField,
        amplitude: Int,
        intraGap: Long,
        timings: MutableList<Long>,
        amplitudes: MutableList<Int>,
        segments: MutableList<Segment>
    ) {
        pulses.forEachIndexed { index, pulseMs ->
            if (index > 0) {
                timings.add(intraGap)
                amplitudes.add(0)
                segments.add(Segment(SegmentType.GAP, intraGap, field))
            }
            timings.add(pulseMs)
            amplitudes.add(amplitude)
            segments.add(Segment(SegmentType.PULSE, pulseMs, field))
        }
    }

    private fun appendFieldGap(
        fieldGap: Long,
        timings: MutableList<Long>,
        amplitudes: MutableList<Int>,
        segments: MutableList<Segment>
    ) {
        timings.add(fieldGap)
        amplitudes.add(0)
        segments.add(Segment(SegmentType.FIELD_GAP, fieldGap, field = null))
    }

    private fun scalePulse(baseMs: Int, speedScale: Float): Long =
        (baseMs * speedScale).roundToLong().coerceAtLeast(HapticTimings.MIN_PULSE)

    private fun computeAmplitude(ctx: RenderContext): Int {
        if (ctx.tier == CapabilityTier.NONE) return 0
        if (ctx.tier == CapabilityTier.ON_OFF || ctx.forceFullStrength) {
            return HapticTimings.FULL_STRENGTH_AMPLITUDE
        }
        val raw = HapticTimings.BASE_AMPLITUDE *
            ctx.profile.amplitudeScale *
            HapticTimings.envAmplitudeMultiplier(ctx.environment)
        return raw.roundToInt().coerceIn(1, HapticTimings.FULL_STRENGTH_AMPLITUDE)
    }
}
