package com.anjali.hapticlang.domain.quiz

import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.HapticMessage
import com.anjali.hapticlang.domain.model.Urgency
import kotlin.math.pow

enum class HapticField {
    URGENCY,
    DIRECTION,
    DISTANCE,
    CONFIRM
}

sealed interface HapticElement {
    val field: HapticField
    val displayName: String
    val shortLabel: String
    val sortOrder: Int

    data class UrgencyValue(val value: Urgency) : HapticElement {
        override val field: HapticField = HapticField.URGENCY
        override val shortLabel: String
            get() = when (value) {
                Urgency.LOW -> "Low"
                Urgency.MEDIUM -> "Medium"
                Urgency.HIGH -> "High"
            }
        override val displayName: String
            get() = "$shortLabel urgency"
        override val sortOrder: Int
            get() = value.ordinal
    }

    data class DirectionValue(val value: Direction) : HapticElement {
        override val field: HapticField = HapticField.DIRECTION
        override val shortLabel: String
            get() = when (value) {
                Direction.LEFT -> "Left"
                Direction.RIGHT -> "Right"
                Direction.STRAIGHT -> "Straight"
                Direction.TURN_AROUND -> "Turn around"
            }
        override val displayName: String
            get() = shortLabel
        override val sortOrder: Int
            get() = 10 + value.ordinal
    }

    data class DistanceValue(val value: Distance) : HapticElement {
        override val field: HapticField = HapticField.DISTANCE
        override val shortLabel: String
            get() = when (value) {
                Distance.FAR -> "Far"
                Distance.MID -> "Mid"
                Distance.NEAR -> "Near"
            }
        override val displayName: String
            get() = shortLabel
        override val sortOrder: Int
            get() = 20 + value.ordinal
    }

    data class ConfirmValue(val value: Confirm) : HapticElement {
        override val field: HapticField = HapticField.CONFIRM
        override val shortLabel: String
            get() = when (value) {
                Confirm.NONE -> "No confirm"
                Confirm.ACTION_REQUIRED -> "Action required"
            }
        override val displayName: String
            get() = shortLabel
        override val sortOrder: Int
            get() = 30 + value.ordinal
    }

    companion object {
        val ALL: List<HapticElement> = buildList(12) {
            Urgency.entries.forEach { add(UrgencyValue(it)) }
            Direction.entries.forEach { add(DirectionValue(it)) }
            Distance.entries.forEach { add(DistanceValue(it)) }
            Confirm.entries.forEach { add(ConfirmValue(it)) }
        }

        fun elementsOf(message: HapticMessage): List<HapticElement> = listOf(
            UrgencyValue(message.urgency),
            DirectionValue(message.direction),
            DistanceValue(message.distance),
            ConfirmValue(message.confirm)
        )
    }
}

data class FieldConfusionPair(
    val field: HapticField,
    val expected: HapticElement,
    val actual: HapticElement,
    val count: Int
)

data class ElementWeakness(
    val element: HapticElement,
    val weaknessScore: Double,
    val wrongCount: Int,
    val totalCount: Int,
    val mostConfusedWith: HapticElement? = null,
    val mostConfusedCount: Int = 0
)

/**
 * Pure-Kotlin spaced-repetition weakness model computed from a participant's answered QuizRecords
 * across all round types (PRE, PRACTICE, POST).
 */
