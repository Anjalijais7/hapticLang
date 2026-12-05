package com.anjali.hapticlang.domain.model

import com.anjali.hapticlang.domain.encode.HapticTimings

// Physical environment preset affecting amplitude, field gap, and repetition
enum class Environment {
    QUIET,
    WALKING,
    POCKET
}

// Device vibrator capability tier (Section 9.3 of HAPTIC_SPEC.md)
enum class CapabilityTier {
    NONE,
    ON_OFF,
    AMPLITUDE,
    PRIMITIVES
}

// Stored user learning and calibration preferences
data class UserProfile(
    val speedScale: Float = 1.0f,
    val fieldGapOffset: Int = 0,
    val tickDuration: Int = HapticTimings.TICK,
    val amplitudeScale: Float = 1.0f,
    val repeatMessage: Boolean = false
)

// Complete rendering context for translating a HapticMessage into a HapticPattern
data class RenderContext(
    val profile: UserProfile = UserProfile(),
    val tier: CapabilityTier = CapabilityTier.AMPLITUDE,
    val environment: Environment = Environment.QUIET,
    val forceFullStrength: Boolean = false
)
