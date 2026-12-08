package com.anjali.hapticlang.data.cloud

import android.content.Context
import android.util.Log
import com.anjali.hapticlang.data.ProfileStore
import com.anjali.hapticlang.data.QuizStore
import com.anjali.hapticlang.domain.encode.HapticTimings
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
import com.anjali.hapticlang.domain.profile.ProfileValidator
import com.anjali.hapticlang.domain.quiz.CaseState
import com.anjali.hapticlang.domain.quiz.HoldingType
import com.anjali.hapticlang.domain.quiz.QuizRecord
import com.anjali.hapticlang.domain.quiz.QuizRoundType
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

sealed interface SyncState {
    data object Idle : SyncState
    data object Syncing : SyncState
    data class Synced(val lastSyncedAtMs: Long) : SyncState
    data object Offline : SyncState
    data class Error(val message: String) : SyncState
}

/**
 * Offline-first Cloud Firestore sync repository.
 * Local DataStore remains the source of truth; sync failures or offline mode never crash or block the app.
 */
class CloudSyncRepository(
    context: Context,
    private val authRepository: AuthRepository,
    private val quizStore: QuizStore,
    private val profileStore: ProfileStore
) {

    private val appContext = context.applicationContext
    private val firestore: FirebaseFirestore? = FirebaseBridge.getFirestoreOrNull(appContext)
    private val syncMutex = Mutex()

    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    val isConfigured: Boolean
        get() = authRepository.isConfigured && firestore != null

    fun isNetworkAvailable(): Boolean = FirebaseBridge.isNetworkAvailable(appContext)

    fun resetStatus() {
        _syncState.value = SyncState.Idle
    }

    suspend fun syncNow(): SyncState {
        val db = firestore ?: return _syncState.value
        if (authRepository.currentUser.value == null) {
            _syncState.value = SyncState.Idle
            return SyncState.Idle
        }

        // Ensure legacy local records always have deterministic IDs even when offline.
        runCatching { quizStore.migrateLegacyIdsIfNeeded() }

        if (!FirebaseBridge.isNetworkAvailable(appContext)) {
            _syncState.value = SyncState.Offline
            return SyncState.Offline
        }

        return syncMutex.withLock {
            // Re-check user and ownership inside mutex in case sign-out or account switch raced.
            val currentUser = authRepository.currentUser.value ?: run {
                _syncState.value = SyncState.Idle
                return@withLock SyncState.Idle
            }

            val initialPrefs = profileStore.getPreferencesSnapshot()
            val ownershipGuard = AccountOwnership.canUploadUserData(
                dataOwnerUid = initialPrefs.dataOwnerUid,
                signedInUid = currentUser.uid
            )
            if (!ownershipGuard.allowed) {
                val reason = ownershipGuard.reason
                    ?: "Upload blocked: local data owner does not match signed-in account."
                Log.w(TAG, reason)
                val errState = SyncState.Error("Sync paused: local data ownership mismatch.")
                _syncState.value = errState
                return@withLock errState
            }

            _syncState.value = SyncState.Syncing

            try {
                withTimeout(SYNC_TIMEOUT_MS) {
                    val userDoc = db.collection(COLLECTION_USERS).document(currentUser.uid)

                    // 1. Quiz records: fetch cloud, merge by stable id, upload missing, save new locally.
                    val localRecords = quizStore.getRecordsSnapshot()
                    val cloudRecordSnap = userDoc.collection(SUBCOLLECTION_QUIZ_RECORDS)
                        .get(Source.SERVER)
                        .await()
                    val cloudRecords = cloudRecordSnap.documents.mapNotNull(::docToQuizRecord)
                    val recordMerge = CloudSyncEngine.mergeQuizRecords(localRecords, cloudRecords)

                    if (recordMerge.shouldUpdateLocal) {
                        quizStore.replaceRecords(recordMerge.mergedRecords)
                    }

                    // 2. Device calibration (amplitudeScale) & participant adaptive profiles (last-write-wins).
                    val prefs = profileStore.getPreferencesSnapshot()

                    val deviceDocRef = userDoc.collection(SUBCOLLECTION_SETTINGS).document(DOC_DEVICE)
                    val cloudDeviceSnap = deviceDocRef.get(Source.SERVER).await()
                    val cloudDevice = docToDeviceCalibration(cloudDeviceSnap)
                    val localDevice = DeviceCalibrationSnapshot(
                        amplitudeScale = prefs.amplitudeScale,
                        hasCompletedCalibration = prefs.hasCompletedCalibration,
                        updatedAtMs = prefs.deviceSettingsUpdatedAtMs
                    )
                    val deviceMerge = CloudSyncEngine.mergeDeviceCalibration(localDevice, cloudDevice)

                    val cloudProfilesSnap = userDoc.collection(SUBCOLLECTION_PARTICIPANT_PROFILES)
                        .get(Source.SERVER)
                        .await()
                    val cloudProfiles = cloudProfilesSnap.documents
                        .mapNotNull(::docToParticipantProfile)
                        .associateBy { it.label }
                    val localProfiles = prefs.participantProfiles.mapValues { (label, state) ->
                        SyncedParticipantProfile(
                            label = label,
                            state = state,
                            updatedAtMs = prefs.participantUpdatedAtMs[label] ?: 0L
                        )
                    }
                    val profilesMerge = CloudSyncEngine.mergeParticipantProfiles(localProfiles, cloudProfiles)

                    if (deviceMerge.shouldUpdateLocal || profilesMerge.shouldUpdateLocal) {
                        profileStore.applyCloudSyncUpdates(
                            deviceCalibration = if (deviceMerge.shouldUpdateLocal) deviceMerge.winner else null,
                            mergedProfiles = if (profilesMerge.shouldUpdateLocal) profilesMerge.merged else null
                        )
                    }

                    // Re-verify ownership right before committing any cloud writes.
                    val uploadRecheck = AccountOwnership.canUploadUserData(
                        dataOwnerUid = profileStore.getPreferencesSnapshot().dataOwnerUid,
                        signedInUid = authRepository.currentUser.value?.uid
                    )
                    if (!uploadRecheck.allowed) {
                        val reason = uploadRecheck.reason
                            ?: "Upload aborted: local data owner changed before upload."
                        Log.w(TAG, reason)
                        throw IllegalStateException(reason)
                    }

                    // 3. Batch all cloud uploads in chunks of <= 400 operations.
                    val writeOps = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
                    val recordsCol = userDoc.collection(SUBCOLLECTION_QUIZ_RECORDS)
                    for (record in recordMerge.toUpload) {
                        val docId = CloudSyncEngine.sanitizeDocId(record.id)
                        writeOps.add(recordsCol.document(docId) to quizRecordToMap(record))
                    }
                    if (deviceMerge.shouldUploadLocal) {
                        writeOps.add(deviceDocRef to deviceCalibrationToMap(deviceMerge.winner))
                    }
                    val profilesCol = userDoc.collection(SUBCOLLECTION_PARTICIPANT_PROFILES)
                    for (profile in profilesMerge.toUpload) {
                        val docId = CloudSyncEngine.sanitizeDocId(profile.label)
                        writeOps.add(profilesCol.document(docId) to participantProfileToMap(profile))
                    }

                    if (writeOps.isNotEmpty()) {
                        writeOps.chunked(MAX_BATCH_SIZE).forEach { chunk ->
                            val batch = db.batch()
                            for ((ref, data) in chunk) {
                                batch.set(ref, data)
                            }
                            batch.commit().await()
                        }
                    }

                    // Ensure root user doc exists cleanly if we wrote subcollections.
                    if (writeOps.isNotEmpty()) {
                        userDoc.set(
                            mapOf("updatedAtMs" to System.currentTimeMillis())
                        ).await()
                    }
                }

                profileStore.markHasUnsyncedUserData(false)
                val syncedState = SyncState.Synced(System.currentTimeMillis())
                _syncState.value = syncedState
                syncedState
            } catch (t: Throwable) {
                if (t is CancellationException && t !is TimeoutCancellationException) throw t
                val failedState = mapSyncFailure(t)
                _syncState.value = failedState
                failedState
            }
        }
    }

    /**
     * Deletes all documents in quizRecords, settings, and participantProfiles subcollections
     * plus users/{uid} in Firestore, leaving local DataStore intact.
     */
    suspend fun deleteCloudData(): Result<Unit> {
        val db = firestore
            ?: return Result.failure(IllegalStateException("Cloud sync isn't set up in this build."))
        val user = authRepository.currentUser.value
            ?: return Result.failure(IllegalStateException("Sign in to delete cloud data."))

        if (!FirebaseBridge.isNetworkAvailable(appContext)) {
            _syncState.value = SyncState.Offline
            return Result.failure(IllegalStateException("No internet connection. Connect and try again."))
        }

        return syncMutex.withLock {
            _syncState.value = SyncState.Syncing
            try {
                withTimeout(SYNC_TIMEOUT_MS) {
                    val userDoc = db.collection(COLLECTION_USERS).document(user.uid)
                    val refsToDelete = mutableListOf<DocumentReference>()

                    val subcollections = listOf(
                        SUBCOLLECTION_QUIZ_RECORDS,
                        SUBCOLLECTION_SETTINGS,
                        SUBCOLLECTION_PARTICIPANT_PROFILES
                    )
                    for (sub in subcollections) {
                        val snap = userDoc.collection(sub).get(Source.SERVER).await()
                        for (doc in snap.documents) {
                            refsToDelete.add(doc.reference)
                        }
                    }
                    refsToDelete.add(userDoc)

                    refsToDelete.chunked(MAX_BATCH_SIZE).forEach { chunk ->
                        val batch = db.batch()
                        for (ref in chunk) {
                            batch.delete(ref)
                        }
                        batch.commit().await()
                    }
                }
                val hasUserData = AccountOwnership.hasLocalUserData(
                    records = quizStore.getRecordsSnapshot(),
                    profiles = profileStore.getPreferencesSnapshot().participantProfiles
                )
                profileStore.markHasUnsyncedUserData(hasUserData)
                _syncState.value = SyncState.Idle
                Result.success(Unit)
            } catch (t: Throwable) {
                if (t is CancellationException && t !is TimeoutCancellationException) throw t
                val state = mapSyncFailure(t)
                _syncState.value = state
                val msg = when (state) {
                    SyncState.Offline -> "No internet connection. Could not delete cloud data right now."
                    is SyncState.Error -> state.message
                    else -> "Could not delete cloud data right now."
                }
                Result.failure(IllegalStateException(msg, t))
            }
        }
    }

    private fun mapSyncFailure(t: Throwable): SyncState = when (t) {
        is TimeoutCancellationException,
        is FirebaseNetworkException -> SyncState.Offline
        is FirebaseFirestoreException -> when (t.code) {
            FirebaseFirestoreException.Code.UNAVAILABLE,
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> SyncState.Offline
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                SyncState.Error("Cloud permission denied. Check Firestore security rules.")
            FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                SyncState.Error("Session expired. Please sign in again.")
            else -> SyncState.Error("Sync paused: ${t.localizedMessage ?: "Cloud error"}")
        }
        else -> SyncState.Error("Sync paused: ${t.localizedMessage ?: "Unexpected error"}")
    }

    private fun quizRecordToMap(r: QuizRecord): Map<String, Any> = mapOf(
        "id" to r.id,
        "participant" to r.participant,
        "timestampMs" to r.timestampMs,
        "roundType" to r.roundType.name,
        "trialCount" to r.trialCount,
        "feedbackShown" to r.feedbackShown,
        "seed" to r.seed,
        "trialNumber" to r.trialNumber,
        "expected" to messageToMap(r.expected),
        "actual" to messageToMap(r.actual),
        "urgencyCorrect" to r.urgencyCorrect,
        "directionCorrect" to r.directionCorrect,
        "distanceCorrect" to r.distanceCorrect,
        "confirmCorrect" to r.confirmCorrect,
        "fullCorrect" to r.fullCorrect,
        "replaysUsed" to r.replaysUsed,
        "environment" to r.environment.name,
        "tier" to r.tier.name,
        "forceFullStrength" to r.forceFullStrength,
        "deviceModel" to r.deviceModel,
        "holding" to r.holding.name,
        "caseState" to r.caseState.name,
        "profile" to profileToMap(r.profile),
        "profileVersion" to r.profileVersion
    )

    private fun docToQuizRecord(doc: DocumentSnapshot): QuizRecord? = runCatching {
        val expectedMap = doc.get("expected") as? Map<*, *> ?: return null
        val actualMap = doc.get("actual") as? Map<*, *> ?: return null
        val profileMap = doc.get("profile") as? Map<*, *> ?: return null

        val expected = mapToMessage(expectedMap)
        val actual = mapToMessage(actualMap)
        val id = (doc.getString("id") ?: doc.id).trim()

        QuizRecord(
            participant = doc.getString("participant") ?: return null,
            timestampMs = doc.getLong("timestampMs") ?: return null,
            roundType = QuizRoundType.valueOf(doc.getString("roundType") ?: return null),
            trialCount = (doc.getLong("trialCount") ?: 10L).toInt(),
            feedbackShown = doc.getBoolean("feedbackShown") ?: false,
            seed = doc.getLong("seed") ?: 0L,
            trialNumber = (doc.getLong("trialNumber") ?: return null).toInt(),
            expected = expected,
            actual = actual,
            urgencyCorrect = doc.getBoolean("urgencyCorrect") ?: (expected.urgency == actual.urgency),
            directionCorrect = doc.getBoolean("directionCorrect") ?: (expected.direction == actual.direction),
            distanceCorrect = doc.getBoolean("distanceCorrect") ?: (expected.distance == actual.distance),
            confirmCorrect = doc.getBoolean("confirmCorrect") ?: (expected.confirm == actual.confirm),
            fullCorrect = doc.getBoolean("fullCorrect") ?: (expected == actual),
            replaysUsed = (doc.getLong("replaysUsed") ?: 0L).toInt(),
            environment = Environment.valueOf(doc.getString("environment") ?: return null),
            tier = CapabilityTier.valueOf(doc.getString("tier") ?: return null),
            forceFullStrength = doc.getBoolean("forceFullStrength") ?: false,
            deviceModel = doc.getString("deviceModel") ?: "Unknown",
            holding = HoldingType.valueOf(doc.getString("holding") ?: return null),
            caseState = CaseState.valueOf(doc.getString("caseState") ?: return null),
            profile = mapToProfile(profileMap),
            profileVersion = (doc.getLong("profileVersion") ?: 1L).toInt(),
            id = id
        )
    }.getOrNull()

    private fun messageToMap(m: HapticMessage): Map<String, Any> = mapOf(
        "urgency" to m.urgency.name,
        "direction" to m.direction.name,
        "distance" to m.distance.name,
        "confirm" to m.confirm.name
    )

    private fun mapToMessage(map: Map<*, *>): HapticMessage = HapticMessage(
        urgency = Urgency.valueOf(map["urgency"] as String),
        direction = Direction.valueOf(map["direction"] as String),
        distance = Distance.valueOf(map["distance"] as String),
        confirm = Confirm.valueOf(map["confirm"] as String)
    )

    private fun profileToMap(p: UserProfile): Map<String, Any> = mapOf(
        "speedScale" to p.speedScale.toDouble(),
        "fieldGapOffset" to p.fieldGapOffset,
        "tickDuration" to p.tickDuration,
        "amplitudeScale" to p.amplitudeScale.toDouble(),
        "repeatMessage" to p.repeatMessage
    )

    private fun mapToProfile(map: Map<*, *>): UserProfile = ProfileValidator.clamp(
        UserProfile(
            speedScale = ((map["speedScale"] as? Number)?.toFloat()) ?: 1.0f,
            fieldGapOffset = ((map["fieldGapOffset"] as? Number)?.toInt()) ?: 0,
            tickDuration = ((map["tickDuration"] as? Number)?.toInt()) ?: HapticTimings.TICK,
            amplitudeScale = ((map["amplitudeScale"] as? Number)?.toFloat()) ?: 1.0f,
            repeatMessage = (map["repeatMessage"] as? Boolean) ?: false
        )
    )

    private fun deviceCalibrationToMap(snapshot: DeviceCalibrationSnapshot): Map<String, Any> = mapOf(
        "amplitudeScale" to snapshot.amplitudeScale.toDouble(),
        "hasCompletedCalibration" to snapshot.hasCompletedCalibration,
        "updatedAtMs" to snapshot.updatedAtMs
    )

    private fun docToDeviceCalibration(doc: DocumentSnapshot): DeviceCalibrationSnapshot? {
        if (!doc.exists()) return null
        val scale = (doc.getDouble("amplitudeScale") ?: return null).toFloat()
        val clamped = ProfileValidator.clamp(UserProfile(amplitudeScale = scale)).amplitudeScale
        val completed = doc.getBoolean("hasCompletedCalibration") ?: true
        val updatedAtMs = doc.getLong("updatedAtMs") ?: 0L
        return DeviceCalibrationSnapshot(
            amplitudeScale = clamped,
            hasCompletedCalibration = completed,
            updatedAtMs = updatedAtMs
        )
    }

    private fun participantProfileToMap(profile: SyncedParticipantProfile): Map<String, Any> {
        val state = profile.state
        val adaptationsList = state.adaptationHistory
            .takeLast(ProfileStore.MAX_HISTORY_SIZE)
            .map { record ->
                mapOf(
                    "timestampMs" to record.timestampMs,
                    "roundType" to record.roundType.name,
                    "urgencyAccuracy" to record.urgencyAccuracy,
                    "directionAccuracy" to record.directionAccuracy,
                    "distanceAccuracy" to record.distanceAccuracy,
                    "confirmAccuracy" to record.confirmAccuracy,
                    "reasons" to record.reasons,
                    "resultingVersion" to record.resultingVersion
                )
            }
        return mapOf(
            "label" to profile.label,
            "speedScale" to state.speedScale.toDouble(),
            "fieldGapOffset" to state.fieldGapOffset,
            "tickDuration" to state.tickDuration,
            "repeatMessage" to state.repeatMessage,
            "profileVersion" to state.profileVersion,
            "updatedAtMs" to profile.updatedAtMs,
            "adaptations" to adaptationsList
        )
    }

    private fun docToParticipantProfile(doc: DocumentSnapshot): SyncedParticipantProfile? = runCatching {
        val label = ProfileStore.normalizeLabel(doc.getString("label") ?: doc.id)
        val clamped = ProfileValidator.clamp(
            UserProfile(
                speedScale = (doc.getDouble("speedScale") ?: 1.0).toFloat(),
                fieldGapOffset = (doc.getLong("fieldGapOffset") ?: 0L).toInt(),
                tickDuration = (doc.getLong("tickDuration") ?: HapticTimings.TICK.toLong()).toInt(),
                amplitudeScale = 1.0f,
                repeatMessage = doc.getBoolean("repeatMessage") ?: false
            )
        )
        val rawAdaptations = doc.get("adaptations") as? List<*> ?: emptyList<Any>()
        val history = rawAdaptations.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            runCatching {
                val reasonsRaw = m["reasons"] as? List<*> ?: emptyList<Any>()
                val reasons = reasonsRaw.mapNotNull { it as? String }
                AdaptationRecord(
                    timestampMs = (m["timestampMs"] as Number).toLong(),
                    roundType = QuizRoundType.valueOf(m["roundType"] as String),
                    urgencyAccuracy = (m["urgencyAccuracy"] as Number).toDouble(),
                    directionAccuracy = (m["directionAccuracy"] as Number).toDouble(),
                    distanceAccuracy = (m["distanceAccuracy"] as Number).toDouble(),
                    confirmAccuracy = (m["confirmAccuracy"] as Number).toDouble(),
                    reasons = reasons,
                    resultingVersion = (m["resultingVersion"] as? Number)?.toInt() ?: 1
                )
            }.getOrNull()
        }.takeLast(ProfileStore.MAX_HISTORY_SIZE)

        SyncedParticipantProfile(
            label = label,
            state = ParticipantProfileState(
                speedScale = clamped.speedScale,
                fieldGapOffset = clamped.fieldGapOffset,
                tickDuration = clamped.tickDuration,
                repeatMessage = clamped.repeatMessage,
                profileVersion = (doc.getLong("profileVersion") ?: 1L).toInt().coerceAtLeast(1),
                adaptationHistory = history
            ),
            updatedAtMs = doc.getLong("updatedAtMs") ?: 0L
        )
    }.getOrNull()

    companion object {
        private const val TAG = "CloudSyncRepository"
        private const val COLLECTION_USERS = "users"
        private const val SUBCOLLECTION_QUIZ_RECORDS = "quizRecords"
        private const val SUBCOLLECTION_SETTINGS = "settings"
        private const val SUBCOLLECTION_PARTICIPANT_PROFILES = "participantProfiles"
        private const val DOC_DEVICE = "device"
        private const val MAX_BATCH_SIZE = 400
        private const val SYNC_TIMEOUT_MS = 15_000L
    }
}
