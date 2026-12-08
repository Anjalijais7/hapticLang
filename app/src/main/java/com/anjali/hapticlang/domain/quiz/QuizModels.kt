package com.anjali.hapticlang.domain.quiz

import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.model.HapticMessage
import com.anjali.hapticlang.domain.model.Urgency
import com.anjali.hapticlang.domain.model.UserProfile

enum class QuizRoundType(val label: String) {
    PRE("PRE-training"),
    PRACTICE("PRACTICE"),
    POST("POST-training")
}

enum class HoldingType(val label: String) {
    HAND("Hand"),
    POCKET("Pocket"),
    TABLE("Table")
}

enum class CaseState(val label: String) {
    ON("On"),
    OFF("Off")
}

enum class SelectionMode {
    RANDOM,
    ADAPTIVE
}

/**
 * Single logged quiz trial with full hardware, environment, context, and profile metadata.
 */
data class QuizRecord(
    val participant: String,
    val timestampMs: Long,
    val roundType: QuizRoundType,
    val trialCount: Int,
    val feedbackShown: Boolean,
    val seed: Long,
    val trialNumber: Int,
    val expected: HapticMessage,
    val actual: HapticMessage,
    val urgencyCorrect: Boolean,
    val directionCorrect: Boolean,
    val distanceCorrect: Boolean,
    val confirmCorrect: Boolean,
    val fullCorrect: Boolean,
    val replaysUsed: Int,
    val environment: Environment,
    val tier: CapabilityTier,
    val forceFullStrength: Boolean,
    val deviceModel: String,
    val holding: HoldingType,
    val caseState: CaseState,
    val profile: UserProfile,
    val profileVersion: Int = 1,
    val id: String = "",
    val selectionMode: SelectionMode = SelectionMode.RANDOM
)

data class FieldScore(
    val correct: Int,
    val total: Int,
    val accuracy: Double,
    val chanceFloor: Double,
    val chanceCorrected: Double
)

/**
 * Confusion matrix where rows = expected labels and columns = actual user answers.
 */
data class ConfusionMatrix<T : Enum<T>>(
    val labels: List<T>,
    val counts: List<List<Int>>
) {
    fun count(expected: T, actual: T): Int {
        val r = labels.indexOf(expected)
        val c = labels.indexOf(actual)
        if (r < 0 || c < 0) return 0
        return counts[r][c]
    }
}

data class QuizSummary(
    val trialCount: Int,
    val urgency: FieldScore,
    val direction: FieldScore,
    val distance: FieldScore,
    val confirm: FieldScore,
    val fullMessage: FieldScore,
    val urgencyConfusion: ConfusionMatrix<Urgency>,
    val directionConfusion: ConfusionMatrix<Direction>,
    val distanceConfusion: ConfusionMatrix<Distance>,
    val confirmConfusion: ConfusionMatrix<Confirm>
)
