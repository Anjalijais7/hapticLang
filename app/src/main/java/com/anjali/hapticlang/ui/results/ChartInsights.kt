package com.anjali.hapticlang.ui.results

import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.Urgency
import com.anjali.hapticlang.domain.quiz.ConfusionMatrix
import com.anjali.hapticlang.domain.quiz.FieldScore
import com.anjali.hapticlang.domain.quiz.ParticipantRow
import com.anjali.hapticlang.domain.quiz.ResultsAnalyzer
import com.anjali.hapticlang.domain.quiz.StudyResults
import kotlin.math.roundToInt

/**
 * Pure-Kotlin helper that computes single-sentence data insights for each Results tab card
 * from the currently filtered [StudyResults].
 */
object ChartInsights {

    fun overallRecognition(results: StudyResults): String {
        val pre = results.preSummary.fullMessage
        val post = results.postSummary.fullMessage
        if (pre.total == 0 && post.total == 0) {
            return "No PRE or POST trials match the current filter yet."
        }
        if (pre.total > 0 && post.total > 0) {
            val prePct = pct(pre)
            val postPct = pct(post)
            val diff = postPct - prePct
            return when {
                diff > 0 ->
                    "Full-message recognition improved from $prePct% before training to $postPct% after training (+$diff pts)."
                diff < 0 ->
                    "Full-message recognition changed from $prePct% before training to $postPct% after training ($diff pts)."
                else ->
                    "Full-message recognition stayed at $postPct% before and after training."
            }
        }
        if (post.total > 0) {
            val postPct = pct(post)
            return "POST full-message recognition is $postPct% (${post.correct}/${post.total} trials); no PRE round is recorded yet."
        }
        val prePct = pct(pre)
        return "PRE full-message recognition is $prePct% (${pre.correct}/${pre.total} trials); complete a POST round to see training change."
    }

    fun accuracyByField(results: StudyResults): String {
        val pre = results.preSummary
        val post = results.postSummary
        val fields = listOf(
            Triple("Urgency", pre.urgency, post.urgency),
            Triple("Direction", pre.direction, post.direction),
            Triple("Distance", pre.distance, post.distance),
            Triple("Confirm", pre.confirm, post.confirm)
        )

        val paired = fields.filter { (_, preScore, postScore) -> preScore.total > 0 && postScore.total > 0 }
        if (paired.isNotEmpty()) {
            val bestGain = paired.maxBy { (_, preScore, postScore) -> postScore.accuracy - preScore.accuracy }
            val prePct = pct(bestGain.second)
            val postPct = pct(bestGain.third)
            if (bestGain.third.accuracy > bestGain.second.accuracy && postPct > prePct) {
                return "${bestGain.first} improved from $prePct% to $postPct%."
            }
            val highestPost = paired.maxBy { it.third.accuracy }
            return "${highestPost.first} had the highest POST score at ${pct(highestPost.third)}% (compared with ${pct(highestPost.second)}% in PRE)."
        }

        val postOnly = fields.filter { it.third.total > 0 }
        if (postOnly.isNotEmpty()) {
            val top = postOnly.maxBy { it.third.accuracy }
            val topPct = pct(top.third)
            return if (ResultsAnalyzer.reachesTarget(top.third)) {
                "${top.first} reached $topPct%, which meets the 80% target (no PRE round recorded yet)."
            } else {
                "${top.first} led POST accuracy at $topPct%, below the 80% target (no PRE round recorded yet)."
            }
        }

        val preOnly = fields.filter { it.second.total > 0 }
        if (preOnly.isNotEmpty()) {
            val top = preOnly.maxBy { it.second.accuracy }
            return "In PRE rounds, ${top.first} was highest at ${pct(top.second)}%; complete a POST round to compare."
        }

        return "No field-level PRE or POST scores are available for the current filter."
    }

