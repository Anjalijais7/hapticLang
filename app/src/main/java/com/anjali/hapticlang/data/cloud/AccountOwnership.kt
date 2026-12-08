package com.anjali.hapticlang.data.cloud

import com.anjali.hapticlang.domain.profile.ParticipantProfileState
import com.anjali.hapticlang.domain.quiz.QuizRecord

sealed interface AccountTransitionDecision {
    data object SyncNormally : AccountTransitionDecision
    data object AskAdoptOrDiscard : AccountTransitionDecision
    data object NothingToDoThenSync : AccountTransitionDecision
    data object WipeThenDownload : AccountTransitionDecision
}

data class OwnershipMigrationResult(
    val newOwnerUid: String?,
    val shouldMarkMigrated: Boolean,
    val shouldPersistOwner: Boolean
)

data class UploadGuardResult(
    val allowed: Boolean,
    val reason: String?
)

/**
 * Pure-Kotlin ownership, migration, account-transition, and upload-guard logic.
 * Contains zero Android or Firebase dependencies so every branch can be unit-tested on JVM.
 */
object AccountOwnership {

    fun normalizeUid(uid: String?): String? =
        uid?.trim()?.takeIf { it.isNotEmpty() }

    fun hasLocalUserData(
        records: List<QuizRecord>,
        profiles: Map<String, ParticipantProfileState>
    ): Boolean {
        if (records.isNotEmpty()) return true
        val defaultState = ParticipantProfileState()
        return profiles.values.any { state ->
            state != defaultState || state.adaptationHistory.isNotEmpty()
        }
    }

    /**
     * Decides what to do with local user data (quiz records, participant profiles, adaptation history)
     * when a user signs in or signs up as [signedInUid].
     */
    fun decideAccountTransition(
        ownerUid: String?,
        signedInUid: String,
        hasLocalUserData: Boolean
    ): AccountTransitionDecision {
        val owner = normalizeUid(ownerUid)
        val signedIn = normalizeUid(signedInUid)
        if (signedIn == null) {
            return AccountTransitionDecision.WipeThenDownload
        }
        return when {
            owner == signedIn -> AccountTransitionDecision.SyncNormally
            owner == null && hasLocalUserData -> AccountTransitionDecision.AskAdoptOrDiscard
            owner == null && !hasLocalUserData -> AccountTransitionDecision.NothingToDoThenSync
            else -> AccountTransitionDecision.WipeThenDownload
        }
    }

    /**
     * First-launch ownership migration for existing installs:
     * if a user is already signed in, links existing data to that uid; otherwise sets null.
     * Never deletes any data and runs only once ([hasMigrated] == false).
     */
    fun migrateDataOwnerUid(
        hasMigrated: Boolean,
        existingOwnerUid: String?,
        signedInUid: String?
    ): OwnershipMigrationResult {
        if (hasMigrated) {
            return OwnershipMigrationResult(
                newOwnerUid = normalizeUid(existingOwnerUid),
                shouldMarkMigrated = false,
                shouldPersistOwner = false
            )
        }
        val resolvedOwner = normalizeUid(signedInUid)
        return OwnershipMigrationResult(
            newOwnerUid = resolvedOwner,
            shouldMarkMigrated = true,
            shouldPersistOwner = true
        )
    }

    /**
     * Guard checked before any cloud sync or upload:
     * refuses to upload when [dataOwnerUid] does not match [signedInUid].
     */
    fun canUploadUserData(
        dataOwnerUid: String?,
        signedInUid: String?
    ): UploadGuardResult {
        val owner = normalizeUid(dataOwnerUid)
        val signedIn = normalizeUid(signedInUid)
        return when {
            signedIn == null -> UploadGuardResult(
                allowed = false,
                reason = "Upload blocked: no user is currently signed in."
            )
            owner == null -> UploadGuardResult(
                allowed = false,
                reason = "Upload blocked: local data has no owner (guest data) while signed in as $signedIn."
            )
            owner != signedIn -> UploadGuardResult(
                allowed = false,
                reason = "Upload blocked: local dataOwnerUid ($owner) does not match signed-in uid ($signedIn)."
            )
            else -> UploadGuardResult(allowed = true, reason = null)
        }
    }

    /**
     * Returns true when signing out offline or after a failed final sync could lose un-uploaded user data.
     */
    fun mayHaveUnsyncedData(
        hasUnsyncedLocalChanges: Boolean,
        hasLocalUserData: Boolean,
        lastSyncSucceeded: Boolean
    ): Boolean {
        if (!hasLocalUserData) return false
        return hasUnsyncedLocalChanges || !lastSyncSucceeded
    }
}
