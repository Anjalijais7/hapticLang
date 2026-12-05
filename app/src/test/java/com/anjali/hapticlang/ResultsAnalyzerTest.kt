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
import com.anjali.hapticlang.domain.quiz.HoldingType
import com.anjali.hapticlang.domain.quiz.QuizRecord
import com.anjali.hapticlang.domain.quiz.QuizRoundType
import com.anjali.hapticlang.domain.quiz.ResultsAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-Kotlin unit tests for ResultsAnalyzer: PRACTICE filtering, PRE/POST deltas,
 * 80% target check, confusion highlight, participant table, and empty states.
 */
class ResultsAnalyzerTest {

    private fun record(
        participant: String,
        roundType: QuizRoundType,
        expected: HapticMessage,
        actual: HapticMessage,
        deviceModel: String = "Pixel 8",
        feedbackShown: Boolean = false
    ) = QuizRecord(
        participant = participant,
        timestampMs = 1L,
        roundType = roundType,
        trialCount = 5,
        feedbackShown = feedbackShown,
        seed = 1L,
        trialNumber = 1,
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
        deviceModel = deviceModel,
        holding = HoldingType.HAND,
        caseState = CaseState.ON,
        profile = UserProfile()
    )

    @Test
    fun practiceRounds_areCompletelyIgnoredAndEmptyStateIsSafe() {
        val m = HapticMessage(Urgency.LOW, Direction.LEFT, Distance.FAR, Confirm.NONE)
        val onlyPractice = listOf(record("P1", QuizRoundType.PRACTICE, m, m, feedbackShown = true))

        val res = ResultsAnalyzer.analyze(onlyPractice)
        assertEquals(0, res.totalParticipants)
        assertEquals(0, res.totalTrials)
        assertEquals(0, res.preSummary.trialCount)
        assertEquals(0, res.postSummary.trialCount)
        assertTrue(res.participantOptions.isEmpty())
        assertTrue(res.participantRows.isEmpty())
        assertFalse(res.anyPostFeedbackShown)
        assertNull(ResultsAnalyzer.deltaPercentPoints(res.preSummary.direction, res.postSummary.direction))
    }

    @Test
    fun preVsPost_participantTableTargetsAndConfusionHighlight() {
        val leftMsg = HapticMessage(Urgency.LOW, Direction.LEFT, Distance.FAR, Confirm.NONE)
        val rightMsg = HapticMessage(Urgency.HIGH, Direction.RIGHT, Distance.NEAR, Confirm.ACTION_REQUIRED)

        val records = listOf(
            // P1 PRE: 3 trials, Left mistaken for Straight twice
            record("P1", QuizRoundType.PRE, leftMsg, leftMsg.copy(direction = Direction.STRAIGHT), deviceModel = "PhoneA"),
            record("P1", QuizRoundType.PRE, leftMsg, leftMsg.copy(direction = Direction.STRAIGHT), deviceModel = "PhoneA"),
            record("P1", QuizRoundType.PRE, rightMsg, rightMsg, deviceModel = "PhoneA"),
            // P1 POST: 5 trials, 4/5 direction (80%), feedbackShown = true
            record("P1", QuizRoundType.POST, leftMsg, leftMsg, deviceModel = "PhoneA", feedbackShown = true),
            record("P1", QuizRoundType.POST, leftMsg, leftMsg, deviceModel = "PhoneA", feedbackShown = true),
            record("P1", QuizRoundType.POST, leftMsg, leftMsg, deviceModel = "PhoneA", feedbackShown = true),
            record("P1", QuizRoundType.POST, rightMsg, rightMsg, deviceModel = "PhoneA", feedbackShown = true),
            record("P1", QuizRoundType.POST, leftMsg, leftMsg.copy(direction = Direction.STRAIGHT), deviceModel = "PhoneA", feedbackShown = true),
            // P2 PRE only on PhoneB
            record("P2", QuizRoundType.PRE, rightMsg, rightMsg, deviceModel = "PhoneB"),
            // PRACTICE round should be ignored
            record("P3", QuizRoundType.PRACTICE, leftMsg, rightMsg, deviceModel = "PhoneC")
        )

        val allRes = ResultsAnalyzer.analyze(records)
        assertEquals(listOf("P1", "P2"), allRes.participantOptions)
        assertEquals(listOf("PhoneA", "PhoneB"), allRes.deviceModelOptions)
        assertEquals(2, allRes.totalParticipants)
        assertEquals(9, allRes.totalTrials)
        assertTrue(allRes.anyPostFeedbackShown)

        // P1 only filter
        val p1Res = ResultsAnalyzer.analyze(records, participant = "P1")
        assertEquals(1, p1Res.totalParticipants)
        assertEquals(8, p1Res.totalTrials)
        assertEquals(1.0 / 3.0, p1Res.preSummary.direction.accuracy, 1e-6)
        assertEquals(0.80, p1Res.postSummary.direction.accuracy, 1e-6)
        assertTrue(ResultsAnalyzer.reachesTarget(p1Res.postSummary.direction))
        assertEquals(
            (0.80 - 1.0 / 3.0) * 100.0,
            ResultsAnalyzer.deltaPercentPoints(p1Res.preSummary.direction, p1Res.postSummary.direction)!!,
            1e-6
        )

        // Most confused direction: Left -> Straight (3 times across P1 PRE+POST)
        val sentence = ResultsAnalyzer.formatMostConfusedSentence(p1Res.combinedSummary.directionConfusion) {
            when (it) {
                Direction.LEFT -> "Left"
                Direction.RIGHT -> "Right"
                Direction.STRAIGHT -> "Straight"
                Direction.TURN_AROUND -> "Turn"
            }
        }
        assertEquals("Left was most often mistaken for Straight (3 times).", sentence)

        // Per-participant rows
        assertEquals(2, allRes.participantRows.size)
        val p2Row = allRes.participantRows.first { it.participant == "P2" }
        assertEquals(1.0, p2Row.preFullAccuracy!!, 1e-6)
        assertNull(p2Row.postFullAccuracy)
        assertEquals(1, p2Row.trialCount)
    }
}