    fun perFieldAccuracy(results: StudyResults): String {
        val post = results.postSummary
        val scored = listOf(
            "Urgency" to post.urgency,
            "Direction" to post.direction,
            "Distance" to post.distance,
            "Confirm" to post.confirm
        ).filter { it.second.total > 0 }

        if (scored.isEmpty()) {
            return "No POST-training rounds match the current filter yet."
        }

        val meeting = scored.filter { ResultsAnalyzer.reachesTarget(it.second) }
        val below = scored.filterNot { ResultsAnalyzer.reachesTarget(it.second) }

        if (meeting.size == scored.size) {
            val minPct = pct(scored.minBy { it.second.accuracy }.second)
            val maxPct = pct(scored.maxBy { it.second.accuracy }.second)
            return if (scored.size == 4) {
                if (minPct == maxPct) {
                    "All four fields reached $maxPct% in POST, meeting the 80% target."
                } else {
                    "All four fields reached the 80% target in POST ($minPct%–$maxPct%)."
                }
            } else {
                "All scored fields reached the 80% target in POST."
            }
        }

        if (meeting.isEmpty()) {
            val best = scored.maxBy { it.second.accuracy }
            val worst = scored.minBy { it.second.accuracy }
            val bestPct = pct(best.second)
            val worstPct = pct(worst.second)
            return if (best.first == worst.first || bestPct == worstPct) {
                "POST field accuracy is $bestPct%, below the 80% target."
            } else {
                "No field reached the 80% target yet; ${best.first} led at $bestPct% while ${worst.first} was $worstPct%."
            }
        }

        val lowest = below.minBy { it.second.accuracy }
        return if (meeting.size == 1) {
            val hit = meeting.first()
            "${hit.first} reached ${pct(hit.second)}%, which meets the 80% target; ${lowest.first} was lowest at ${pct(lowest.second)}%."
        } else {
            val names = meeting.joinToString(", ") { it.first }
            "$names met the 80% target in POST, while ${lowest.first} scored ${pct(lowest.second)}%."
        }
    }

    fun byParticipant(rows: List<ParticipantRow>): String {
        if (rows.isEmpty()) {
            return "No participant rounds match the current filter yet."
        }
        if (rows.size == 1) {
            val p = rows.first()
            val prePct = p.preFullAccuracy?.let { (it * 100).roundToInt() }
            val postPct = p.postFullAccuracy?.let { (it * 100).roundToInt() }
            return when {
                prePct != null && postPct != null -> {
                    val diff = postPct - prePct
                    when {
                        diff > 0 -> "${p.participant} improved from $prePct% in PRE to $postPct% in POST (+$diff pts)."
                        diff < 0 -> "${p.participant} scored $prePct% in PRE and $postPct% in POST ($diff pts)."
                        else -> "${p.participant} scored $postPct% in both PRE and POST."
                    }
                }
                postPct != null ->
                    "${p.participant} scored $postPct% in POST (${p.trialCount} study ${trialWord(p.trialCount)}; no PRE round recorded)."
                prePct != null ->
                    "${p.participant} scored $prePct% in PRE (${p.trialCount} study ${trialWord(p.trialCount)}; no POST round recorded)."
                else ->
                    "${p.participant} has ${p.trialCount} recorded ${trialWord(p.trialCount)}."
            }
        }

        val paired = rows.filter { it.preFullAccuracy != null && it.postFullAccuracy != null }
        if (paired.isNotEmpty()) {
            val best = paired.maxBy { it.postFullAccuracy!! - it.preFullAccuracy!! }
            val bestPre = (best.preFullAccuracy!! * 100).roundToInt()
            val bestPost = (best.postFullAccuracy!! * 100).roundToInt()
            if (best.postFullAccuracy > best.preFullAccuracy && bestPost > bestPre) {
                return "Across ${rows.size} participants, ${best.participant} showed the largest gain from $bestPre% to $bestPost%."
            }
            val postScores = rows.mapNotNull { it.postFullAccuracy }
            return "Across ${rows.size} participants, POST scores ranged from ${(postScores.min() * 100).roundToInt()}% to ${(postScores.max() * 100).roundToInt()}%."
        }

        val postScores = rows.mapNotNull { it.postFullAccuracy }
        if (postScores.isNotEmpty()) {
            return "Across ${rows.size} participants, POST scores ranged from ${(postScores.min() * 100).roundToInt()}% to ${(postScores.max() * 100).roundToInt()}% (no paired PRE/POST for one person yet)."
        }

        val preScores = rows.mapNotNull { it.preFullAccuracy }
        return if (preScores.isNotEmpty()) {
            "Across ${rows.size} participants, PRE scores ranged from ${(preScores.min() * 100).roundToInt()}% to ${(preScores.max() * 100).roundToInt()}%."
        } else {
            "${rows.size} participants match the current filter."
        }
    }

    fun whatGotMixedUp(results: StudyResults, fieldIndex: Int): String {
        if (results.totalTrials == 0) {
            return "No trials are recorded under the current filter yet."
        }
        val combined = results.combinedSummary
        return when (fieldIndex) {
            0 -> confusionSentence("Urgency", combined.urgencyConfusion, ::urgencyShortLabel)
            1 -> confusionSentence("Direction", combined.directionConfusion, ::directionShortLabel)
            2 -> confusionSentence("Distance", combined.distanceConfusion, ::distanceShortLabel)
            else -> confusionSentence("Confirm", combined.confirmConfusion, ::confirmShortLabel)
        }
    }

