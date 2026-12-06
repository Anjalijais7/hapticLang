package com.anjali.hapticlang.data.cloud

import com.anjali.hapticlang.domain.profile.ParticipantProfileState
import com.anjali.hapticlang.domain.quiz.QuizRecord

data class RecordMigrationResult(
    val records: List<QuizRecord>,
    val migratedAny: Boolean
)

data class MergeQuizResult(
    val mergedRecords: List<QuizRecord>,
    val toUpload: List<QuizRecord>,
    val shouldUpdateLocal: Boolean
)

data class DeviceCalibrationSnapshot(
    val amplitudeScale: Float,
    val hasCompletedCalibration: Boolean,
    val updatedAtMs: Long
)

data class MergeDeviceCalibrationResult(
    val winner: DeviceCalibrationSnapshot,
    val shouldUploadLocal: Boolean,
    val shouldUpdateLocal: Boolean
)

data class SyncedParticipantProfile(
    val label: String,
    val state: ParticipantProfileState,
    val updatedAtMs: Long
)

data class MergeProfilesResult(
    val merged: Map<String, SyncedParticipantProfile>,
    val toUpload: List<SyncedParticipantProfile>,
    val shouldUpdateLocal: Boolean
)

/**
 * Pure-Kotlin deterministic ID migration and offline-first sync merge logic.
 * Contains zero Android or Firebase dependencies so it can be thoroughly unit-tested on JVM.
 */
object CloudSyncEngine {

    private val invalidDocIdChars = Regex("[^A-Za-z0-9_.-]")

    fun sanitizeDocId(raw: String): String {
        val cleaned = raw.trim().replace(invalidDocIdChars, "_").trim('.')
        return cleaned.ifEmpty { "item" }.take(120)
    }

    fun buildTrialRecordId(roundId: String, trialNumber: Int): String =
        "${sanitizeDocId(roundId)}_t$trialNumber"

    fun deterministicLegacyRecordId(record: QuizRecord): String {
        val fp = stableFingerprintHex(record)
        val participantSlug = sanitizeDocId(record.participant).take(24)
        return "legacy_${participantSlug}_${record.roundType.name}_${record.seed}_t${record.trialNumber}_${record.timestampMs}_$fp"
    }

    /**
     * Ensures every QuizRecord has a stable, non-blank, unique id without dropping any record.
     * Existing non-blank unique ids are preserved unchanged; running twice is idempotent.
     */
    fun migrateLegacyRecords(records: List<QuizRecord>): RecordMigrationResult {
        if (records.isEmpty()) return RecordMigrationResult(emptyList(), migratedAny = false)

        val seenIds = HashSet<String>(records.size * 2)
        var migratedAny = false
        val out = ArrayList<QuizRecord>(records.size)

        for (record in records) {
            val currentId = record.id.trim()
            if (currentId.isNotEmpty() && seenIds.add(currentId)) {
                if (currentId != record.id) {
                    out.add(record.copy(id = currentId))
                    migratedAny = true
                } else {
                    out.add(record)
                }
            } else {
                val base = if (currentId.isNotEmpty()) {
                    sanitizeDocId(currentId)
                } else {
                    deterministicLegacyRecordId(record)
                }
                var candidate = base
                var suffix = 2
                while (!seenIds.add(candidate)) {
                    candidate = "${base}_$suffix"
                    suffix++
                }
                out.add(record.copy(id = candidate))
                migratedAny = true
            }
        }
        return RecordMigrationResult(records = out, migratedAny = migratedAny)
    }

    /**
     * Merges local and cloud QuizRecords by id with zero duplicates.
     * Local DataStore remains the source of truth if the same id appears in both places.
     */
    fun mergeQuizRecords(
        local: List<QuizRecord>,
        cloud: List<QuizRecord>
    ): MergeQuizResult {
        val normalizedLocal = normalizeIdsWithoutDisambiguatingDuplicates(local)
        val normalizedCloud = normalizeIdsWithoutDisambiguatingDuplicates(cloud)

        val localById = LinkedHashMap<String, QuizRecord>(normalizedLocal.size)
        for (record in normalizedLocal) {
            localById.putIfAbsent(record.id, record)
        }

        val cloudById = LinkedHashMap<String, QuizRecord>(normalizedCloud.size)
        for (record in normalizedCloud) {
            cloudById.putIfAbsent(record.id, record)
        }

        val toUpload = localById.values.filter { it.id !in cloudById }
        val cloudOnly = cloudById.values.filter { it.id !in localById }

        val merged = (localById.values + cloudOnly).sortedWith(
            compareBy<QuizRecord> { it.timestampMs }
                .thenBy { it.trialNumber }
                .thenBy { it.id }
        )

        val shouldUpdateLocal = cloudOnly.isNotEmpty() ||
            merged.size != local.size ||
            merged.zip(local).any { (a, b) -> a.id != b.id }

        return MergeQuizResult(
            mergedRecords = merged,
            toUpload = toUpload,
            shouldUpdateLocal = shouldUpdateLocal
        )
    }

