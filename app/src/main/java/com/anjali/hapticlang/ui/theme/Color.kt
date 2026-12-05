package com.anjali.hapticlang.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.anjali.hapticlang.domain.model.HapticField

// Light palette — Tactile Teal & Warm Amber
val LightPrimary = Color(0xFF0F5C6E)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFCBEBF3)
val LightOnPrimaryContainer = Color(0xFF052933)

val LightSecondary = Color(0xFF3B4D7A)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFDCE2F7)
val LightOnSecondaryContainer = Color(0xFF141E3A)

val LightTertiary = Color(0xFFB85D19)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFFFE0C8)
val LightOnTertiaryContainer = Color(0xFF3B1800)

val LightBackground = Color(0xFFF5F7FA)
val LightOnBackground = Color(0xFF121A21)
val LightSurface = Color(0xFFFFFFFF)
val LightOnSurface = Color(0xFF121A21)
val LightSurfaceVariant = Color(0xFFE4EBF0)
val LightOnSurfaceVariant = Color(0xFF42505C)
val LightSurfaceContainerLow = Color(0xFFF0F4F8)
val LightSurfaceContainer = Color(0xFFE9EFF4)
val LightSurfaceContainerHigh = Color(0xFFE0E7EE)
val LightOutline = Color(0xFF707E8A)
val LightOutlineVariant = Color(0xFFCCD6DF)

val LightError = Color(0xFFBA1A1A)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFFFDAD6)
val LightOnErrorContainer = Color(0xFF410002)

// Dark palette — Deep Slate with Aqua Teal & Warm Apricot
val DarkPrimary = Color(0xFF6DD2E8)
val DarkOnPrimary = Color(0xFF003542)
val DarkPrimaryContainer = Color(0xFF0C4B5A)
val DarkOnPrimaryContainer = Color(0xFFBCEBF6)

val DarkSecondary = Color(0xFFB4C3F0)
val DarkOnSecondary = Color(0xFF1E2D56)
val DarkSecondaryContainer = Color(0xFF2E3F6B)
val DarkOnSecondaryContainer = Color(0xFFDCE4FA)

val DarkTertiary = Color(0xFFFFB680)
val DarkOnTertiary = Color(0xFF4E2200)
val DarkTertiaryContainer = Color(0xFF7D3B08)
val DarkOnTertiaryContainer = Color(0xFFFFE0C8)

val DarkBackground = Color(0xFF0E1419)
val DarkOnBackground = Color(0xFFE6ECEF)
val DarkSurface = Color(0xFF141C24)
val DarkOnSurface = Color(0xFFE6ECEF)
val DarkSurfaceVariant = Color(0xFF26323D)
val DarkOnSurfaceVariant = Color(0xFFB7C4CF)
val DarkSurfaceContainerLow = Color(0xFF18212A)
val DarkSurfaceContainer = Color(0xFF1E2832)
val DarkSurfaceContainerHigh = Color(0xFF26323E)
val DarkOutline = Color(0xFF84929E)
val DarkOutlineVariant = Color(0xFF384654)

val DarkError = Color(0xFFFFB4AB)
val DarkOnError = Color(0xFF690005)
val DarkErrorContainer = Color(0xFF93000A)
val DarkOnErrorContainer = Color(0xFFFFDAD6)

@Immutable
data class FieldColorPair(
    val accent: Color,
    val container: Color,
    val onContainer: Color
)

@Immutable
data class HapticFieldColors(
    val urgency: FieldColorPair,
    val direction: FieldColorPair,
    val distance: FieldColorPair,
    val confirm: FieldColorPair,
    val success: FieldColorPair
) {
    fun forField(field: HapticField): FieldColorPair = when (field) {
        HapticField.URGENCY -> urgency
        HapticField.DIRECTION -> direction
        HapticField.DISTANCE -> distance
        HapticField.CONFIRM -> confirm
    }
}

val LightFieldColors = HapticFieldColors(
    urgency = FieldColorPair(
        accent = Color(0xFFC93B2B),
        container = Color(0xFFFDE4E0),
        onContainer = Color(0xFF6E180F)
    ),
    direction = FieldColorPair(
        accent = Color(0xFF0D6E7A),
        container = Color(0xFFD4F1F4),
        onContainer = Color(0xFF05383F)
    ),
    distance = FieldColorPair(
        accent = Color(0xFF4B56B2),
        container = Color(0xFFE3E6FC),
        onContainer = Color(0xFF1E2563)
    ),
    confirm = FieldColorPair(
        accent = Color(0xFFB06000),
        container = Color(0xFFFFEAD0),
        onContainer = Color(0xFF4E2700)
    ),
    success = FieldColorPair(
        accent = Color(0xFF1E7A45),
        container = Color(0xFFD6F2E0),
        onContainer = Color(0xFF0B3D1F)
    )
)

val DarkFieldColors = HapticFieldColors(
    urgency = FieldColorPair(
        accent = Color(0xFFFF897A),
        container = Color(0xFF5C1B15),
        onContainer = Color(0xFFFFDAD5)
    ),
    direction = FieldColorPair(
        accent = Color(0xFF5ED4E3),
        container = Color(0xFF0B464F),
        onContainer = Color(0xFFC6F3F8)
    ),
    distance = FieldColorPair(
        accent = Color(0xFFA6B0FF),
        container = Color(0xFF293173),
        onContainer = Color(0xFFE0E3FF)
    ),
    confirm = FieldColorPair(
        accent = Color(0xFFFFB85C),
        container = Color(0xFF5E3500),
        onContainer = Color(0xFFFFE6C4)
    ),
    success = FieldColorPair(
        accent = Color(0xFF6ED896),
        container = Color(0xFF114A29),
        onContainer = Color(0xFFC9F5D8)
    )
)
