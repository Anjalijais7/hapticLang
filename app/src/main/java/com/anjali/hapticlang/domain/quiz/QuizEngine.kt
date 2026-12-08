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
    const val MIN_ADAPTIVE_TRIALS = 5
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
     * Generates [count] unique messages for PRACTICE rounds using spaced-repetition weakness
     * weights (1 + 4 * normalized weakness sum) via weighted random sampling without replacement.
     * Guarantees at least half of the trials contain one of the user's top-3 weakest elements
     * when at least 3 weak elements exist. Falls back to balanced random generation when fewer
     * than [MIN_ADAPTIVE_TRIALS] trials exist for the participant.
     */
    fun generateAdaptiveTrials(
        seed: Long = System.nanoTime(),
        count: Int = DEFAULT_TRIAL_COUNT,
        weaknessModel: WeaknessModel
    ): List<HapticMessage> {
        require(count in 1..72) {
            "count must be between 1 and 72, got $count"
        }
        if (weaknessModel.totalTrials < MIN_ADAPTIVE_TRIALS) {
            return if (count in ALLOWED_TRIAL_COUNTS) {
                generateTrials(trialCount = count, seed = seed)
            } else {
                HapticMessage.allMessages().shuffled(Random(seed)).take(count)
            }
        }

        val random = Random(seed)
        val allMessages = HapticMessage.allMessages()
        val weightsByMessage = allMessages.associateWith { message ->
            val normalized = (weaknessModel.messageWeaknessSum(message) / 4.0).coerceIn(0.0, 1.0)
            1.0 + 4.0 * normalized
        }

        val remaining = allMessages.toMutableList()
        val selected = ArrayList<HapticMessage>(count)
        repeat(count) {
            selected.add(drawWeightedWithoutReplacement(remaining, weightsByMessage, random))
        }

        val topWeakSet = weaknessModel.topWeakElements(limit = 3).map { it.element }.toSet()
        if (topWeakSet.size >= 3) {
            val minRequired = (count + 1) / 2
            val currentWeakCount = selected.count { msg ->
                HapticElement.elementsOf(msg).any { it in topWeakSet }
            }
            if (currentWeakCount < minRequired) {
                val needed = minRequired - currentWeakCount
                val replaceableIndices = selected.indices
                    .filter { idx -> HapticElement.elementsOf(selected[idx]).none { it in topWeakSet } }
                    .shuffled(random)
                val weakCandidates = allMessages
                    .filter { msg ->
                        msg !in selected && HapticElement.elementsOf(msg).any { it in topWeakSet }
                    }
                    .toMutableList()

                val replacements = minOf(needed, replaceableIndices.size, weakCandidates.size)
                for (i in 0 until replacements) {
                    val pickedWeak = drawWeightedWithoutReplacement(weakCandidates, weightsByMessage, random)
                    selected[replaceableIndices[i]] = pickedWeak
                }
            }
        }

        return selected
    }

    private fun drawWeightedWithoutReplacement(
        pool: MutableList<HapticMessage>,
        weights: Map<HapticMessage, Double>,
        random: Random
    ): HapticMessage {
        val totalWeight = pool.sumOf { (weights[it] ?: 1.0).coerceAtLeast(0.0) }
        if (totalWeight <= 0.0) {
            return pool.removeAt(random.nextInt(pool.size))
        }
        val threshold = random.nextDouble() * totalWeight
        var cumulative = 0.0
        for (i in pool.indices) {
            cumulative += (weights[pool[i]] ?: 1.0).coerceAtLeast(0.0)
            if (cumulative >= threshold) {
                return pool.removeAt(i)
            }
        }
        return pool.removeAt(pool.lastIndex)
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
