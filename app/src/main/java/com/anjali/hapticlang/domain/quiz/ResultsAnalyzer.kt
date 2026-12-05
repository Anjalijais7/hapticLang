package com.anjali.hapticlang.domain.quiz

data class ConfusedPair<T : Enum<T>>(
    val expected: T,
    val actual: T,
    val count: Int
)

data class ParticipantRow(
    val participant: String,
    val preFullAccuracy: Double?,
    val postFullAccuracy: Double?,
    val trialCount: Int
)

data class StudyResults(
    val participantOptions: List<String>,
    val deviceModelOptions: List<String>,
    val totalParticipants: Int,
    val totalTrials: Int,
    val preParticipantCount: Int,
    val postParticipantCount: Int,
    val preSummary: QuizSummary,
    val postSummary: QuizSummary,
    val combinedSummary: QuizSummary,
    val participantRows: List<ParticipantRow>,
    val anyPostFeedbackShown: Boolean
)

/**
 * Pure-Kotlin aggregation for the Results screen.
 * Ignores PRACTICE rounds in all numbers, charts, and tables.
 */
object ResultsAnalyzer {

    const val TARGET_ACCURACY = 0.80

    fun filterStudyRecords(
        allRecords: List<QuizRecord>,
        participant: String? = null,
        deviceModel: String? = null
    ): List<QuizRecord> {
        return allRecords.filter { record ->
            val isStudyRound = record.roundType == QuizRoundType.PRE ||
                record.roundType == QuizRoundType.POST
            val matchesParticipant = participant == null || record.participant == participant
            val matchesModel = deviceModel == null || record.deviceModel == deviceModel
            isStudyRound && matchesParticipant && matchesModel
        }
    }

    fun analyze(
        allRecords: List<QuizRecord>,
        participant: String? = null,
        deviceModel: String? = null
    ): StudyResults {
        val allStudyRecords = filterStudyRecords(allRecords)
        val participantOptions = allStudyRecords.map { it.participant }.distinct().sorted()
        val deviceModelOptions = allStudyRecords.map { it.deviceModel }.distinct().sorted()

        val selected = filterStudyRecords(allRecords, participant, deviceModel)
        val preRecords = selected.filter { it.roundType == QuizRoundType.PRE }
        val postRecords = selected.filter { it.roundType == QuizRoundType.POST }

        val participantRows = selected
            .groupBy { it.participant }
            .toSortedMap()
            .map { (label, records) ->
                val pPre = records.filter { it.roundType == QuizRoundType.PRE }
                val pPost = records.filter { it.roundType == QuizRoundType.POST }
                ParticipantRow(
                    participant = label,
                    preFullAccuracy = if (pPre.isEmpty()) null else Scoring.scoreRecords(pPre).fullMessage.accuracy,
                    postFullAccuracy = if (pPost.isEmpty()) null else Scoring.scoreRecords(pPost).fullMessage.accuracy,
                    trialCount = records.size
                )
            }

        return StudyResults(
            participantOptions = participantOptions,
            deviceModelOptions = deviceModelOptions,
            totalParticipants = selected.map { it.participant }.distinct().size,
            totalTrials = selected.size,
            preParticipantCount = preRecords.map { it.participant }.distinct().size,
            postParticipantCount = postRecords.map { it.participant }.distinct().size,
            preSummary = Scoring.scoreRecords(preRecords),
            postSummary = Scoring.scoreRecords(postRecords),
            combinedSummary = Scoring.scoreRecords(selected),
            participantRows = participantRows,
            anyPostFeedbackShown = postRecords.any { it.feedbackShown }
        )
    }

    fun <T : Enum<T>> mostConfusedPair(matrix: ConfusionMatrix<T>): ConfusedPair<T>? {
        var best: ConfusedPair<T>? = null
        for (r in matrix.labels.indices) {
            for (c in matrix.labels.indices) {
                if (r == c) continue
                val count = matrix.counts[r][c]
                if (count > 0 && (best == null || count > best.count)) {
                    best = ConfusedPair(
                        expected = matrix.labels[r],
                        actual = matrix.labels[c],
                        count = count
                    )
                }
            }
        }
        return best
    }

    fun <T : Enum<T>> formatMostConfusedSentence(
        matrix: ConfusionMatrix<T>,
        labelFor: (T) -> String
    ): String {
        val pair = mostConfusedPair(matrix) ?: return "No mistakes recorded."
        val unit = if (pair.count == 1) "time" else "times"
        return "${labelFor(pair.expected)} was most often mistaken for ${labelFor(pair.actual)} (${pair.count} $unit)."
    }

    fun reachesTarget(score: FieldScore, target: Double = TARGET_ACCURACY): Boolean =
        score.total > 0 && score.accuracy >= target

    fun deltaPercentPoints(pre: FieldScore, post: FieldScore): Double? {
        if (pre.total == 0 || post.total == 0) return null
        return (post.accuracy - pre.accuracy) * 100.0
    }
}
