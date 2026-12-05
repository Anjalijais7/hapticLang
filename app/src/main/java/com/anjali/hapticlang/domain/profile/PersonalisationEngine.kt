package com.anjali.hapticlang.domain.profile

import com.anjali.hapticlang.domain.encode.HapticTimings
import com.anjali.hapticlang.domain.model.UserProfile
import com.anjali.hapticlang.domain.quiz.QuizRoundType
import com.anjali.hapticlang.domain.quiz.QuizSummary
import kotlin.math.roundToInt

/**
 * Snapshot of one completed quiz round's adaptation check for a participant.
 */
data class AdaptationRecord(
    val timestampMs: Long,
    val roundType: QuizRoundType,
    val urgencyAccuracy: Double,
    val directionAccuracy: Double,
    val distanceAccuracy: Double,
    val confirmAccuracy: Double,
    val reasons: List<String>,
    val resultingVersion: Int
)

/**
 * Per-participant adaptive state stored in DataStore (amplitudeScale stays device-wide).
 */
data class ParticipantProfileState(
    val speedScale: Float = 1.0f,
    val fieldGapOffset: Int = 0,
    val tickDuration: Int = HapticTimings.TICK,
    val repeatMessage: Boolean = false,
    val profileVersion: Int = 1,
    val adaptationHistory: List<AdaptationRecord> = emptyList()
) {
    fun toUserProfile(deviceAmplitudeScale: Float): UserProfile = ProfileValidator.clamp(
        UserProfile(
            speedScale = speedScale,
            fieldGapOffset = fieldGapOffset,
            tickDuration = tickDuration,
            amplitudeScale = deviceAmplitudeScale,
            repeatMessage = repeatMessage
        )
    )
}

data class AdaptationResult(
    val updatedProfile: UserProfile,
    val reasons: List<String>
)

/**
 * Pure-Kotlin personalisation rules from HAPTIC_SPEC.md Section 9.4.
 * Adjusts speedScale, fieldGapOffset, tickDuration, and repeatMessage while leaving
 * device amplitudeScale untouched.
 */
object PersonalisationEngine {

    const val LOW_FIELD_THRESHOLD = 0.70
    const val OVERALL_REPEAT_THRESHOLD = 0.60
    const val HIGH_ALL_FIELDS_THRESHOLD = 0.90

    const val SPEED_STEP = 0.1f
    const val GAP_OFFSET_STEP = 50
    const val TICK_STEP = 10

    private const val EPS = 1e-9

    fun adapt(profile: UserProfile, summary: QuizSummary): AdaptationResult = adapt(
        profile = profile,
        urgencyAccuracy = summary.urgency.accuracy,
        directionAccuracy = summary.direction.accuracy,
        distanceAccuracy = summary.distance.accuracy,
        confirmAccuracy = summary.confirm.accuracy
    )

