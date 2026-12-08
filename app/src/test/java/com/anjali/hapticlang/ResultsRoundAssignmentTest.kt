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
import com.anjali.hapticlang.domain.quiz.SelectionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-Kotlin unit tests verifying round assignment rules in ResultsAnalyzer:
 * - Only each participant's first PRE round and latest POST round are counted
 * - Two PRE rounds and no POST round shows no POST
 * - PRACTICE rounds are ignored
 * - Extra PRE and earlier POST rounds are ignored and counted
 * - Participants with only PRE are excluded from PRE-vs-POST comparisons
 * - Empty data does not crash
 */
class ResultsRoundAssignmentTest {

    private val msgA = HapticMessage(Urgency.LOW, Direction.LEFT, Distance.FAR, Confirm.NONE)
    private val msgWrong = HapticMessage(Urgency.HIGH, Direction.RIGHT, Distance.NEAR, Confirm.ACTION_REQUIRED)

    private fun makeRound(
        participant: String,
        roundType: QuizRoundType,
        seed: Long,
        startTimestampMs: Long,
        trialCount: Int = 5,
        correctCount: Int,
        roundId: String = "r_${participant}_${roundType.name}_$seed",
        selectionMode: SelectionMode = SelectionMode.RANDOM
    ): List<QuizRecord> = (1..trialCount).map { trialNumber ->
        val actual = if (trialNumber <= correctCount) msgA else msgWrong
        QuizRecord(
            participant = participant,
            timestampMs = startTimestampMs + trialNumber,
            roundType = roundType,
            trialCount = trialCount,
            feedbackShown = roundType != QuizRoundType.PRE,
            seed = seed,
            trialNumber = trialNumber,
            expected = msgA,
            actual = actual,
            urgencyCorrect = msgA.urgency == actual.urgency,
            directionCorrect = msgA.direction == actual.direction,
            distanceCorrect = msgA.distance == actual.distance,
            confirmCorrect = msgA.confirm == actual.confirm,
            fullCorrect = msgA == actual,
            replaysUsed = 0,
            environment = Environment.QUIET,
            tier = CapabilityTier.AMPLITUDE,
            forceFullStrength = false,
            deviceModel = "Pixel 8",
            holding = HoldingType.HAND,
            caseState = CaseState.ON,
            profile = UserProfile(),
            id = "${roundId}_t$trialNumber",
            selectionMode = selectionMode
        )
    }

    @Test
    fun twoPreRoundsAndNoPost_showsNoPostAndUsesFirstPre() {
        val pre1 = makeRound("P1", QuizRoundType.PRE, seed = 10L, startTimestampMs = 1_000L, trialCount = 5, correctCount = 1) // 20%
        val pre2 = makeRound("P1", QuizRoundType.PRE, seed = 20L, startTimestampMs = 2_000L, trialCount = 5, correctCount = 5) // 100% (extra PRE)

        val res = ResultsAnalyzer.analyze(pre1 + pre2)

        assertEquals(1, res.totalParticipants)
        assertEquals(5, res.totalTrials)
        assertEquals(0, res.pairedParticipantCount)
        assertEquals(1, res.extraRoundsIgnoredCount)

        assertEquals(0.20, res.preSummary.fullMessage.accuracy, 1e-6)
        assertEquals(0, res.postSummary.trialCount)
        assertEquals(0, res.pairedPostSummary.trialCount)

        val row = res.participantRows.single()
        assertEquals(0.20, row.preFullAccuracy!!, 1e-6)
        assertNull(row.postFullAccuracy)
        assertEquals(5, row.trialCount)
    }

    @Test
    fun firstPreAndLatestPostUsed_extraRoundsIgnoredAndCounted() {
        val pre1 = makeRound("P1", QuizRoundType.PRE, seed = 1L, startTimestampMs = 1_000L, trialCount = 5, correctCount = 1) // 20% <- kept
        val pre2 = makeRound("P1", QuizRoundType.PRE, seed = 2L, startTimestampMs = 2_000L, trialCount = 5, correctCount = 5) // 100% <- ignored
        val practice = makeRound("P1", QuizRoundType.PRACTICE, seed = 3L, startTimestampMs = 3_000L, trialCount = 5, correctCount = 5, selectionMode = SelectionMode.ADAPTIVE)
        val post1 = makeRound("P1", QuizRoundType.POST, seed = 4L, startTimestampMs = 4_000L, trialCount = 5, correctCount = 2) // 40% <- ignored
        val post2 = makeRound("P1", QuizRoundType.POST, seed = 5L, startTimestampMs = 5_000L, trialCount = 5, correctCount = 4) // 80% <- kept

        val res = ResultsAnalyzer.analyze(pre1 + pre2 + practice + post1 + post2)

        assertEquals(1, res.totalParticipants)
        assertEquals(10, res.totalTrials)
        assertEquals(1, res.pairedParticipantCount)
        assertEquals(2, res.extraRoundsIgnoredCount)

        assertEquals(0.20, res.preSummary.fullMessage.accuracy, 1e-6)
        assertEquals(0.80, res.postSummary.fullMessage.accuracy, 1e-6)
        assertEquals(0.20, res.pairedPreSummary.fullMessage.accuracy, 1e-6)
        assertEquals(0.80, res.pairedPostSummary.fullMessage.accuracy, 1e-6)

        val row = res.participantRows.single()
        assertEquals(0.20, row.preFullAccuracy!!, 1e-6)
        assertEquals(0.80, row.postFullAccuracy!!, 1e-6)
        assertEquals(10, row.trialCount)
    }

