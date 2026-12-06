package com.anjali.hapticlang

import com.anjali.hapticlang.data.cloud.CloudSyncEngine
import com.anjali.hapticlang.data.cloud.DeviceCalibrationSnapshot
import com.anjali.hapticlang.data.cloud.SyncedParticipantProfile
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.model.HapticMessage
import com.anjali.hapticlang.domain.model.Urgency
import com.anjali.hapticlang.domain.model.UserProfile
import com.anjali.hapticlang.domain.profile.ParticipantProfileState
import com.anjali.hapticlang.domain.quiz.CaseState
import com.anjali.hapticlang.domain.quiz.HoldingType
import com.anjali.hapticlang.domain.quiz.QuizRecord
import com.anjali.hapticlang.domain.quiz.QuizRoundType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-Kotlin unit tests for CloudSyncEngine: record dedupe merge by id,
 * deterministic legacy ID migration without loss/duplication, and last-write-wins.
 */
class CloudSyncMergeTest {

    private fun sampleRecord(
        id: String = "",
        participant: String = "P1",
        timestampMs: Long = 1_000L,
        trialNumber: Int = 1,
        seed: Long = 42L,
        roundType: QuizRoundType = QuizRoundType.PRE,
        deviceModel: String = "Pixel 8"
    ): QuizRecord {
        val msg = HapticMessage(Urgency.MEDIUM, Direction.LEFT, Distance.MID, Confirm.NONE)
        return QuizRecord(
            participant = participant,
            timestampMs = timestampMs,
            roundType = roundType,
            trialCount = 10,
            feedbackShown = false,
            seed = seed,
            trialNumber = trialNumber,
            expected = msg,
            actual = msg,
            urgencyCorrect = true,
            directionCorrect = true,
            distanceCorrect = true,
            confirmCorrect = true,
            fullCorrect = true,
            replaysUsed = 0,
            environment = Environment.QUIET,
            tier = CapabilityTier.AMPLITUDE,
            forceFullStrength = false,
            deviceModel = deviceModel,
            holding = HoldingType.HAND,
            caseState = CaseState.ON,
            profile = UserProfile(),
            profileVersion = 1,
            id = id
        )
    }

    @Test
    fun mergeQuizRecords_dedupesByIdAndComputesUploadsAndDownloads() {
        val r1Local = sampleRecord(id = "roundA_t1", timestampMs = 100L, trialNumber = 1)
        val r2Local = sampleRecord(id = "roundA_t2", timestampMs = 200L, trialNumber = 2, deviceModel = "LocalPhone")
        val r2Cloud = sampleRecord(id = "roundA_t2", timestampMs = 200L, trialNumber = 2, deviceModel = "CloudPhone")
        val r3Cloud = sampleRecord(id = "roundB_t1", timestampMs = 300L, trialNumber = 1)

        val result = CloudSyncEngine.mergeQuizRecords(
            local = listOf(r1Local, r2Local),
            cloud = listOf(r2Cloud, r3Cloud)
        )

        assertEquals(listOf("roundA_t1", "roundA_t2", "roundB_t1"), result.mergedRecords.map { it.id })
        assertEquals(listOf("roundA_t1"), result.toUpload.map { it.id })
        assertTrue(result.shouldUpdateLocal)
        // Local remains source of truth on shared id
        assertEquals("LocalPhone", result.mergedRecords.first { it.id == "roundA_t2" }.deviceModel)
    }

    @Test
    fun mergeQuizRecords_removesDuplicatesAndReportsNoChangesWhenInSync() {
        val r1 = sampleRecord(id = "id_1", timestampMs = 10L)
        val r2 = sampleRecord(id = "id_2", timestampMs = 20L)

        val inSync = CloudSyncEngine.mergeQuizRecords(local = listOf(r1, r2), cloud = listOf(r1, r2))
        assertTrue(inSync.toUpload.isEmpty())
        assertFalse(inSync.shouldUpdateLocal)
        assertEquals(2, inSync.mergedRecords.size)

        val deduped = CloudSyncEngine.mergeQuizRecords(local = listOf(r1, r1, r2), cloud = listOf(r1, r2))
        assertEquals(2, deduped.mergedRecords.size)
        assertTrue(deduped.toUpload.isEmpty())
        assertTrue(deduped.shouldUpdateLocal)
    }