    fun adapt(
        profile: UserProfile,
        urgencyAccuracy: Double,
        directionAccuracy: Double,
        distanceAccuracy: Double,
        confirmAccuracy: Double
    ): AdaptationResult {
        val base = ProfileValidator.clamp(profile)
        val fields = listOf(
            "Urgency" to urgencyAccuracy,
            "Direction" to directionAccuracy,
            "Distance" to distanceAccuracy,
            "Confirm" to confirmAccuracy
        )

        val lowFields = fields.filter { (_, acc) -> acc < LOW_FIELD_THRESHOLD - EPS }
        val overall = (urgencyAccuracy + directionAccuracy + distanceAccuracy + confirmAccuracy) / 4.0
        val allHigh = fields.all { (_, acc) -> acc >= HIGH_ALL_FIELDS_THRESHOLD - EPS }

        val reasons = mutableListOf<String>()
        var nextSpeed = base.speedScale
        var nextGap = base.fieldGapOffset
        var nextTick = base.tickDuration
        var nextRepeat = base.repeatMessage

        if (lowFields.isNotEmpty()) {
            nextSpeed = roundTwoDecimals(base.speedScale + SPEED_STEP).coerceIn(
                HapticTimings.MIN_SPEED_SCALE,
                HapticTimings.MAX_SPEED_SCALE
            )
            nextGap = (base.fieldGapOffset + GAP_OFFSET_STEP).coerceIn(
                0,
                HapticTimings.MAX_FIELD_GAP_OFFSET
            )

            val speedChanged = nextSpeed > base.speedScale
            val gapChanged = nextGap > base.fieldGapOffset

            if (speedChanged || gapChanged) {
                val fieldLead = formatLowFieldLead(lowFields)
                val effect = when {
                    speedChanged && gapChanged -> "so messages now play 10% slower with wider gaps."
                    speedChanged -> "so messages now play 10% slower."
                    else -> "so field gaps are now ${nextGap - base.fieldGapOffset} ms wider (+$nextGap ms)."
                }
                reasons.add("$fieldLead, $effect")
            }

            if (distanceAccuracy < LOW_FIELD_THRESHOLD - EPS) {
                nextTick = (base.tickDuration + TICK_STEP).coerceIn(
                    HapticTimings.MIN_PULSE.toInt(),
                    HapticTimings.MAX_TICK_DURATION
                )
                if (nextTick > base.tickDuration) {
                    reasons.add(
                        "Distance accuracy was ${pct(distanceAccuracy)}%, so distance ticks are now ${nextTick - base.tickDuration} ms longer ($nextTick ms)."
                    )
                }
            }

            if (overall < OVERALL_REPEAT_THRESHOLD - EPS) {
                nextRepeat = true
                if (!base.repeatMessage) {
                    reasons.add(
                        "Overall accuracy was ${pct(overall)}%, so messages now repeat automatically."
                    )
                }
            }
        } else if (allHigh) {
            nextSpeed = roundTwoDecimals(base.speedScale - SPEED_STEP).coerceIn(
                HapticTimings.MIN_SPEED_SCALE,
                HapticTimings.MAX_SPEED_SCALE
            )
            nextGap = (base.fieldGapOffset - GAP_OFFSET_STEP).coerceIn(
                0,
                HapticTimings.MAX_FIELD_GAP_OFFSET
            )
            nextRepeat = false

            val speedChanged = nextSpeed < base.speedScale
            val gapChanged = nextGap < base.fieldGapOffset
            val repeatTurnedOff = base.repeatMessage

            if (speedChanged || gapChanged || repeatTurnedOff) {
                val changes = buildList {
                    if (speedChanged) add("messages now play 10% faster")
                    if (gapChanged) add("field gaps are tighter (+$nextGap ms)")
                    if (repeatTurnedOff) add("repeat mode was turned off")
                }
                reasons.add(
                    "All four fields were 90% or above, so ${joinClauses(changes)}."
                )
            }
        }

        val updated = ProfileValidator.clamp(
            base.copy(
                speedScale = nextSpeed,
                fieldGapOffset = nextGap,
                tickDuration = nextTick,
                repeatMessage = nextRepeat
            )
        )
        return AdaptationResult(updatedProfile = updated, reasons = reasons)
    }

    private fun formatLowFieldLead(lowFields: List<Pair<String, Double>>): String {
        if (lowFields.size == 1) {
            val (name, acc) = lowFields.first()
            return "$name accuracy was ${pct(acc)}%"
        }
        val parts = lowFields.map { (name, acc) -> "$name (${pct(acc)}%)" }
        return "${joinClauses(parts)} accuracy were below 70%"
    }

    private fun joinClauses(items: List<String>): String = when (items.size) {
        0 -> ""
        1 -> items[0]
        2 -> "${items[0]} and ${items[1]}"
        else -> items.dropLast(1).joinToString(", ") + ", and " + items.last()
    }

    private fun pct(accuracy: Double): Int = (accuracy * 100.0).roundToInt()

    private fun roundTwoDecimals(value: Float): Float = (value * 100f).roundToInt() / 100f
}
