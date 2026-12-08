package com.anjali.hapticlang

import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.model.HapticMessage
import com.anjali.hapticlang.domain.model.Urgency
import com.anjali.hapticlang.domain.model.UserProfile
import com.anjali.hapticlang.domain.quiz.CaseState
import com.anjali.hapticlang.domain.quiz.HapticElement
import com.anjali.hapticlang.domain.quiz.HapticField
import com.anjali.hapticlang.domain.quiz.HoldingType
import com.anjali.hapticlang.domain.quiz.QuizRecord
import com.anjali.hapticlang.domain.quiz.QuizRoundType
import com.anjali.hapticlang.domain.quiz.ResultsAnalyzer
import com.anjali.hapticlang.domain.quiz.SelectionMode
import com.anjali.hapticlang.domain.quiz.WeaknessModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Deterministic unit tests for WeaknessModel: empty/sparse safety, participant filtering,
 * all-round aggregation, Laplace smoothing, recency weighting, confusion pairs, and Results
 * continuing to ignore adaptive PRACTICE rounds.
 */
class WeaknessModelTest {

    private fun record(
        participant: String = "P1",
        timestampMs: Long = 1_000L,
        roundType: QuizRoundType = QuizRoundType.PRE,
        trialNumber: Int = 1,
        expected: HapticMessage,
        actual: HapticMessage,
        selectionMode: SelectionMode = SelectionMode.RANDOM
    ) = QuizRecord(
        participant = participant,
        timestampMs = timestampMs,
        roundType = roundType,
        trialCount = 10,
        feedbackShown = roundType != QuizRoundType.PRE,
        seed = 1L,
        trialNumber = trialNumber,
        expected = expected,
        actual = actual,
        urgencyCorrect = expected.urgency == actual.urgency,
        directionCorrect = expected.direction == actual.direction,
        distanceCorrect = expected.distance == actual.distance,
        confirmCorrect = expected.confirm == actual.confirm,
        fullCorrect = expected == actual,
        replaysUsed = 0,
        environment = Environment.QUIET,
        tier = CapabilityTier.AMPLITUDE,
        forceFullStrength = false,
        deviceModel = "Pixel 8",
        holding = HoldingType.HAND,
        caseState = CaseState.ON,
        profile = UserProfile(),
        selectionMode = selectionMode
    )

    @Test
    fun emptyRecords_doesNotCrashAndReturnsZeroScores() {
        val model = WeaknessModel.fromRecords("P1", emptyList())
        assertEquals(0, model.totalTrials)
        assertTrue(model.topWeakElements().isEmpty())
        for (element in HapticElement.ALL) {
            assertEquals(0.0, model.scoreOf(element), 1e-9)
        }
        for (field in HapticField.entries) {
            assertNull(model.mostConfusedPairsByField[field])
        }
    }

    @Test
    fun laplaceSmoothing_preventsExtremeScoresOnSingleTrial() {
        val expected = HapticMessage(Urgency.HIGH, Direction.LEFT, Distance.FAR, Confirm.ACTION_REQUIRED)
        val actual = HapticMessage(Urgency.HIGH, Direction.RIGHT, Distance.FAR, Confirm.ACTION_REQUIRED)

        val model = WeaknessModel.fromRecords(
            participant = "P1",
            records = listOf(record(expected = expected, actual = actual))
        )

        val leftScore = model.scoreOf(HapticElement.DirectionValue(Direction.LEFT))
        val highScore = model.scoreOf(HapticElement.UrgencyValue(Urgency.HIGH))

        assertTrue("Expected non-extreme score < 1.0 for 1 wrong trial, got $leftScore", leftScore in 0.5..0.85)
        assertTrue("Expected non-extreme score > 0.0 for 1 right trial, got $highScore", highScore in 0.15..0.5)
    }

    @Test
    fun recencyWeighting_recentMistakesProduceHigherWeaknessThanOldMistakes() {
        val leftMsg = HapticMessage(Urgency.MEDIUM, Direction.LEFT, Distance.MID, Confirm.NONE)
        val wrongLeft = leftMsg.copy(direction = Direction.STRAIGHT)
        val fillerMsg = HapticMessage(Urgency.LOW, Direction.RIGHT, Distance.NEAR, Confirm.ACTION_REQUIRED)

        // Old mistakes first (timestamps 1..5), then 25 recent correct trials (timestamps 6..30)
        val oldMistakesRecords = buildList {
            for (i in 1..5) {
                add(record(participant = "OldMistakes", timestampMs = i.toLong(), expected = leftMsg, actual = wrongLeft))
            }
            for (i in 6..30) {
                val msg = if (i <= 10) leftMsg else fillerMsg
                add(record(participant = "OldMistakes", timestampMs = i.toLong(), expected = msg, actual = msg))
            }
        }

        // 25 old correct trials first (timestamps 1..25), then 5 recent mistakes (timestamps 26..30)
        val recentMistakesRecords = buildList {
            for (i in 1..25) {
                val msg = if (i <= 5) leftMsg else fillerMsg
                add(record(participant = "RecentMistakes", timestampMs = i.toLong(), expected = msg, actual = msg))
            }
            for (i in 26..30) {
                add(record(participant = "RecentMistakes", timestampMs = i.toLong(), expected = leftMsg, actual = wrongLeft))
            }
        }

        val allRecords = oldMistakesRecords + recentMistakesRecords
        val oldModel = WeaknessModel.fromRecords("OldMistakes", allRecords)
        val recentModel = WeaknessModel.fromRecords("RecentMistakes", allRecords)

        val leftElement = HapticElement.DirectionValue(Direction.LEFT)
        val oldScore = oldModel.scoreOf(leftElement)
        val recentScore = recentModel.scoreOf(leftElement)

        assertEquals(5, oldModel.elementStats.getValue(leftElement).wrongCount)
        assertEquals(5, recentModel.elementStats.getValue(leftElement).wrongCount)
        assertTrue(
            "Recent mistakes ($recentScore) should have higher weakness score than old mistakes ($oldScore)",
            recentScore > oldScore
        )
    }

