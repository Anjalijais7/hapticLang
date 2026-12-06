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
import com.anjali.hapticlang.ui.results.ChartInsights
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartInsightsTest {

    private fun record(
        participant: String = "P01",
        roundType: QuizRoundType = QuizRoundType.PRE,
        expected: HapticMessage = HapticMessage(Urgency.LOW, Direction.LEFT, Distance.FAR, Confirm.NONE),
        actual: HapticMessage = expected
    ): QuizRecord {
        return QuizRecord(
            participant = participant,
            timestampMs = 1L,
            roundType = roundType,
            trialCount = 10,
            feedbackShown = false,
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
            deviceModel = "TestPhone",
            holding = HoldingType.HAND,
            caseState = CaseState.OFF,
            profile = UserProfile()
        )
    }

    @Test
    fun emptyResults_neverCrashAndDoNotClaimGains() {
        val empty = ResultsAnalyzer.analyze(emptyList())

        val overall = ChartInsights.overallRecognition(empty)
        val byField = ChartInsights.accuracyByField(empty)
        val perField = ChartInsights.perFieldAccuracy(empty)
        val byParticipant = ChartInsights.byParticipant(empty.participantRows)
        val mixedUp = ChartInsights.whatGotMixedUp(empty, fieldIndex = 1)
        val pairs = ChartInsights.mostConfusedPairs(empty)
        val participants = ChartInsights.participantsList(empty.participantRows, selectedParticipant = null)

        listOf(overall, byField, perField, byParticipant, mixedUp, pairs, participants).forEach { msg ->
            assertTrue(msg.isNotBlank())
            assertFalse(msg.contains("improved", ignoreCase = true))
        }
    }

    @Test
    fun preOnlyResults_neverClaimPostOrImprovement() {
        val preRecords = listOf(
            record(participant = "P01", roundType = QuizRoundType.PRE),
            record(
                participant = "P01",
                roundType = QuizRoundType.PRE,
                expected = HapticMessage(Urgency.HIGH, Direction.LEFT, Distance.NEAR, Confirm.NONE),
                actual = HapticMessage(Urgency.HIGH, Direction.STRAIGHT, Distance.NEAR, Confirm.NONE)
            )
        )
        val results = ResultsAnalyzer.analyze(preRecords)

        val overall = ChartInsights.overallRecognition(results)
        val byField = ChartInsights.accuracyByField(results)
        val perField = ChartInsights.perFieldAccuracy(results)
        val byParticipant = ChartInsights.byParticipant(results.participantRows)

        assertTrue(overall.contains("50%"))
        assertTrue(overall.contains("PRE"))
        assertFalse(overall.contains("improved", ignoreCase = true))
        assertTrue(byField.contains("PRE"))
        assertFalse(byField.contains("improved", ignoreCase = true))
        assertTrue(perField.contains("No POST-training rounds"))
        assertTrue(byParticipant.contains("50% in PRE"))
    }

    @Test
    fun postOnlyResults_reportsTargetAchievementHonestlyWithoutPre() {
        val postRecords = (1..5).map { idx ->
            val msg = HapticMessage(Urgency.MEDIUM, Direction.RIGHT, Distance.MID, Confirm.ACTION_REQUIRED)
            val chosen = if (idx == 5) {
                msg.copy(distance = Distance.FAR) // Distance 4/5 = 80%, others 5/5 = 100%
            } else {
                msg
            }
            record(participant = "P01", roundType = QuizRoundType.POST, expected = msg, actual = chosen)
        }
        val results = ResultsAnalyzer.analyze(postRecords)

        val overall = ChartInsights.overallRecognition(results)
        val byField = ChartInsights.accuracyByField(results)
        val perField = ChartInsights.perFieldAccuracy(results)
        val byParticipant = ChartInsights.byParticipant(results.participantRows)

        assertTrue(overall.contains("80%"))
        assertTrue(overall.contains("no PRE round"))
        assertTrue(byField.contains("no PRE round"))
        assertTrue(perField.contains("All four fields reached the 80% target"))
        assertTrue(byParticipant.contains("80% in POST"))
    }

    @Test
    fun preAndPostResults_reportsFieldImprovementAndTargetMeeting() {
        val base = HapticMessage(Urgency.LOW, Direction.LEFT, Distance.MID, Confirm.NONE)
        val records = buildList {
            // PRE: Direction 1/4 = 25%, Distance 2/4 = 50%, others 4/4 = 100%
            add(record("P01", QuizRoundType.PRE, base, base.copy(direction = Direction.RIGHT)))
            add(record("P01", QuizRoundType.PRE, base, base.copy(direction = Direction.STRAIGHT)))
            add(record("P01", QuizRoundType.PRE, base, base.copy(direction = Direction.RIGHT, distance = Distance.FAR)))
            add(record("P01", QuizRoundType.PRE, base, base.copy(distance = Distance.NEAR)))

            // POST: Direction 4/4 = 100%, Distance 4/5 = 80%, Urgency 2/5 = 40%, Confirm 2/5 = 40%
            add(record("P01", QuizRoundType.POST, base, base))
            add(record("P01", QuizRoundType.POST, base, base))
            add(record("P01", QuizRoundType.POST, base, base.copy(urgency = Urgency.HIGH, confirm = Confirm.ACTION_REQUIRED)))
            add(record("P01", QuizRoundType.POST, base, base.copy(urgency = Urgency.HIGH, confirm = Confirm.ACTION_REQUIRED)))
            add(record("P01", QuizRoundType.POST, base, base.copy(urgency = Urgency.HIGH, distance = Distance.FAR, confirm = Confirm.ACTION_REQUIRED)))
        }
        val results = ResultsAnalyzer.analyze(records)

        val overall = ChartInsights.overallRecognition(results)
        val byField = ChartInsights.accuracyByField(results)
        val perField = ChartInsights.perFieldAccuracy(results)
        val byParticipant = ChartInsights.byParticipant(results.participantRows)

        assertTrue(overall.contains("improved from 0% before training to 40% after training"))
        assertTrue(byField.contains("Direction improved from 25% to 100%"))
        assertTrue(perField.contains("80% target"))
        assertTrue(byParticipant.contains("P01 improved from 0% in PRE to 40% in POST"))
    }

    @Test
    fun confusionInsights_reportsMostMistakenPairWithCount() {
        val expected = HapticMessage(Urgency.LOW, Direction.LEFT, Distance.FAR, Confirm.NONE)
        val wrongDir = expected.copy(direction = Direction.STRAIGHT)
        val records = listOf(
            record("P01", QuizRoundType.POST, expected, wrongDir),
            record("P01", QuizRoundType.POST, expected, wrongDir),
            record("P01", QuizRoundType.POST, expected, wrongDir),
            record("P01", QuizRoundType.POST, expected, expected)
        )
        val results = ResultsAnalyzer.analyze(records)

        val dirMixed = ChartInsights.whatGotMixedUp(results, fieldIndex = 1)
        val urgMixed = ChartInsights.whatGotMixedUp(results, fieldIndex = 0)
        val topPairs = ChartInsights.mostConfusedPairs(results)

        assertTrue(dirMixed == "Left was most often mistaken for Straight (3 times).")
        assertTrue(urgMixed.contains("No mistakes were recorded for Urgency"))
        assertTrue(topPairs.contains("Direction"))
        assertTrue(topPairs.contains("Left was mistaken for Straight (3 times)"))
    }

    @Test
    fun multipleParticipants_highlightsLargestGainAndFilteredList() {
        val msg = HapticMessage(Urgency.MEDIUM, Direction.RIGHT, Distance.NEAR, Confirm.NONE)
        val wrong = msg.copy(direction = Direction.LEFT)
        val records = listOf(
            record("P01", QuizRoundType.PRE, msg, msg),
            record("P01", QuizRoundType.POST, msg, msg),
            record("P02", QuizRoundType.PRE, msg, wrong),
            record("P02", QuizRoundType.POST, msg, msg)
        )
        val allResults = ResultsAnalyzer.analyze(records)
        val filteredResults = ResultsAnalyzer.analyze(records, participant = "P02")

        val multiParticipantInsight = ChartInsights.byParticipant(allResults.participantRows)
        val listAll = ChartInsights.participantsList(allResults.participantRows, selectedParticipant = null)
        val listFiltered = ChartInsights.participantsList(filteredResults.participantRows, selectedParticipant = "P02")

        assertTrue(multiParticipantInsight.contains("P02 showed the largest gain from 0% to 100%"))
        assertTrue(listAll.contains("2 participants"))
        assertTrue(listAll.contains("1 of 2"))
        assertTrue(listFiltered.contains("Filtered to P02"))
    }
}
