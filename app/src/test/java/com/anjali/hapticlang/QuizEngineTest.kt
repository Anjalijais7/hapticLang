package com.anjali.hapticlang

import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.Urgency
import com.anjali.hapticlang.domain.quiz.QuizEngine
import com.anjali.hapticlang.domain.quiz.QuizRoundType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies QuizEngine produces balanced, non-repeating sequences for 5 and 10 trials,
 * deterministic seed behaviour, PRE/POST distinctness, and PRE feedback enforcement.
 */
class QuizEngineTest {

    @Test
    fun generateTrials_tenTrials_balancedAndUniqueAcrossSeeds() {
        for (seed in 0L until 200L) {
            val trials = QuizEngine.generateTrials(trialCount = 10, seed = seed)
            assertEquals(10, trials.size)
            assertEquals("Seed $seed produced duplicate trials", 10, trials.toSet().size)

            val directionCounts = Direction.entries.associateWith { d ->
                trials.count { it.direction == d }
            }
            assertTrue(
                "Unbalanced directions for seed $seed: $directionCounts",
                directionCounts.values.all { it in 2..3 }
            )

            val urgencyCounts = Urgency.entries.associateWith { u ->
                trials.count { it.urgency == u }
            }
            assertTrue(
                "Unbalanced urgencies for seed $seed: $urgencyCounts",
                urgencyCounts.values.all { it in 3..4 }
            )

            val distanceCounts = Distance.entries.associateWith { dist ->
                trials.count { it.distance == dist }
            }
            assertTrue(
                "Unbalanced distances for seed $seed: $distanceCounts",
                distanceCounts.values.all { it in 3..4 }
            )

            assertEquals(5, trials.count { it.confirm == Confirm.NONE })
            assertEquals(5, trials.count { it.confirm == Confirm.ACTION_REQUIRED })
        }
    }

    @Test
    fun generateTrials_fiveTrials_allElementsPresentAndUniqueAcrossSeeds() {
        for (seed in 0L until 200L) {
            val trials = QuizEngine.generateTrials(trialCount = 5, seed = seed)
            assertEquals(5, trials.size)
            assertEquals("Seed $seed produced duplicate trials", 5, trials.toSet().size)

            assertTrue(Direction.entries.all { d -> trials.any { it.direction == d } })
            assertTrue(Urgency.entries.all { u -> trials.any { it.urgency == u } })
            assertTrue(Distance.entries.all { dist -> trials.any { it.distance == dist } })
            assertTrue(Confirm.entries.all { c -> trials.any { it.confirm == c } })
        }
    }

    @Test
    fun seedDeterminism_sameSeedMatchesAndDifferentSeedsDiffer() {
        for (count in listOf(5, 10)) {
            assertEquals(
                QuizEngine.generateTrials(count, seed = 42L),
                QuizEngine.generateTrials(count, seed = 42L)
            )
            assertNotEquals(
                QuizEngine.generateTrials(count, seed = 42L),
                QuizEngine.generateTrials(count, seed = 43L)
            )
        }
    }

    @Test
    fun generateDistinctTrials_neverRepeatsForbiddenPreSequence() {
        val preTrials = QuizEngine.generateTrials(trialCount = 5, seed = 100L)
        val (postSeed, postTrials) = QuizEngine.generateDistinctTrials(
            trialCount = 5,
            initialSeed = 100L,
            forbiddenSequences = setOf(preTrials)
        )
        assertNotEquals(100L, postSeed)
        assertNotEquals(preTrials, postTrials)
    }

    @Test
    fun preRounds_alwaysHaveFeedbackFalse() {
        assertFalse(QuizEngine.effectiveFeedbackEnabled(QuizRoundType.PRE, requestedFeedback = true))
        assertFalse(QuizEngine.effectiveFeedbackEnabled(QuizRoundType.PRE, requestedFeedback = false))
        assertTrue(QuizEngine.effectiveFeedbackEnabled(QuizRoundType.PRACTICE, requestedFeedback = true))
        assertFalse(QuizEngine.effectiveFeedbackEnabled(QuizRoundType.PRACTICE, requestedFeedback = false))
        assertTrue(QuizEngine.effectiveFeedbackEnabled(QuizRoundType.POST, requestedFeedback = true))
        assertFalse(QuizEngine.effectiveFeedbackEnabled(QuizRoundType.POST, requestedFeedback = false))
    }
}
