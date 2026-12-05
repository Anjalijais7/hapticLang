package com.anjali.hapticlang.domain.quiz

import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.HapticMessage
import com.anjali.hapticlang.domain.model.Urgency
import kotlin.random.Random

/**
 * Generates 5 or 10 randomised quiz trials without replacement, balanced per protocol:
 * - 10 trials: directions 2-3x, urgencies 3-4x, distances 3-4x, confirm 5 and 5.
 * - 5 trials: every direction, urgency, distance, and confirm value appears at least once,
 *   with remaining slots filled randomly.
 */
object QuizEngine {

    const val DEFAULT_TRIAL_COUNT = 5
    val ALLOWED_TRIAL_COUNTS = listOf(5, 10)

    fun effectiveFeedbackEnabled(roundType: QuizRoundType, requestedFeedback: Boolean): Boolean =
        if (roundType == QuizRoundType.PRE) false else requestedFeedback

    fun generateTrials(
        trialCount: Int = 10,
        seed: Long = System.nanoTime()
    ): List<HapticMessage> {
        require(trialCount in ALLOWED_TRIAL_COUNTS) {
            "trialCount must be 5 or 10, got $trialCount"
        }
        val random = Random(seed)

        return if (trialCount == 10) {
            generateBalancedTen(random)
        } else {
            generateBalancedFive(random)
        }
    }

    /**
     * Generates a fresh (seed, trials) pair guaranteed not to match any forbidden sequence
     * (e.g., a participant's prior PRE-training sequence when starting POST-training).
     */
    fun generateDistinctTrials(
        trialCount: Int,
        initialSeed: Long = System.nanoTime(),
        forbiddenSequences: Set<List<HapticMessage>> = emptySet()
    ): Pair<Long, List<HapticMessage>> {
        var candidateSeed = initialSeed
        while (true) {
            val candidate = generateTrials(trialCount = trialCount, seed = candidateSeed)
            if (candidate !in forbiddenSequences) {
                return candidateSeed to candidate
            }
            candidateSeed += 1L
        }
    }

    private fun generateBalancedTen(random: Random): List<HapticMessage> {
        val directions = buildBalancedPool(
            values = Direction.entries,
            counts = listOf(3, 3, 2, 2),
            random = random
        )

        while (true) {
            val urgencies = buildBalancedPool(Urgency.entries, listOf(4, 3, 3), random)
            val distances = buildBalancedPool(Distance.entries, listOf(4, 3, 3), random)
            val confirms = buildBalancedPool(Confirm.entries, listOf(5, 5), random)

            val candidate = List(10) { i ->
                HapticMessage(urgencies[i], directions[i], distances[i], confirms[i])
            }
            if (candidate.toSet().size == 10) return candidate
        }
    }

    private fun generateBalancedFive(random: Random): List<HapticMessage> {
        while (true) {
            val directions = fillRemainingRandomly(Direction.entries, targetSize = 5, random)
            val urgencies = fillRemainingRandomly(Urgency.entries, targetSize = 5, random)
            val distances = fillRemainingRandomly(Distance.entries, targetSize = 5, random)
            val confirms = fillRemainingRandomly(Confirm.entries, targetSize = 5, random)

            val candidate = List(5) { i ->
                HapticMessage(urgencies[i], directions[i], distances[i], confirms[i])
            }
            if (candidate.toSet().size == 5) return candidate
        }
    }

    private fun <T> fillRemainingRandomly(
        requiredValues: List<T>,
        targetSize: Int,
        random: Random
    ): List<T> {
        val pool = ArrayList<T>(targetSize)
        pool.addAll(requiredValues)
        while (pool.size < targetSize) {
            pool.add(requiredValues[random.nextInt(requiredValues.size)])
        }
        pool.shuffle(random)
        return pool
    }

    private fun <T> buildBalancedPool(
        values: List<T>,
        counts: List<Int>,
        random: Random
    ): List<T> {
        val shuffledValues = values.shuffled(random)
        val pool = ArrayList<T>(counts.sum())
        shuffledValues.forEachIndexed { index, value ->
            repeat(counts[index]) {
                pool.add(value)
            }
        }
        pool.shuffle(random)
        return pool
    }
}
