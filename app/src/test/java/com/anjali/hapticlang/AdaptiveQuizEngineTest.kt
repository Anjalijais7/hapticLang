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
import com.anjali.hapticlang.domain.quiz.HoldingType
import com.anjali.hapticlang.domain.quiz.QuizEngine
import com.anjali.hapticlang.domain.quiz.QuizRecord
import com.anjali.hapticlang.domain.quiz.QuizRoundType
import com.anjali.hapticlang.domain.quiz.SelectionMode
import com.anjali.hapticlang.domain.quiz.WeaknessModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Deterministic unit tests for QuizEngine.generateAdaptiveTrials and PRE/POST preservation.
 */
class AdaptiveQuizEngineTest {

    private fun record(
        participant: String = "P1",
        timestampMs: Long,
        roundType: QuizRoundType = QuizRoundType.PRE,
        expected: HapticMessage,
        actual: HapticMessage
    ) = QuizRecord(
        participant = participant,
        timestampMs = timestampMs,
        roundType = roundType,
        trialCount = 10,
        feedbackShown = roundType != QuizRoundType.PRE,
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
        deviceModel = "Pixel 8",
        holding = HoldingType.HAND,
        caseState = CaseState.ON,
        profile = UserProfile(),
        selectionMode = SelectionMode.RANDOM
    )

    private fun buildModelWithThreeWeakElements(): WeaknessModel {
        // 12 trials: LEFT (100% wrong), HIGH (100% wrong), FAR (100% wrong); all other tested elements 100% right.
        val weakMsg = HapticMessage(Urgency.HIGH, Direction.LEFT, Distance.FAR, Confirm.NONE)
        val wrongWeakMsg = HapticMessage(Urgency.LOW, Direction.STRAIGHT, Distance.MID, Confirm.NONE)
        val strongMsg = HapticMessage(Urgency.MEDIUM, Direction.RIGHT, Distance.NEAR, Confirm.ACTION_REQUIRED)

        val records = buildList {
            for (i in 1..6) {
                add(record(timestampMs = i.toLong(), expected = weakMsg, actual = wrongWeakMsg))
            }
            for (i in 7..12) {
                add(record(timestampMs = i.toLong(), expected = strongMsg, actual = strongMsg))
            }
        }
        return WeaknessModel.fromRecords("P1", records)
    }

    private fun buildModelWithSingleWeakElement(): WeaknessModel {
        // Only Direction.LEFT has mistakes (10/10 wrong); all other elements 100% right across 20 trials.
        val leftMsg = HapticMessage(Urgency.MEDIUM, Direction.LEFT, Distance.MID, Confirm.NONE)
        val wrongLeft = leftMsg.copy(direction = Direction.STRAIGHT)
        val rightMsg = HapticMessage(Urgency.LOW, Direction.RIGHT, Distance.FAR, Confirm.ACTION_REQUIRED)
        val turnMsg = HapticMessage(Urgency.HIGH, Direction.TURN_AROUND, Distance.NEAR, Confirm.NONE)

        val records = buildList {
            for (i in 1..10) {
                add(record(timestampMs = i.toLong(), expected = leftMsg, actual = wrongLeft))
            }
            for (i in 11..15) {
                add(record(timestampMs = i.toLong(), expected = rightMsg, actual = rightMsg))
            }
            for (i in 16..20) {
                add(record(timestampMs = i.toLong(), expected = turnMsg, actual = turnMsg))
            }
        }
        return WeaknessModel.fromRecords("P1", records)
    }

    @Test
    fun emptyData_doesNotCrashAndFallsBackSafely() {
        val emptyModel = WeaknessModel.empty("P1")
        for (count in listOf(5, 10)) {
            val trials = QuizEngine.generateAdaptiveTrials(seed = 123L, count = count, weaknessModel = emptyModel)
            assertEquals(count, trials.size)
            assertEquals(count, trials.toSet().size)
            assertEquals(QuizEngine.generateTrials(trialCount = count, seed = 123L), trials)
        }
    }

    @Test
    fun sparseData_fewerThanFiveTrials_fallsBackToBalancedRandom() {
        val msg = HapticMessage(Urgency.HIGH, Direction.LEFT, Distance.FAR, Confirm.NONE)
        val wrong = HapticMessage(Urgency.LOW, Direction.RIGHT, Distance.NEAR, Confirm.ACTION_REQUIRED)

        for (recordCount in listOf(1, 2, 4)) {
            val records = (1..recordCount).map { i ->
                record(timestampMs = i.toLong(), expected = msg, actual = wrong)
            }
            val model = WeaknessModel.fromRecords("P1", records)
            assertEquals(recordCount, model.totalTrials)

            for (count in listOf(5, 10)) {
                val adaptive = QuizEngine.generateAdaptiveTrials(seed = 77L, count = count, weaknessModel = model)
                val baseline = QuizEngine.generateTrials(trialCount = count, seed = 77L)
                assertEquals("Expected balanced fallback for $recordCount records", baseline, adaptive)
            }
        }

        // At 5 trials (threshold), adaptive selection is active when weak spots exist.
        val fiveRecords = (1..5).map { i ->
            record(timestampMs = i.toLong(), expected = msg, actual = wrong)
        }
        val fiveModel = WeaknessModel.fromRecords("P1", fiveRecords)
        val top3 = fiveModel.topWeakElements(3).map { it.element }.toSet()
        assertEquals(3, top3.size)
        for (seed in 0L until 30L) {
            val adaptive = QuizEngine.generateAdaptiveTrials(seed = seed, count = 10, weaknessModel = fiveModel)
            val weakHits = adaptive.count { m -> HapticElement.elementsOf(m).any { it in top3 } }
            assertTrue("Expected >= 5 weak hits at 5-trial threshold, got $weakHits", weakHits >= 5)
        }
    }

