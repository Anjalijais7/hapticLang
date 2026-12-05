package com.anjali.hapticlang.domain.model

// Role of a single timeline element for the on-screen visualiser
enum class SegmentType {
    PULSE,
    GAP,
    FIELD_GAP,
    REPEAT_GAP
}

// Which semantic field a segment belongs to (null for inter-field or repeat gaps)
enum class HapticField {
    URGENCY,
    DIRECTION,
    DISTANCE,
    CONFIRM
}

// Visualiser-friendly representation of one pulse or silence interval
data class Segment(
    val type: SegmentType,
    val durationMs: Long,
    val field: HapticField? = null
)

/**
 * Rendered waveform ready for VibrationEffect.createWaveform(timings, amplitudes, -1)
 * plus labelled segments for the visualiser. Repeats are unrolled into the arrays.
 */
data class HapticPattern(
    val timings: LongArray,
    val amplitudes: IntArray,
    val segments: List<Segment>
) {
    val totalDurationMs: Long
        get() = timings.sum()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is HapticPattern) return false
        return timings.contentEquals(other.timings) &&
            amplitudes.contentEquals(other.amplitudes) &&
            segments == other.segments
    }

    override fun hashCode(): Int {
        var result = timings.contentHashCode()
        result = 31 * result + amplitudes.contentHashCode()
        result = 31 * result + segments.hashCode()
        return result
    }
}
