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
    val anyPostFeedbackShown: Boolean,
    val pairedParticipantCount: Int = 0,
    val extraRoundsIgnoredCount: Int = 0,
    val pairedPreSummary: QuizSummary = Scoring.scoreRecords(emptyList()),
    val pairedPostSummary: QuizSummary = Scoring.scoreRecords(emptyList())
)

/**
 * Pure-Kotlin aggregation for the Results screen.
 * Ignores PRACTICE rounds, and keeps only each participant's FIRST PRE round
 * and LATEST POST round (decided strictly by saved roundType).
 * PRE-vs-POST comparisons and POST summaries include only participants who
 * have both a PRE round and a POST round.
 */
object ResultsAnalyzer {

    const val TARGET_ACCURACY = 0.80
    private const val ROUND_GAP_THRESHOLD_MS = 30L * 60L * 1000L

    private data class ParticipantSelection(
        val participant: String,
        val firstPre: List<QuizRecord>,
        val latestPost: List<QuizRecord>,
        val extraRoundsIgnored: Int
    ) {
        val isPaired: Boolean get() = firstPre.isNotEmpty() && latestPost.isNotEmpty()
    }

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

        val participantSelections = selected
            .groupBy { it.participant }
            .toSortedMap()
            .map { (label, records) ->
                val preRounds = groupIntoRounds(records.filter { it.roundType == QuizRoundType.PRE })
                val postRounds = groupIntoRounds(records.filter { it.roundType == QuizRoundType.POST })

                val firstPre = preRounds.firstOrNull().orEmpty()
                val latestPost = postRounds.lastOrNull().orEmpty()
                val extraPre = (preRounds.size - 1).coerceAtLeast(0)
                val extraPost = (postRounds.size - 1).coerceAtLeast(0)

                ParticipantSelection(
                    participant = label,
                    firstPre = firstPre,
                    latestPost = latestPost,
                    extraRoundsIgnored = extraPre + extraPost
                )
            }

        val participantRows = participantSelections.map { sel ->
            val keptCount = sel.firstPre.size + sel.latestPost.size
            ParticipantRow(
                participant = sel.participant,
                preFullAccuracy = if (sel.firstPre.isEmpty()) null else Scoring.scoreRecords(sel.firstPre).fullMessage.accuracy,
                postFullAccuracy = if (sel.latestPost.isEmpty()) null else Scoring.scoreRecords(sel.latestPost).fullMessage.accuracy,
                trialCount = keptCount
            )
        }

        val keptPreRecords = participantSelections.flatMap { it.firstPre }
        val keptPostRecords = participantSelections.flatMap { it.latestPost }
        val keptAllRecords = keptPreRecords + keptPostRecords

        val pairedSelections = participantSelections.filter { it.isPaired }
        val pairedPreRecords = pairedSelections.flatMap { it.firstPre }
        val pairedPostRecords = pairedSelections.flatMap { it.latestPost }

        val pairedPreSummary = Scoring.scoreRecords(pairedPreRecords)
        val pairedPostSummary = Scoring.scoreRecords(pairedPostRecords)

        val preSummary = if (pairedSelections.isNotEmpty()) {
            pairedPreSummary
        } else {
            Scoring.scoreRecords(keptPreRecords)
        }
        val postSummary = when {
            pairedSelections.isNotEmpty() -> pairedPostSummary
            keptPreRecords.isEmpty() -> Scoring.scoreRecords(keptPostRecords)
            else -> Scoring.scoreRecords(emptyList())
        }

        val extraRoundsIgnoredCount = participantSelections.sumOf { it.extraRoundsIgnored }
        val preParticipantCount = participantSelections.count { it.firstPre.isNotEmpty() }
        val postParticipantCount = when {
            pairedSelections.isNotEmpty() -> pairedSelections.size
            keptPreRecords.isEmpty() -> participantSelections.count { it.latestPost.isNotEmpty() }
            else -> 0
        }
        val anyPostFeedbackShown = when {
            pairedSelections.isNotEmpty() -> pairedPostRecords.any { it.feedbackShown }
            keptPreRecords.isEmpty() -> keptPostRecords.any { it.feedbackShown }
            else -> false
        }

        return StudyResults(
            participantOptions = participantOptions,
            deviceModelOptions = deviceModelOptions,
            totalParticipants = participantSelections.size,
            totalTrials = keptAllRecords.size,
            preParticipantCount = preParticipantCount,
            postParticipantCount = postParticipantCount,
            preSummary = preSummary,
            postSummary = postSummary,
            combinedSummary = Scoring.scoreRecords(keptAllRecords),
            participantRows = participantRows,
            anyPostFeedbackShown = anyPostFeedbackShown,
            pairedParticipantCount = pairedSelections.size,
            extraRoundsIgnoredCount = extraRoundsIgnoredCount,
            pairedPreSummary = pairedPreSummary,
            pairedPostSummary = pairedPostSummary
        )
    }

    private fun extractNonLegacyRoundId(record: QuizRecord): String? {
        val id = record.id.trim()
        if (id.isEmpty() || id.startsWith("legacy_")) return null
        val idx = id.lastIndexOf("_t")
        if (idx <= 0) return null
        val suffix = id.substring(idx + 2)
        return if (suffix.isNotEmpty() && suffix.all { it.isDigit() }) {
            id.substring(0, idx)
        } else {
            null
        }
    }

    private fun groupIntoRounds(records: List<QuizRecord>): List<List<QuizRecord>> {
        if (records.isEmpty()) return emptyList()
        val sorted = records.sortedWith(
            compareBy<QuizRecord> { it.timestampMs }
                .thenBy { it.trialNumber }
        )
        val rounds = mutableListOf<MutableList<QuizRecord>>()
        var current = mutableListOf<QuizRecord>()
        var currentRoundId: String? = null

        for (rec in sorted) {
            val recRoundId = extractNonLegacyRoundId(rec)
            if (current.isEmpty()) {
                current.add(rec)
                currentRoundId = recRoundId
                continue
            }
            val prev = current.last()
            val first = current.first()
            val differentRoundId = recRoundId != null && currentRoundId != null && recRoundId != currentRoundId
            val differentSeed = rec.seed != prev.seed
            val trialNumberReset = rec.trialNumber < prev.trialNumber
            val exceededTrialCount = first.trialCount > 0 && current.size >= first.trialCount
            val largeTimeGap = (rec.timestampMs - prev.timestampMs) > ROUND_GAP_THRESHOLD_MS

            if (differentRoundId || differentSeed || trialNumberReset || exceededTrialCount || largeTimeGap) {
                rounds.add(current)
                current = mutableListOf(rec)
                currentRoundId = recRoundId
            } else {
                current.add(rec)
                if (currentRoundId == null) currentRoundId = recRoundId
            }
        }
        if (current.isNotEmpty()) {
            rounds.add(current)
        }
        return rounds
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