    @Test
    fun practiceRoundsAreCompletelyIgnored() {
        val p1Pre = makeRound("P1", QuizRoundType.PRE, seed = 1L, startTimestampMs = 1_000L, trialCount = 5, correctCount = 2)
        val p1Practice = makeRound("P1", QuizRoundType.PRACTICE, seed = 2L, startTimestampMs = 2_000L, trialCount = 5, correctCount = 5, selectionMode = SelectionMode.ADAPTIVE)
        val p2Practice = makeRound("P2", QuizRoundType.PRACTICE, seed = 3L, startTimestampMs = 3_000L, trialCount = 5, correctCount = 5, selectionMode = SelectionMode.ADAPTIVE)

        val res = ResultsAnalyzer.analyze(p1Pre + p1Practice + p2Practice)

        assertEquals(listOf("P1"), res.participantOptions)
        assertEquals(1, res.totalParticipants)
        assertEquals(5, res.totalTrials)
        assertEquals(0, res.extraRoundsIgnoredCount)
        assertEquals(0, res.pairedParticipantCount)
        assertEquals(0, res.postSummary.trialCount)
    }

    @Test
    fun preOnlyParticipantsAreExcludedFromComparison() {
        // P1 has PRE (20%) and POST (80%); P2 has PRE only (100%)
        val p1Pre = makeRound("P1", QuizRoundType.PRE, seed = 1L, startTimestampMs = 1_000L, trialCount = 5, correctCount = 1)
        val p1Post = makeRound("P1", QuizRoundType.POST, seed = 2L, startTimestampMs = 2_000L, trialCount = 5, correctCount = 4)
        val p2Pre = makeRound("P2", QuizRoundType.PRE, seed = 3L, startTimestampMs = 3_000L, trialCount = 5, correctCount = 5)

        val res = ResultsAnalyzer.analyze(p1Pre + p1Post + p2Pre)

        assertEquals(2, res.totalParticipants)
        assertEquals(1, res.pairedParticipantCount)
        assertEquals(15, res.totalTrials)

        // Comparison summaries exclude P2 (PRE-only), so PRE is P1's 20% and POST is P1's 80% (+60 pts).
        assertEquals(0.20, res.preSummary.fullMessage.accuracy, 1e-6)
        assertEquals(0.80, res.postSummary.fullMessage.accuracy, 1e-6)
        assertEquals(60.0, ResultsAnalyzer.deltaPercentPoints(res.preSummary.fullMessage, res.postSummary.fullMessage)!!, 1e-6)

        // Participant rows still retain P2 with PRE-only and null POST.
        val p2Row = res.participantRows.first { it.participant == "P2" }
        assertEquals(1.0, p2Row.preFullAccuracy!!, 1e-6)
        assertNull(p2Row.postFullAccuracy)
    }

    @Test
    fun postOnlyParticipantIsExcludedFromPairedPostSummary() {
        val p1Pre = makeRound("P1", QuizRoundType.PRE, seed = 1L, startTimestampMs = 1_000L, trialCount = 5, correctCount = 1)
        val p2Post = makeRound("P2", QuizRoundType.POST, seed = 2L, startTimestampMs = 2_000L, trialCount = 5, correctCount = 5)

        val res = ResultsAnalyzer.analyze(p1Pre + p2Post)

        assertEquals(0, res.pairedParticipantCount)
        assertEquals(0, res.pairedPostSummary.trialCount)
        assertEquals(0, res.postSummary.trialCount)
    }

    @Test
    fun emptyData_doesNotCrash() {
        val res = ResultsAnalyzer.analyze(emptyList())

        assertEquals(0, res.totalParticipants)
        assertEquals(0, res.totalTrials)
        assertEquals(0, res.pairedParticipantCount)
        assertEquals(0, res.extraRoundsIgnoredCount)
        assertTrue(res.participantRows.isEmpty())
        assertEquals(0, res.preSummary.trialCount)
        assertEquals(0, res.postSummary.trialCount)
        assertEquals(0, res.pairedPostSummary.trialCount)
    }
}
