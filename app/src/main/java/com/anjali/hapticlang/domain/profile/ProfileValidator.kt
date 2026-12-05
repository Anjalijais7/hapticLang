package com.anjali.hapticlang.domain.profile

import com.anjali.hapticlang.domain.encode.HapticTimings
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.model.HapticMessage
import com.anjali.hapticlang.domain.model.RenderContext
import com.anjali.hapticlang.domain.model.Urgency
import com.anjali.hapticlang.domain.model.UserProfile
import kotlin.math.roundToInt

/**
 * Pure-Kotlin helpers for validating, clamping, and resetting UserProfile and
 * building calibration preview contexts.
 */
object ProfileValidator {

    val calibrationSampleMessage = HapticMessage(
        urgency = Urgency.MEDIUM,
        direction = Direction.LEFT,
        distance = Distance.MID,
        confirm = Confirm.NONE
    )

    fun defaultProfile(): UserProfile = UserProfile()

    fun clamp(profile: UserProfile): UserProfile = UserProfile(
        speedScale = profile.speedScale.coerceIn(
            HapticTimings.MIN_SPEED_SCALE,
            HapticTimings.MAX_SPEED_SCALE
        ),
        fieldGapOffset = profile.fieldGapOffset.coerceIn(0, HapticTimings.MAX_FIELD_GAP_OFFSET),
        tickDuration = profile.tickDuration.coerceIn(
            HapticTimings.MIN_PULSE.toInt(),
            HapticTimings.MAX_TICK_DURATION
        ),
        amplitudeScale = profile.amplitudeScale.coerceIn(
            HapticTimings.MIN_AMPLITUDE_SCALE,
            HapticTimings.MAX_AMPLITUDE_SCALE
        ),
        repeatMessage = profile.repeatMessage
    )

    fun parseEnvironment(rawName: String?): Environment =
        Environment.entries.firstOrNull { it.name == rawName } ?: Environment.QUIET

    fun calibrationContext(
        baseProfile: UserProfile,
        draftAmplitudeScale: Float,
        tier: CapabilityTier,
        environment: Environment,
        forceFullStrength: Boolean
    ): RenderContext {
        val clampedScale = draftAmplitudeScale.coerceIn(
            HapticTimings.MIN_AMPLITUDE_SCALE,
            HapticTimings.MAX_AMPLITUDE_SCALE
        )
        return RenderContext(
            profile = clamp(baseProfile).copy(amplitudeScale = clampedScale),
            tier = tier,
            environment = environment,
            forceFullStrength = forceFullStrength
        )
    }

    fun effectiveAmplitude(
        amplitudeScale: Float,
        environment: Environment,
        tier: CapabilityTier,
        forceFullStrength: Boolean
    ): Int {
        if (tier == CapabilityTier.NONE) return 0
        if (tier == CapabilityTier.ON_OFF || forceFullStrength) {
            return HapticTimings.FULL_STRENGTH_AMPLITUDE
        }
        val clampedScale = amplitudeScale.coerceIn(
            HapticTimings.MIN_AMPLITUDE_SCALE,
            HapticTimings.MAX_AMPLITUDE_SCALE
        )
        val raw = HapticTimings.BASE_AMPLITUDE *
            clampedScale *
            HapticTimings.envAmplitudeMultiplier(environment)
        return raw.roundToInt().coerceIn(1, HapticTimings.FULL_STRENGTH_AMPLITUDE)
    }
}