    private fun normalizeIdsWithoutDisambiguatingDuplicates(records: List<QuizRecord>): List<QuizRecord> =
        records.map { record ->
            val trimmed = record.id.trim()
            when {
                trimmed.isEmpty() -> record.copy(id = deterministicLegacyRecordId(record))
                trimmed != record.id -> record.copy(id = trimmed)
                else -> record
            }
        }

    /**
     * Last-write-wins merge for shared device calibration (amplitudeScale).
     * Ties prefer local to preserve offline-first behavior.
     */
    fun mergeDeviceCalibration(
        local: DeviceCalibrationSnapshot,
        cloud: DeviceCalibrationSnapshot?
    ): MergeDeviceCalibrationResult {
        if (cloud == null) {
            val hasMeaningfulLocal = local.updatedAtMs > 0L || local.hasCompletedCalibration
            return MergeDeviceCalibrationResult(
                winner = local,
                shouldUploadLocal = hasMeaningfulLocal,
                shouldUpdateLocal = false
            )
        }

        return when {
            cloud.updatedAtMs > local.updatedAtMs -> MergeDeviceCalibrationResult(
                winner = cloud,
                shouldUploadLocal = false,
                shouldUpdateLocal = true
            )
            local.updatedAtMs > cloud.updatedAtMs -> MergeDeviceCalibrationResult(
                winner = local,
                shouldUploadLocal = true,
                shouldUpdateLocal = false
            )
            else -> MergeDeviceCalibrationResult(
                winner = local,
                shouldUploadLocal = false,
                shouldUpdateLocal = false
            )
        }
    }

    /**
     * Last-write-wins merge per participant label based on updatedAtMs.
     * Ties prefer local to preserve offline-first behavior.
     */
    fun mergeParticipantProfiles(
        local: Map<String, SyncedParticipantProfile>,
        cloud: Map<String, SyncedParticipantProfile>
    ): MergeProfilesResult {
        val allLabels = (local.keys + cloud.keys).toSortedSet()
        val merged = LinkedHashMap<String, SyncedParticipantProfile>(allLabels.size)
        val toUpload = mutableListOf<SyncedParticipantProfile>()
        var shouldUpdateLocal = false

        val defaultState = ParticipantProfileState()

        for (label in allLabels) {
            val l = local[label]
            val c = cloud[label]
            when {
                l != null && c == null -> {
                    merged[label] = l
                    if (l.updatedAtMs > 0L || l.state != defaultState) {
                        toUpload.add(l)
                    }
                }
                l == null && c != null -> {
                    merged[label] = c
                    shouldUpdateLocal = true
                }
                l != null && c != null -> {
                    when {
                        c.updatedAtMs > l.updatedAtMs -> {
                            merged[label] = c
                            shouldUpdateLocal = true
                        }
                        l.updatedAtMs > c.updatedAtMs -> {
                            merged[label] = l
                            toUpload.add(l)
                        }
                        else -> {
                            merged[label] = l
                        }
                    }
                }
            }
        }

        return MergeProfilesResult(
            merged = merged,
            toUpload = toUpload,
            shouldUpdateLocal = shouldUpdateLocal
        )
    }

    private fun stableFingerprintHex(r: QuizRecord): String {
        val raw = buildString {
            append(r.participant).append('|')
            append(r.timestampMs).append('|')
            append(r.roundType.name).append('|')
            append(r.seed).append('|')
            append(r.trialNumber).append('|')
            append(r.expected.urgency.name).append(',')
            append(r.expected.direction.name).append(',')
            append(r.expected.distance.name).append(',')
            append(r.expected.confirm.name).append('|')
            append(r.actual.urgency.name).append(',')
            append(r.actual.direction.name).append(',')
            append(r.actual.distance.name).append(',')
            append(r.actual.confirm.name).append('|')
            append(r.replaysUsed).append('|')
            append(r.deviceModel).append('|')
            append(r.holding.name).append('|')
            append(r.caseState.name)
        }
        var hash = -3750763034362895579L // FNV-1a 64-bit offset basis
        val prime = 1099511628211L
        for (ch in raw) {
            hash = hash xor ch.code.toLong()
            hash *= prime
        }
        return hash.toULong().toString(16).padStart(16, '0').take(12)
    }
}