    fun mostConfusedPairs(results: StudyResults): String {
        if (results.totalTrials == 0) {
            return "No trials are recorded under the current filter yet."
        }
        val combined = results.combinedSummary
        val candidates = listOfNotNull(
            topPairEntry("Urgency", combined.urgencyConfusion, ::urgencyShortLabel),
            topPairEntry("Direction", combined.directionConfusion, ::directionShortLabel),
            topPairEntry("Distance", combined.distanceConfusion, ::distanceShortLabel),
            topPairEntry("Confirm", combined.confirmConfusion, ::confirmShortLabel)
        )
        val top = candidates.maxByOrNull { it.count }
            ?: return "No mistakes were recorded across any field under the current filter."
        val unit = if (top.count == 1) "time" else "times"
        return "Top mix-up overall: in ${top.fieldName}, ${top.expectedLabel} was mistaken for ${top.actualLabel} (${top.count} $unit)."
    }

    fun participantsList(rows: List<ParticipantRow>, selectedParticipant: String?): String {
        if (rows.isEmpty()) {
            return "No participants have PRE or POST trials matching the current filter."
        }
        if (selectedParticipant != null && rows.size == 1) {
            val row = rows.first()
            val parts = listOfNotNull(
                row.preFullAccuracy?.let { "${(it * 100).roundToInt()}% PRE" },
                row.postFullAccuracy?.let { "${(it * 100).roundToInt()}% POST" }
            ).joinToString(" and ")
            return "Filtered to ${row.participant}: ${row.trialCount} study ${trialWord(row.trialCount)} ($parts)."
        }
        val totalTrials = rows.sumOf { it.trialCount }
        val paired = rows.filter { it.preFullAccuracy != null && it.postFullAccuracy != null }
        return if (paired.isNotEmpty()) {
            val improved = paired.count { it.postFullAccuracy!! > it.preFullAccuracy!! }
            val peopleWord = if (rows.size == 1) "participant" else "participants"
            "${rows.size} $peopleWord ($totalTrials study ${trialWord(totalTrials)}); $improved of ${paired.size} with both PRE and POST rounds improved."
        } else {
            val peopleWord = if (rows.size == 1) "participant" else "participants"
            "${rows.size} $peopleWord with $totalTrials study ${trialWord(totalTrials)} recorded."
        }
    }

    private data class PairEntry(
        val fieldName: String,
        val expectedLabel: String,
        val actualLabel: String,
        val count: Int
    )

    private fun <T : Enum<T>> confusionSentence(
        fieldName: String,
        matrix: ConfusionMatrix<T>,
        labelFor: (T) -> String
    ): String {
        val pair = ResultsAnalyzer.mostConfusedPair(matrix)
            ?: return "No mistakes were recorded for $fieldName under the current filter."
        val unit = if (pair.count == 1) "time" else "times"
        return "${labelFor(pair.expected)} was most often mistaken for ${labelFor(pair.actual)} (${pair.count} $unit)."
    }

    private fun <T : Enum<T>> topPairEntry(
        fieldName: String,
        matrix: ConfusionMatrix<T>,
        labelFor: (T) -> String
    ): PairEntry? {
        val pair = ResultsAnalyzer.mostConfusedPair(matrix) ?: return null
        return PairEntry(
            fieldName = fieldName,
            expectedLabel = labelFor(pair.expected),
            actualLabel = labelFor(pair.actual),
            count = pair.count
        )
    }

    private fun pct(score: FieldScore): Int = (score.accuracy * 100.0).roundToInt()

    private fun trialWord(count: Int): String = if (count == 1) "trial" else "trials"

    private fun urgencyShortLabel(u: Urgency): String = when (u) {
        Urgency.LOW -> "Low"
        Urgency.MEDIUM -> "Med"
        Urgency.HIGH -> "High"
    }

    private fun directionShortLabel(d: Direction): String = when (d) {
        Direction.LEFT -> "Left"
        Direction.RIGHT -> "Right"
        Direction.STRAIGHT -> "Straight"
        Direction.TURN_AROUND -> "Turn"
    }

    private fun distanceShortLabel(d: Distance): String = when (d) {
        Distance.FAR -> "Far"
        Distance.MID -> "Mid"
        Distance.NEAR -> "Near"
    }

    private fun confirmShortLabel(c: Confirm): String = when (c) {
        Confirm.NONE -> "No"
        Confirm.ACTION_REQUIRED -> "Yes"
    }
}