    @Test
    fun migrateLegacyRecords_assignsDeterministicUniqueIdsAndIsIdempotent() {
        val legacy1 = sampleRecord(id = "", participant = "P1", timestampMs = 5000L, trialNumber = 1)
        val legacy2 = sampleRecord(id = "", participant = "P1", timestampMs = 5000L, trialNumber = 1) // collision edge case
        val existing = sampleRecord(id = "custom_round_t3", participant = "P2", timestampMs = 6000L, trialNumber = 3)

        val firstPass = CloudSyncEngine.migrateLegacyRecords(listOf(legacy1, legacy2, existing))
        assertTrue(firstPass.migratedAny)
        assertEquals(3, firstPass.records.size)
        assertTrue(firstPass.records.all { it.id.isNotBlank() })
        assertEquals(3, firstPass.records.map { it.id }.toSet().size)
        assertEquals("custom_round_t3", firstPass.records[2].id)
        assertNotEquals(firstPass.records[0].id, firstPass.records[1].id)

        // Independent computation of legacy1 id must match
        assertEquals(CloudSyncEngine.deterministicLegacyRecordId(legacy1), firstPass.records[0].id)

        // Second pass must be a no-op
        val secondPass = CloudSyncEngine.migrateLegacyRecords(firstPass.records)
        assertFalse(secondPass.migratedAny)
        assertEquals(firstPass.records, secondPass.records)
    }

    @Test
    fun mergeDeviceCalibration_usesLastWriteWinsAndLocalTieBreaker() {
        val localOld = DeviceCalibrationSnapshot(amplitudeScale = 0.8f, hasCompletedCalibration = true, updatedAtMs = 100L)
        val cloudNew = DeviceCalibrationSnapshot(amplitudeScale = 1.2f, hasCompletedCalibration = true, updatedAtMs = 200L)

        val cloudWins = CloudSyncEngine.mergeDeviceCalibration(localOld, cloudNew)
        assertEquals(1.2f, cloudWins.winner.amplitudeScale, 1e-6f)
        assertTrue(cloudWins.shouldUpdateLocal)
        assertFalse(cloudWins.shouldUploadLocal)

        val localNew = localOld.copy(updatedAtMs = 300L)
        val localWins = CloudSyncEngine.mergeDeviceCalibration(localNew, cloudNew)
        assertEquals(0.8f, localWins.winner.amplitudeScale, 1e-6f)
        assertTrue(localWins.shouldUploadLocal)
        assertFalse(localWins.shouldUpdateLocal)

        val tie = CloudSyncEngine.mergeDeviceCalibration(localOld.copy(updatedAtMs = 200L), cloudNew)
        assertEquals(0.8f, tie.winner.amplitudeScale, 1e-6f)
        assertFalse(tie.shouldUploadLocal)
        assertFalse(tie.shouldUpdateLocal)

        val uncalibratedLocal = DeviceCalibrationSnapshot(amplitudeScale = 1.0f, hasCompletedCalibration = false, updatedAtMs = 0L)
        val noCloudUncalibrated = CloudSyncEngine.mergeDeviceCalibration(uncalibratedLocal, null)
        assertFalse(noCloudUncalibrated.shouldUploadLocal)
        assertFalse(noCloudUncalibrated.shouldUpdateLocal)
    }

    @Test
    fun mergeParticipantProfiles_usesLastWriteWinsPerLabel() {
        val p1Local = SyncedParticipantProfile("P1", ParticipantProfileState(speedScale = 1.1f, profileVersion = 2), updatedAtMs = 100L)
        val p1Cloud = SyncedParticipantProfile("P1", ParticipantProfileState(speedScale = 1.2f, profileVersion = 3), updatedAtMs = 250L)
        val p2Local = SyncedParticipantProfile("P2", ParticipantProfileState(tickDuration = 90, profileVersion = 2), updatedAtMs = 400L)
        val p2Cloud = SyncedParticipantProfile("P2", ParticipantProfileState(tickDuration = 70, profileVersion = 1), updatedAtMs = 200L)
        val p3CloudOnly = SyncedParticipantProfile("P3", ParticipantProfileState(repeatMessage = true, profileVersion = 2), updatedAtMs = 300L)
        val p4LocalOnly = SyncedParticipantProfile("P4", ParticipantProfileState(fieldGapOffset = 50, profileVersion = 2), updatedAtMs = 350L)

        val merged = CloudSyncEngine.mergeParticipantProfiles(
            local = mapOf("P1" to p1Local, "P2" to p2Local, "P4" to p4LocalOnly),
            cloud = mapOf("P1" to p1Cloud, "P2" to p2Cloud, "P3" to p3CloudOnly)
        )

        assertEquals(setOf("P1", "P2", "P3", "P4"), merged.merged.keys)
        assertEquals(1.2f, merged.merged.getValue("P1").state.speedScale, 1e-6f)
        assertEquals(90, merged.merged.getValue("P2").state.tickDuration)
        assertTrue(merged.merged.getValue("P3").state.repeatMessage)
        assertEquals(50, merged.merged.getValue("P4").state.fieldGapOffset)

        assertTrue(merged.shouldUpdateLocal)
        assertEquals(listOf("P2", "P4"), merged.toUpload.map { it.label })
    }
}
