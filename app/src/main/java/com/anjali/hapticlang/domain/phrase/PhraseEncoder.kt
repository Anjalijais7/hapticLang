package com.anjali.hapticlang.domain.phrase

import com.anjali.hapticlang.domain.encode.HapticTimings
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.model.HapticPattern
import com.anjali.hapticlang.domain.model.RenderContext
import com.anjali.hapticlang.domain.model.Segment
import com.anjali.hapticlang.domain.model.SegmentType
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Renders a [Phrase] into a [HapticPattern] using the same rendering rules
 * as HapticEncoder: speedScale, spacing, amplitude (full strength on ON_OFF or
 * forceFullStrength), environment repeat behavior, leading 0 ms off period,
 * and unrolled repeats.
 */
object PhraseEncoder {

    fun renderSinglePlay(phrase: Phrase, ctx: RenderContext): HapticPattern =
        render(phrase, ctx, includeRepeat = false)

    fun render(
        phrase: Phrase,
        ctx: RenderContext,
        includeRepeat: Boolean = true
    ): HapticPattern {
        val amplitude = computeAmplitude(ctx)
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
                phrase = phrase,
                ctx = ctx,
                amplitude = amplitude,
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
        phrase: Phrase,
        ctx: RenderContext,
        amplitude: Int,
        timings: MutableList<Long>,
        amplitudes: MutableList<Int>,
        segments: MutableList<Segment>
    ) {
        val intraGapMs = resolveGapMs(phrase.intraGroupGap, ctx)
        val interGapMs = resolveGapMs(phrase.interGroupGap, ctx)
        val interSegmentType = if (phrase.interGroupGap == PhraseGap.FIELD) {
            SegmentType.FIELD_GAP
        } else {
            SegmentType.GAP
        }

        phrase.groups.forEachIndexed { groupIndex, group ->
            if (groupIndex > 0) {
                timings.add(interGapMs)
                amplitudes.add(0)
                segments.add(Segment(interSegmentType, interGapMs, field = null))
            }

            group.forEachIndexed { pulseIndex, pulse ->
                if (pulseIndex > 0) {
                    timings.add(intraGapMs)
                    amplitudes.add(0)
                    segments.add(Segment(SegmentType.GAP, intraGapMs, field = null))
                }
                val pulseMs = scalePulse(pulse.baseMs, ctx.profile.speedScale)
                timings.add(pulseMs)
                amplitudes.add(amplitude)
                segments.add(Segment(SegmentType.PULSE, pulseMs, field = null))
            }
        }
    }

    private fun resolveGapMs(gap: PhraseGap, ctx: RenderContext): Long = when (gap) {
        PhraseGap.TICK -> HapticTimings.effectiveTickGapMs(ctx)
        PhraseGap.DIR -> HapticTimings.effectiveDirGapMs(ctx)
        PhraseGap.FIELD -> HapticTimings.effectiveFieldGapMs(ctx)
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
