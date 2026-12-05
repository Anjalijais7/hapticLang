package com.anjali.hapticlang

import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.HapticMessage
import com.anjali.hapticlang.domain.model.Urgency
import com.anjali.hapticlang.domain.quiz.QuizEngine
import com.anjali.hapticlang.domain.quiz.Scoring
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Verifies per-field accuracy, full-message accuracy, chance floors,
 * chance-corrected scores, and confusion matrices including all-correct/all-wrong.
 */
class ScoringTest {

    @Test
    fun allCorrect_givesAccuracyOneAndChanceCorrectedOne() {
        val trials = QuizEngine.generateTrials(seed = 1L).map { it to it }
        val summary = Scoring.score(trials)

        assertEquals(10, summary.trialCount)
        assertEquals(1.0, summary.urgency.accuracy, 1e-6)
        assertEquals(1.0, summary.direction.accuracy, 1e-6)
        assertEquals(1.0, summary.distance.accuracy, 1e-6)
        assertEquals(1.0, summary.confirm.accuracy, 1e-6)
        assertEquals(1.0, summary.fullMessage.accuracy, 1e-6)

        assertEquals(1.0, summary.urgency.chanceCorrected, 1e-6)
        assertEquals(1.0, summary.direction.chanceCorrected, 1e-6)
        assertEquals(1.0, summary.distance.chanceCorrected, 1e-6)
        assertEquals(1.0, summary.confirm.chanceCorrected, 1e-6)
        assertEquals(1.0, summary.fullMessage.chanceCorrected, 1e-6)
    }

    @Test
    fun allWrong_givesAccuracyZeroAndExpectedNegativeChanceCorrected() {
        val wrongUrgency = mapOf(
            Urgency.LOW to Urgency.MEDIUM,
            Urgency.MEDIUM to Urgency.HIGH,
            Urgency.HIGH to Urgency.LOW
        )
        val wrongDirection = mapOf(
            Direction.LEFT to Direction.RIGHT,
            Direction.RIGHT to Direction.STRAIGHT,
            Direction.STRAIGHT to Direction.TURN_AROUND,
            Direction.TURN_AROUND to Direction.LEFT
        )
        val wrongDistance = mapOf(
            Distance.FAR to Distance.MID,
            Distance.MID to Distance.NEAR,
            Distance.NEAR to Distance.FAR
        )
        val wrongConfirm = mapOf(
            Confirm.NONE to Confirm.ACTION_REQUIRED,
            Confirm.ACTION_REQUIRED to Confirm.NONE
        )

        val trials = QuizEngine.generateTrials(seed = 7L).map { exp ->
            val act = HapticMessage(
                urgency = wrongUrgency.getValue(exp.urgency),
                direction = wrongDirection.getValue(exp.direction),
                distance = wrongDistance.getValue(exp.distance),
                confirm = wrongConfirm.getValue(exp.confirm)
            )
            exp to act
        }

        val summary = Scoring.score(trials)
        assertEquals(0.0, summary.urgency.accuracy, 1e-6)
        assertEquals(0.0, summary.direction.accuracy, 1e-6)
        assertEquals(0.0, summary.distance.accuracy, 1e-6)
        assertEquals(0.0, summary.confirm.accuracy, 1e-6)
        assertEquals(0.0, summary.fullMessage.accuracy, 1e-6)

        assertEquals(-0.5, summary.urgency.chanceCorrected, 1e-6)
        assertEquals(-1.0 / 3.0, summary.direction.chanceCorrected, 1e-6)
        assertEquals(-0.5, summary.distance.chanceCorrected, 1e-6)
        assertEquals(-1.0, summary.confirm.chanceCorrected, 1e-6)
        assertEquals(-1.0 / 71.0, summary.fullMessage.chanceCorrected, 1e-6)
    }

    @Test
    fun mixedResults_verifyChanceFloorsAndConfusionMatrix() {
        val m1 = HapticMessage(Urgency.LOW, Direction.LEFT, Distance.FAR, Confirm.NONE)
        val m2 = HapticMessage(Urgency.HIGH, Direction.RIGHT, Distance.NEAR, Confirm.ACTION_REQUIRED)

        val trials = listOf(
            m1 to m1, // all 4 + full correct
            m1 to m1.copy(direction = Direction.STRAIGHT), // LEFT confused as STRAIGHT
            m2 to m2.copy(urgency = Urgency.MEDIUM, confirm = Confirm.NONE), // HIGH->MEDIUM, ACTION->NONE
            m2 to m2 // all 4 + full correct
        )

        val summary = Scoring.score(trials)

        // Chance floors
        assertEquals(1.0 / 3.0, summary.urgency.chanceFloor, 1e-6)
        assertEquals(0.25, summary.direction.chanceFloor, 1e-6)
        assertEquals(1.0 / 3.0, summary.distance.chanceFloor, 1e-6)
        assertEquals(0.5, summary.confirm.chanceFloor, 1e-6)
        assertEquals(1.0 / 72.0, summary.fullMessage.chanceFloor, 1e-6)

        // Accuracies: urgency 3/4, direction 3/4, distance 4/4, confirm 3/4, full 2/4
        assertEquals(0.75, summary.urgency.accuracy, 1e-6)
        assertEquals(0.75, summary.direction.accuracy, 1e-6)
        assertEquals(1.0, summary.distance.accuracy, 1e-6)
        assertEquals(0.75, summary.confirm.accuracy, 1e-6)
        assertEquals(0.5, summary.fullMessage.accuracy, 1e-6)

        // Chance-corrected: (0.75 - 0.25) / 0.75 = 2/3 for direction
        assertEquals(2.0 / 3.0, summary.direction.chanceCorrected, 1e-6)
        assertEquals(0.5, summary.confirm.chanceCorrected, 1e-6)

        // Confusion matrix counts
        assertEquals(1, summary.directionConfusion.count(Direction.LEFT, Direction.LEFT))
        assertEquals(1, summary.directionConfusion.count(Direction.LEFT, Direction.STRAIGHT))
        assertEquals(2, summary.directionConfusion.count(Direction.RIGHT, Direction.RIGHT))
        assertEquals(1, summary.urgencyConfusion.count(Urgency.HIGH, Urgency.MEDIUM))
        assertEquals(1, summary.confirmConfusion.count(Confirm.ACTION_REQUIRED, Confirm.NONE))
    }

    @Test
    fun emptyTrials_returnsZeroWithoutNaN() {
        val summary = Scoring.score(emptyList())
        assertEquals(0, summary.trialCount)
        assertEquals(0.0, summary.direction.accuracy, 1e-6)
        assertEquals(0.0, summary.direction.chanceCorrected, 1e-6)
    }
}
