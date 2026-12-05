package com.anjali.hapticlang.domain.quiz

import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.HapticMessage
import com.anjali.hapticlang.domain.model.Urgency

/**
 * Pure-Kotlin quiz scoring: per-field accuracy, full-message accuracy,
 * chance floors, chance-corrected scores, and per-field confusion matrices.
 */
object Scoring {

    const val CHANCE_DIRECTION = 1.0 / 4.0
    const val CHANCE_URGENCY = 1.0 / 3.0
    const val CHANCE_DISTANCE = 1.0 / 3.0
    const val CHANCE_CONFIRM = 1.0 / 2.0
    const val CHANCE_FULL_MESSAGE = 1.0 / 72.0

    fun scoreRecords(records: List<QuizRecord>): QuizSummary =
        score(records.map { it.expected to it.actual })

    fun score(trials: List<Pair<HapticMessage, HapticMessage>>): QuizSummary {
        val total = trials.size

        val urgCorrect = trials.count { (exp, act) -> exp.urgency == act.urgency }
        val dirCorrect = trials.count { (exp, act) -> exp.direction == act.direction }
        val distCorrect = trials.count { (exp, act) -> exp.distance == act.distance }
        val confCorrect = trials.count { (exp, act) -> exp.confirm == act.confirm }
        val fullCorrect = trials.count { (exp, act) -> exp == act }

        return QuizSummary(
            trialCount = total,
            urgency = fieldScore(urgCorrect, total, CHANCE_URGENCY),
            direction = fieldScore(dirCorrect, total, CHANCE_DIRECTION),
            distance = fieldScore(distCorrect, total, CHANCE_DISTANCE),
            confirm = fieldScore(confCorrect, total, CHANCE_CONFIRM),
            fullMessage = fieldScore(fullCorrect, total, CHANCE_FULL_MESSAGE),
            urgencyConfusion = buildMatrix(Urgency.entries, trials.map { it.first.urgency to it.second.urgency }),
            directionConfusion = buildMatrix(Direction.entries, trials.map { it.first.direction to it.second.direction }),
            distanceConfusion = buildMatrix(Distance.entries, trials.map { it.first.distance to it.second.distance }),
            confirmConfusion = buildMatrix(Confirm.entries, trials.map { it.first.confirm to it.second.confirm })
        )
    }

    fun fieldScore(correct: Int, total: Int, chanceFloor: Double): FieldScore {
        if (total == 0) {
            return FieldScore(
                correct = 0,
                total = 0,
                accuracy = 0.0,
                chanceFloor = chanceFloor,
                chanceCorrected = 0.0
            )
        }
        val accuracy = correct.toDouble() / total.toDouble()
        val chanceCorrected = (accuracy - chanceFloor) / (1.0 - chanceFloor)
        return FieldScore(
            correct = correct,
            total = total,
            accuracy = accuracy,
            chanceFloor = chanceFloor,
            chanceCorrected = chanceCorrected
        )
    }

    private fun <T : Enum<T>> buildMatrix(
        labels: List<T>,
        pairs: List<Pair<T, T>>
    ): ConfusionMatrix<T> {
        val size = labels.size
        val grid = Array(size) { IntArray(size) }
        for ((expected, actual) in pairs) {
            val r = labels.indexOf(expected)
            val c = labels.indexOf(actual)
            if (r >= 0 && c >= 0) {
                grid[r][c]++
            }
        }
        return ConfusionMatrix(
            labels = labels,
            counts = grid.map { it.toList() }
        )
    }
}
