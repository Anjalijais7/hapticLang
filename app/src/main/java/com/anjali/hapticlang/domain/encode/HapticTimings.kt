package com.anjali.hapticlang.domain.encode

import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.model.RenderContext
import kotlin.math.max
import kotlin.math.roundToLong

/**
 * Single source of truth for all HapticLang v0.3 timing and rendering constants.
 * Retune constants here to adjust feel across encoder, decoder, and tests.
 */
object HapticTimings {
    // Section 2: Core timing constants (ms at baseline speedScale = 1.0)
    const val TAP = 100
    const val LONG = 450
    const val TICK = 70
    const val MIN_PULSE = 60L // Blur floor: distance ticks never shorter than 60 ms
    const val DIR_GAP = 150
    const val TICK_GAP = 110
    const val FIELD_GAP = 400
    const val MAX_FIELD_GAP = 600L
    const val MIN_REPEAT_GAP = 1000L

    // Section 3: Urgency durations (ms)
    const val URGENCY_LOW = 100
    const val URGENCY_MEDIUM = 250
    const val URGENCY_HIGH = 500

    // Section 6: Confirm pulse duration (ms)
    const val CONFIRM_PULSE = 120

    // Section 8 & 9: Speed scale and personalisation limits
    const val MIN_SPEED_SCALE = 0.8f
    const val MAX_SPEED_SCALE = 1.2f
    const val MAX_FIELD_GAP_OFFSET = 100
    const val MAX_TICK_DURATION = 100
    const val MIN_AMPLITUDE_SCALE = 0.6f
    const val MAX_AMPLITUDE_SCALE = 1.5f

    // Section 9.1: Amplitude baseline and full strength
    const val BASE_AMPLITUDE = 170f
    const val FULL_STRENGTH_AMPLITUDE = 255

    // Section 9.2: Environment multipliers
    fun envAmplitudeMultiplier(environment: Environment): Float = when (environment) {
        Environment.QUIET -> 1.0f
        Environment.WALKING -> 1.25f
        Environment.POCKET -> 1.5f
    }

    fun envFieldGapMultiplier(environment: Environment): Float = when (environment) {
        Environment.QUIET -> 1.0f
        Environment.WALKING -> 1.3f
        Environment.POCKET -> 1.3f
    }

    fun effectiveDirGapMs(ctx: RenderContext): Long =
        (DIR_GAP * ctx.profile.speedScale).roundToLong().coerceAtLeast(1L)

    fun effectiveTickGapMs(ctx: RenderContext): Long =
        (TICK_GAP * ctx.profile.speedScale).roundToLong().coerceAtLeast(1L)

    fun effectiveFieldGapMs(ctx: RenderContext): Long {
        val raw = (FIELD_GAP + ctx.profile.fieldGapOffset) *
            envFieldGapMultiplier(ctx.environment) *
            ctx.profile.speedScale
        return raw.roundToLong().coerceIn(1L, MAX_FIELD_GAP)
    }

    fun repeatGapMs(effectiveFieldGap: Long): Long =
        max(MIN_REPEAT_GAP, 3L * effectiveFieldGap)
}