data class WeaknessModel(
    val participant: String,
    val totalTrials: Int,
    val elementStats: Map<HapticElement, ElementWeakness>,
    val mostConfusedPairsByField: Map<HapticField, FieldConfusionPair?>
) {
    fun scoreOf(element: HapticElement): Double =
        elementStats[element]?.weaknessScore ?: 0.0

    fun messageWeaknessSum(message: HapticMessage): Double =
        HapticElement.elementsOf(message).sumOf { scoreOf(it) }

    fun topWeakElements(limit: Int = 3): List<ElementWeakness> {
        if (limit <= 0) return emptyList()
        return elementStats.values
            .filter { it.wrongCount > 0 }
            .sortedWith(
                compareByDescending<ElementWeakness> { it.weaknessScore }
                    .thenByDescending { it.wrongCount }
                    .thenBy { it.totalCount }
                    .thenBy { it.element.sortOrder }
            )
            .take(limit)
    }

    companion object {
        const val DEFAULT_HALF_LIFE_TRIALS = 20.0
        private const val LAPLACE_ALPHA = 1.0
        private const val LAPLACE_BETA = 1.0

        fun empty(participant: String = ""): WeaknessModel = WeaknessModel(
            participant = participant,
            totalTrials = 0,
            elementStats = HapticElement.ALL.associateWith { element ->
                ElementWeakness(
                    element = element,
                    weaknessScore = 0.0,
                    wrongCount = 0,
                    totalCount = 0
                )
            },
            mostConfusedPairsByField = HapticField.entries.associateWith { null }
        )

        fun fromRecords(
            participant: String,
            records: List<QuizRecord>,
            halfLifeTrials: Double = DEFAULT_HALF_LIFE_TRIALS
        ): WeaknessModel {
            val normalizedParticipant = participant.trim()
            val safeHalfLife = halfLifeTrials.coerceAtLeast(1.0)
            val participantRecords = records
                .asSequence()
                .filter { it.participant.trim() == normalizedParticipant }
                .filter { hasAnsweredTrial(it) }
                .sortedWith(
                    compareBy<QuizRecord> { it.timestampMs }
                        .thenBy { it.trialNumber }
                )
                .toList()

            if (participantRecords.isEmpty()) {
                return empty(normalizedParticipant)
            }

            val totalCountByElement = HashMap<HapticElement, Int>(16)
            val wrongCountByElement = HashMap<HapticElement, Int>(16)
            val weightedTotalByElement = HashMap<HapticElement, Double>(16)
            val weightedErrorByElement = HashMap<HapticElement, Double>(16)
            val confusionCounts = HashMap<Pair<HapticElement, HapticElement>, Int>()

            val n = participantRecords.size
            for (index in participantRecords.indices) {
                val record = participantRecords[index]
                val ageTrials = (n - 1 - index).toDouble()
                val decayWeight = 0.5.pow(ageTrials / safeHalfLife)

                val expectedElements = HapticElement.elementsOf(record.expected)
                val actualElements = HapticElement.elementsOf(record.actual)

                for (fieldIndex in expectedElements.indices) {
                    val expectedEl = expectedElements[fieldIndex]
                    val actualEl = actualElements[fieldIndex]

                    totalCountByElement[expectedEl] = (totalCountByElement[expectedEl] ?: 0) + 1
                    weightedTotalByElement[expectedEl] =
                        (weightedTotalByElement[expectedEl] ?: 0.0) + decayWeight

                    if (expectedEl != actualEl) {
                        wrongCountByElement[expectedEl] = (wrongCountByElement[expectedEl] ?: 0) + 1
                        weightedErrorByElement[expectedEl] =
                            (weightedErrorByElement[expectedEl] ?: 0.0) + decayWeight
                        val pair = expectedEl to actualEl
                        confusionCounts[pair] = (confusionCounts[pair] ?: 0) + 1
                    }
                }
            }

            val stats = LinkedHashMap<HapticElement, ElementWeakness>(HapticElement.ALL.size)
            for (element in HapticElement.ALL) {
                val totalCount = totalCountByElement[element] ?: 0
                val wrongCount = wrongCountByElement[element] ?: 0
                val weightedTotal = weightedTotalByElement[element] ?: 0.0
                val weightedErrors = weightedErrorByElement[element] ?: 0.0

                val score = if (totalCount == 0 || weightedTotal <= 0.0) {
                    0.0
                } else {
                    ((weightedErrors + LAPLACE_ALPHA) /
                        (weightedTotal + LAPLACE_ALPHA + LAPLACE_BETA))
                        .coerceIn(0.0, 1.0)
                }

                val topConfusion = confusionCounts.entries
                    .asSequence()
                    .filter { it.key.first == element }
                    .sortedWith(
                        compareByDescending<Map.Entry<Pair<HapticElement, HapticElement>, Int>> { it.value }
                            .thenBy { it.key.second.sortOrder }
                    )
                    .firstOrNull()

                stats[element] = ElementWeakness(
                    element = element,
                    weaknessScore = score,
                    wrongCount = wrongCount,
                    totalCount = totalCount,
                    mostConfusedWith = topConfusion?.key?.second,
                    mostConfusedCount = topConfusion?.value ?: 0
                )
            }

            val fieldConfusions = HapticField.entries.associateWith { field ->
                confusionCounts.entries
                    .asSequence()
                    .filter { it.key.first.field == field }
                    .sortedWith(
                        compareByDescending<Map.Entry<Pair<HapticElement, HapticElement>, Int>> { it.value }
                            .thenBy { it.key.first.sortOrder }
                            .thenBy { it.key.second.sortOrder }
                    )
                    .firstOrNull()
                    ?.let { best ->
                        FieldConfusionPair(
                            field = field,
                            expected = best.key.first,
                            actual = best.key.second,
                            count = best.value
                        )
                    }
            }

            return WeaknessModel(
                participant = normalizedParticipant,
                totalTrials = n,
                elementStats = stats,
                mostConfusedPairsByField = fieldConfusions
            )
        }

        private fun hasAnsweredTrial(record: QuizRecord): Boolean =
            record.trialNumber >= 1
    }
}