    @Test
    fun sameSeedProducesSameSequence_andDifferentSeedsDiffer() {
        val model = buildModelWithThreeWeakElements()
        for (count in listOf(5, 10)) {
            val first = QuizEngine.generateAdaptiveTrials(seed = 999L, count = count, weaknessModel = model)
            val second = QuizEngine.generateAdaptiveTrials(seed = 999L, count = count, weaknessModel = model)
            val other = QuizEngine.generateAdaptiveTrials(seed = 1000L, count = count, weaknessModel = model)

            assertEquals(first, second)
            assertNotEquals(first, other)
        }
    }

    @Test
    fun noRepeatedMessages_andTopThreeWeakGuaranteeAcrossManySeeds() {
        val model = buildModelWithThreeWeakElements()
        val top3 = model.topWeakElements(3).map { it.element }.toSet()
        assertEquals(3, top3.size)

        for (count in listOf(5, 10)) {
            val minExpectedWeakTrials = (count + 1) / 2
            for (seed in 0L until 100L) {
                val trials = QuizEngine.generateAdaptiveTrials(seed = seed, count = count, weaknessModel = model)
                assertEquals(count, trials.size)
                assertEquals("Seed $seed produced duplicates", count, trials.toSet().size)

                val weakTrialCount = trials.count { msg ->
                    HapticElement.elementsOf(msg).any { it in top3 }
                }
                assertTrue(
                    "Seed $seed (count=$count) had only $weakTrialCount/$minExpectedWeakTrials weak trials",
                    weakTrialCount >= minExpectedWeakTrials
                )
            }
        }
    }

    @Test
    fun weakElementsAppearMoreOftenThanBaseline_overManySeeds() {
        // Test 1: three weak elements (LEFT, HIGH, FAR) vs balanced baseline over 100 seeds
        val multiWeakModel = buildModelWithThreeWeakElements()
        val top3 = multiWeakModel.topWeakElements(3).map { it.element }.toSet()
        var adaptiveTopHits = 0
        var baselineTopHits = 0

        for (seed in 0L until 100L) {
            val adaptive = QuizEngine.generateAdaptiveTrials(seed = seed, count = 10, weaknessModel = multiWeakModel)
            val baseline = QuizEngine.generateTrials(trialCount = 10, seed = seed)
            adaptiveTopHits += adaptive.count { msg -> HapticElement.elementsOf(msg).any { it in top3 } }
            baselineTopHits += baseline.count { msg -> HapticElement.elementsOf(msg).any { it in top3 } }
        }
        assertTrue(
            "Expected adaptive top-3 hits ($adaptiveTopHits) > baseline ($baselineTopHits)",
            adaptiveTopHits > baselineTopHits
        )

        // Test 2: single weak element (LEFT) without top-3 guarantee -> weighted sampling alone increases frequency
        val singleWeakModel = buildModelWithSingleWeakElement()
        assertEquals(1, singleWeakModel.topWeakElements(3).size)

        var adaptiveLeftCount = 0
        var baselineLeftCount = 0
        for (seed in 0L until 200L) {
            val adaptive = QuizEngine.generateAdaptiveTrials(seed = seed, count = 10, weaknessModel = singleWeakModel)
            val baseline = QuizEngine.generateTrials(trialCount = 10, seed = seed)
            adaptiveLeftCount += adaptive.count { it.direction == Direction.LEFT }
            baselineLeftCount += baseline.count { it.direction == Direction.LEFT }
        }
        assertTrue(
            "Expected adaptive LEFT count ($adaptiveLeftCount) > baseline LEFT count ($baselineLeftCount)",
            adaptiveLeftCount > baselineLeftCount
        )
    }

    @Test
    fun preAndPostGeneration_remainsBalancedAndUnchanged() {
        for (seed in 0L until 50L) {
            val ten = QuizEngine.generateTrials(trialCount = 10, seed = seed)
            assertEquals(10, ten.size)
            assertEquals(10, ten.toSet().size)
            assertTrue(Direction.entries.all { d -> ten.count { it.direction == d } in 2..3 })
            assertTrue(Urgency.entries.all { u -> ten.count { it.urgency == u } in 3..4 })
            assertTrue(Distance.entries.all { dist -> ten.count { it.distance == dist } in 3..4 })
            assertEquals(5, ten.count { it.confirm == Confirm.NONE })

            val (postSeed, postTrials) = QuizEngine.generateDistinctTrials(
                trialCount = 10,
                initialSeed = seed,
                forbiddenSequences = setOf(ten)
            )
            assertNotEquals(seed, postSeed)
            assertNotEquals(ten, postTrials)
        }
    }
}