    @Test
    fun filtersByParticipant_includesAllRoundTypes_andTracksConfusionPairs() {
        val leftMsg = HapticMessage(Urgency.HIGH, Direction.LEFT, Distance.FAR, Confirm.NONE)
        val otherParticipantMsg = HapticMessage(Urgency.LOW, Direction.TURN_AROUND, Distance.NEAR, Confirm.ACTION_REQUIRED)

        val records = listOf(
            // PRE: Left -> Straight (x2)
            record(participant = "P1", timestampMs = 1L, roundType = QuizRoundType.PRE, expected = leftMsg, actual = leftMsg.copy(direction = Direction.STRAIGHT)),
            record(participant = "P1", timestampMs = 2L, roundType = QuizRoundType.PRE, expected = leftMsg, actual = leftMsg.copy(direction = Direction.STRAIGHT)),
            // PRACTICE: Left -> Straight (x1) and Left -> Right (x1)
            record(participant = "P1", timestampMs = 3L, roundType = QuizRoundType.PRACTICE, expected = leftMsg, actual = leftMsg.copy(direction = Direction.STRAIGHT), selectionMode = SelectionMode.ADAPTIVE),
            record(participant = "P1", timestampMs = 4L, roundType = QuizRoundType.PRACTICE, expected = leftMsg, actual = leftMsg.copy(direction = Direction.RIGHT), selectionMode = SelectionMode.ADAPTIVE),
            // POST: High -> Low (x2), Far -> Near (x1)
            record(participant = "P1", timestampMs = 5L, roundType = QuizRoundType.POST, expected = leftMsg, actual = leftMsg.copy(urgency = Urgency.LOW)),
            record(participant = "P1", timestampMs = 6L, roundType = QuizRoundType.POST, expected = leftMsg, actual = leftMsg.copy(urgency = Urgency.LOW, distance = Distance.NEAR)),
            // Different participant P2 should be ignored for P1
            record(participant = "P2", timestampMs = 7L, roundType = QuizRoundType.PRE, expected = otherParticipantMsg, actual = leftMsg)
        )

        val model = WeaknessModel.fromRecords("P1", records)
        assertEquals(6, model.totalTrials)

        val leftStats = model.elementStats.getValue(HapticElement.DirectionValue(Direction.LEFT))
        assertEquals(4, leftStats.wrongCount)
        assertEquals(6, leftStats.totalCount)
        assertEquals(HapticElement.DirectionValue(Direction.STRAIGHT), leftStats.mostConfusedWith)
        assertEquals(3, leftStats.mostConfusedCount)

        val dirConfusion = model.mostConfusedPairsByField[HapticField.DIRECTION]!!
        assertEquals(HapticElement.DirectionValue(Direction.LEFT), dirConfusion.expected)
        assertEquals(HapticElement.DirectionValue(Direction.STRAIGHT), dirConfusion.actual)
        assertEquals(3, dirConfusion.count)

        val urgConfusion = model.mostConfusedPairsByField[HapticField.URGENCY]!!
        assertEquals(HapticElement.UrgencyValue(Urgency.HIGH), urgConfusion.expected)
        assertEquals(HapticElement.UrgencyValue(Urgency.LOW), urgConfusion.actual)
        assertEquals(2, urgConfusion.count)

        val top3 = model.topWeakElements(3)
        assertEquals(3, top3.size)
        assertEquals(HapticElement.DirectionValue(Direction.LEFT), top3[0].element)
        assertEquals(HapticElement.UrgencyValue(Urgency.HIGH), top3[1].element)
        assertEquals(HapticElement.DistanceValue(Distance.FAR), top3[2].element)
    }

    @Test
    fun resultsAnalyzer_stillIgnoresAdaptivePracticeRounds() {
        val m1 = HapticMessage(Urgency.HIGH, Direction.LEFT, Distance.FAR, Confirm.NONE)
        val m2 = HapticMessage(Urgency.LOW, Direction.RIGHT, Distance.NEAR, Confirm.ACTION_REQUIRED)

        val records = listOf(
            record(participant = "P1", timestampMs = 1L, roundType = QuizRoundType.PRE, expected = m1, actual = m1),
            record(participant = "P1", timestampMs = 2L, roundType = QuizRoundType.PRACTICE, expected = m1, actual = m2, selectionMode = SelectionMode.ADAPTIVE)
        )

        val results = ResultsAnalyzer.analyze(records)
        assertEquals(1, results.totalTrials)
        assertEquals(1.0, results.preSummary.fullMessage.accuracy, 1e-9)
        assertEquals(0, results.postSummary.trialCount)
    }
}
