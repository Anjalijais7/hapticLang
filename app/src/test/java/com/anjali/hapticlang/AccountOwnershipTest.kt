package com.anjali.hapticlang

import com.anjali.hapticlang.data.cloud.AccountOwnership
import com.anjali.hapticlang.data.cloud.AccountTransitionDecision
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.model.HapticMessage
import com.anjali.hapticlang.domain.model.Urgency
import com.anjali.hapticlang.domain.model.UserProfile
import com.anjali.hapticlang.domain.profile.AdaptationRecord
import com.anjali.hapticlang.domain.profile.ParticipantProfileState
import com.anjali.hapticlang.domain.quiz.CaseState
import com.anjali.hapticlang.domain.quiz.HoldingType
import com.anjali.hapticlang.domain.quiz.QuizRecord
import com.anjali.hapticlang.domain.quiz.QuizRoundType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountOwnershipTest {

    private fun sampleRecord(): QuizRecord {
        val msg = HapticMessage(Urgency.LOW, Direction.LEFT, Distance.FAR, Confirm.NONE)
        return QuizRecord(
            participant = "P1",
            timestampMs = 1_000L,
            roundType = QuizRoundType.PRE,
            trialCount = 10,
            feedbackShown = false,
            seed = 1L,
            trialNumber = 1,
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
            deviceModel = "TestPhone",
            holding = HoldingType.HAND,
            caseState = CaseState.OFF,
            profile = UserProfile()
        )
    }

    // --- decideAccountTransition tests ---

    @Test
    fun decideAccountTransition_sameOwner_returnsSyncNormally() {
        assertEquals(
            AccountTransitionDecision.SyncNormally,
            AccountOwnership.decideAccountTransition(
                ownerUid = "uid_A",
                signedInUid = "uid_A",
                hasLocalUserData = true
            )
        )
        assertEquals(
            AccountTransitionDecision.SyncNormally,
            AccountOwnership.decideAccountTransition(
                ownerUid = "uid_A",
                signedInUid = "uid_A",
                hasLocalUserData = false
            )
        )
    }

    @Test
    fun decideAccountTransition_nullOwnerWithGuestData_returnsAskAdoptOrDiscard() {
        assertEquals(
            AccountTransitionDecision.AskAdoptOrDiscard,
            AccountOwnership.decideAccountTransition(
                ownerUid = null,
                signedInUid = "uid_A",
                hasLocalUserData = true
            )
        )
        assertEquals(
            AccountTransitionDecision.AskAdoptOrDiscard,
            AccountOwnership.decideAccountTransition(
                ownerUid = "   ",
                signedInUid = "uid_A",
                hasLocalUserData = true
            )
        )
    }

    @Test
    fun decideAccountTransition_nullOwnerWithNoData_returnsNothingToDoThenSync() {
        assertEquals(
            AccountTransitionDecision.NothingToDoThenSync,
            AccountOwnership.decideAccountTransition(
                ownerUid = null,
                signedInUid = "uid_A",
                hasLocalUserData = false
            )
        )
    }

    @Test
    fun decideAccountTransition_differentOwner_returnsWipeThenDownload() {
        assertEquals(
            AccountTransitionDecision.WipeThenDownload,
            AccountOwnership.decideAccountTransition(
                ownerUid = "uid_A",
                signedInUid = "uid_B",
                hasLocalUserData = true
            )
        )
        assertEquals(
            AccountTransitionDecision.WipeThenDownload,
            AccountOwnership.decideAccountTransition(
                ownerUid = "uid_A",
                signedInUid = "uid_B",
                hasLocalUserData = false
            )
        )
    }

    // --- Upload guard tests ---

    @Test
    fun canUploadUserData_allowsOnlyExactUidMatch() {
        val ok = AccountOwnership.canUploadUserData(dataOwnerUid = "uid_A", signedInUid = "uid_A")
        assertTrue(ok.allowed)
        assertNull(ok.reason)
    }

    @Test
    fun canUploadUserData_refusesMismatchNullOrSignedOutWithReason() {
        val mismatch = AccountOwnership.canUploadUserData(dataOwnerUid = "uid_A", signedInUid = "uid_B")
        assertFalse(mismatch.allowed)
        assertTrue(mismatch.reason!!.contains("uid_A"))
        assertTrue(mismatch.reason!!.contains("uid_B"))

        val guestData = AccountOwnership.canUploadUserData(dataOwnerUid = null, signedInUid = "uid_B")
        assertFalse(guestData.allowed)
        assertTrue(guestData.reason!!.contains("guest"))

        val signedOut = AccountOwnership.canUploadUserData(dataOwnerUid = "uid_A", signedInUid = null)
        assertFalse(signedOut.allowed)
        assertTrue(signedOut.reason!!.contains("no user"))
    }

    // --- Migration logic tests ---

    @Test
    fun migrateDataOwnerUid_firstLaunchWhenSignedIn_setsOwnerWithoutDeleting() {
        val result = AccountOwnership.migrateDataOwnerUid(
            hasMigrated = false,
            existingOwnerUid = null,
            signedInUid = "uid_A"
        )
        assertEquals("uid_A", result.newOwnerUid)
        assertTrue(result.shouldMarkMigrated)
        assertTrue(result.shouldPersistOwner)
    }

    @Test
    fun migrateDataOwnerUid_firstLaunchWhenSignedOut_setsNullOwner() {
        val result = AccountOwnership.migrateDataOwnerUid(
            hasMigrated = false,
            existingOwnerUid = null,
            signedInUid = null
        )
        assertNull(result.newOwnerUid)
        assertTrue(result.shouldMarkMigrated)
        assertTrue(result.shouldPersistOwner)
    }

    @Test
    fun migrateDataOwnerUid_alreadyMigrated_isNoOpEvenIfSignedInUserDiffers() {
        val result = AccountOwnership.migrateDataOwnerUid(
            hasMigrated = true,
            existingOwnerUid = null,
            signedInUid = "uid_B"
        )
        assertNull(result.newOwnerUid)
        assertFalse(result.shouldMarkMigrated)
        assertFalse(result.shouldPersistOwner)
    }

    // --- Helper tests ---

    @Test
    fun hasLocalUserData_detectsRecordsOrModifiedProfilesOnly() {
        assertFalse(AccountOwnership.hasLocalUserData(emptyList(), emptyMap()))
        assertFalse(
            AccountOwnership.hasLocalUserData(
                emptyList(),
                mapOf("P1" to ParticipantProfileState())
            )
        )
        assertTrue(AccountOwnership.hasLocalUserData(listOf(sampleRecord()), emptyMap()))
        assertTrue(
            AccountOwnership.hasLocalUserData(
                emptyList(),
                mapOf("P1" to ParticipantProfileState(speedScale = 1.2f, profileVersion = 2))
            )
        )
        assertTrue(
            AccountOwnership.hasLocalUserData(
                emptyList(),
                mapOf(
                    "P1" to ParticipantProfileState(
                        adaptationHistory = listOf(
                            AdaptationRecord(
                                timestampMs = 1L,
                                roundType = QuizRoundType.POST,
                                urgencyAccuracy = 1.0,
                                directionAccuracy = 1.0,
                                distanceAccuracy = 1.0,
                                confirmAccuracy = 1.0,
                                reasons = emptyList(),
                                resultingVersion = 1
                            )
                        )
                    )
                )
            )
        )
    }

    @Test
    fun mayHaveUnsyncedData_checksLocalChangesAndSyncStatus() {
        assertFalse(
            AccountOwnership.mayHaveUnsyncedData(
                hasUnsyncedLocalChanges = true,
                hasLocalUserData = false,
                lastSyncSucceeded = false
            )
        )
        assertTrue(
            AccountOwnership.mayHaveUnsyncedData(
                hasUnsyncedLocalChanges = true,
                hasLocalUserData = true,
                lastSyncSucceeded = true
            )
        )
        assertTrue(
            AccountOwnership.mayHaveUnsyncedData(
                hasUnsyncedLocalChanges = false,
                hasLocalUserData = true,
                lastSyncSucceeded = false
            )
        )
        assertFalse(
            AccountOwnership.mayHaveUnsyncedData(
                hasUnsyncedLocalChanges = false,
                hasLocalUserData = true,
                lastSyncSucceeded = true
            )
        )
    }
}
