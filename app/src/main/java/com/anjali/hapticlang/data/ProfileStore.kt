package com.anjali.hapticlang.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.anjali.hapticlang.data.cloud.AccountOwnership
import com.anjali.hapticlang.data.cloud.DeviceCalibrationSnapshot
import com.anjali.hapticlang.data.cloud.SyncedParticipantProfile
import com.anjali.hapticlang.domain.encode.HapticTimings
import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.model.UserProfile
import com.anjali.hapticlang.domain.profile.AdaptationRecord
import com.anjali.hapticlang.domain.profile.ParticipantProfileState
import com.anjali.hapticlang.domain.profile.ProfileValidator
import com.anjali.hapticlang.domain.quiz.QuizRoundType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.profileDataStore by preferencesDataStore(name = "hapticlang_profile")

data class StoredPreferences(
    val activeParticipant: String = ProfileStore.DEFAULT_PARTICIPANT,
    val amplitudeScale: Float = 1.0f,
    val deviceSettingsUpdatedAtMs: Long = 0L,
    val environment: Environment = Environment.QUIET,
    val forceFullStrength: Boolean = false,
    val hasCompletedCalibration: Boolean = false,
    val hasSeenVibrationHint: Boolean = false,
    val hasSeenWelcome: Boolean = false,
    val welcomeChoice: WelcomeChoice = WelcomeChoice.NONE,
    val dataOwnerUid: String? = null,
    val hasMigratedDataOwner: Boolean = false,
    val hasUnsyncedUserData: Boolean = false,
    val participantProfiles: Map<String, ParticipantProfileState> = emptyMap(),
    val participantUpdatedAtMs: Map<String, Long> = emptyMap()
) {
    val activeParticipantState: ParticipantProfileState
        get() = participantProfiles[activeParticipant] ?: ParticipantProfileState()

    val activeUserProfile: UserProfile
        get() = activeParticipantState.toUserProfile(deviceAmplitudeScale = amplitudeScale)
}

/**
 * DataStore Preferences persistence for device-wide settings (amplitudeScale, environment,
 * calibration, forceFullStrength) and per-participant adaptive profiles + adaptation history.
 */
class ProfileStore(private val context: Context) {

    private object Keys {
        val AMPLITUDE_SCALE = floatPreferencesKey("amplitude_scale")
        val DEVICE_SETTINGS_UPDATED_AT_MS = longPreferencesKey("device_settings_updated_at_ms")
        val ENVIRONMENT = stringPreferencesKey("environment")
        val FORCE_FULL_STRENGTH = booleanPreferencesKey("force_full_strength")
        val HAS_COMPLETED_CALIBRATION = booleanPreferencesKey("has_completed_calibration")
        val HAS_SEEN_VIBRATION_HINT = booleanPreferencesKey("has_seen_vibration_hint")
        val HAS_SEEN_WELCOME = booleanPreferencesKey("has_seen_welcome")
        val WELCOME_CHOICE = stringPreferencesKey("welcome_choice")
        val DATA_OWNER_UID = stringPreferencesKey("data_owner_uid")
        val HAS_MIGRATED_DATA_OWNER = booleanPreferencesKey("has_migrated_data_owner")
        val HAS_UNSYNCED_USER_DATA = booleanPreferencesKey("has_unsynced_user_data")
        val ACTIVE_PARTICIPANT = stringPreferencesKey("active_participant")
        val PARTICIPANT_PROFILES_JSON = stringPreferencesKey("participant_profiles_json")

        // Legacy single-profile keys kept for seamless migration to participant "P1".
        val LEGACY_SPEED_SCALE = floatPreferencesKey("speed_scale")
        val LEGACY_FIELD_GAP_OFFSET = intPreferencesKey("field_gap_offset")
        val LEGACY_TICK_DURATION = intPreferencesKey("tick_duration")
        val LEGACY_REPEAT_MESSAGE = booleanPreferencesKey("repeat_message")
    }

    private data class DecodedProfileEntry(
        val state: ParticipantProfileState,
        val updatedAtMs: Long
    )

    val preferences: Flow<StoredPreferences> = context.profileDataStore.data.map { prefs ->
        val activeLabel = normalizeLabel(prefs[Keys.ACTIVE_PARTICIPANT])
        val ampScale = ProfileValidator.clamp(
            UserProfile(amplitudeScale = prefs[Keys.AMPLITUDE_SCALE] ?: 1.0f)
        ).amplitudeScale

        val parsedEntries = decodeParticipantEntries(prefs[Keys.PARTICIPANT_PROFILES_JSON]).toMutableMap()
        if (parsedEntries.isEmpty() && prefs.contains(Keys.LEGACY_SPEED_SCALE)) {
            val defaults = ProfileValidator.defaultProfile()
            val clampedLegacy = ProfileValidator.clamp(
                UserProfile(
                    speedScale = prefs[Keys.LEGACY_SPEED_SCALE] ?: defaults.speedScale,
                    fieldGapOffset = prefs[Keys.LEGACY_FIELD_GAP_OFFSET] ?: defaults.fieldGapOffset,
                    tickDuration = prefs[Keys.LEGACY_TICK_DURATION] ?: defaults.tickDuration,
                    amplitudeScale = ampScale,
                    repeatMessage = prefs[Keys.LEGACY_REPEAT_MESSAGE] ?: defaults.repeatMessage
                )
            )
            parsedEntries[DEFAULT_PARTICIPANT] = DecodedProfileEntry(
                state = ParticipantProfileState(
                    speedScale = clampedLegacy.speedScale,
                    fieldGapOffset = clampedLegacy.fieldGapOffset,
                    tickDuration = clampedLegacy.tickDuration,
                    repeatMessage = clampedLegacy.repeatMessage,
                    profileVersion = 1
                ),
                updatedAtMs = 0L
            )
        }

        StoredPreferences(
            activeParticipant = activeLabel,
            amplitudeScale = ampScale,
            deviceSettingsUpdatedAtMs = prefs[Keys.DEVICE_SETTINGS_UPDATED_AT_MS] ?: 0L,
            environment = ProfileValidator.parseEnvironment(prefs[Keys.ENVIRONMENT]),
            forceFullStrength = prefs[Keys.FORCE_FULL_STRENGTH] ?: false,
            hasCompletedCalibration = prefs[Keys.HAS_COMPLETED_CALIBRATION] ?: false,
            hasSeenVibrationHint = prefs[Keys.HAS_SEEN_VIBRATION_HINT] ?: false,
            hasSeenWelcome = prefs[Keys.HAS_SEEN_WELCOME] ?: false,
            welcomeChoice = WelcomeChoice.fromStorage(prefs[Keys.WELCOME_CHOICE]),
            dataOwnerUid = AccountOwnership.normalizeUid(prefs[Keys.DATA_OWNER_UID]),
            hasMigratedDataOwner = prefs[Keys.HAS_MIGRATED_DATA_OWNER] ?: false,
            hasUnsyncedUserData = prefs[Keys.HAS_UNSYNCED_USER_DATA] ?: false,
            participantProfiles = parsedEntries.mapValues { it.value.state },
            participantUpdatedAtMs = parsedEntries.mapValues { it.value.updatedAtMs }
        )
    }

    suspend fun getPreferencesSnapshot(): StoredPreferences = preferences.first()

    suspend fun saveEnvironment(environment: Environment) {
        context.profileDataStore.edit { prefs ->
            prefs[Keys.ENVIRONMENT] = environment.name
        }
    }

    suspend fun saveForceFullStrength(enabled: Boolean) {
        context.profileDataStore.edit { prefs ->
            prefs[Keys.FORCE_FULL_STRENGTH] = enabled
        }
    }

    suspend fun saveCalibration(amplitudeScale: Float, updatedAtMs: Long = System.currentTimeMillis()) {
        val clamped = ProfileValidator.clamp(
            UserProfile(amplitudeScale = amplitudeScale)
        ).amplitudeScale
        context.profileDataStore.edit { prefs ->
            prefs[Keys.AMPLITUDE_SCALE] = clamped
            prefs[Keys.DEVICE_SETTINGS_UPDATED_AT_MS] = updatedAtMs
            prefs[Keys.HAS_COMPLETED_CALIBRATION] = true
        }
    }

    suspend fun dismissVibrationHint() {
        context.profileDataStore.edit { prefs ->
            prefs[Keys.HAS_SEEN_VIBRATION_HINT] = true
        }
    }

    suspend fun saveWelcomeChoice(choice: WelcomeChoice) {
        context.profileDataStore.edit { prefs ->
            prefs[Keys.HAS_SEEN_WELCOME] = true
            prefs[Keys.WELCOME_CHOICE] = choice.name
        }
    }

    suspend fun resetWelcomeFlag() {
        context.profileDataStore.edit { prefs ->
            prefs[Keys.HAS_SEEN_WELCOME] = false
            prefs[Keys.WELCOME_CHOICE] = WelcomeChoice.NONE.name
        }
    }

    suspend fun selectParticipant(label: String) {
        val normalized = normalizeLabel(label)
        context.profileDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_PARTICIPANT] = normalized
        }
    }

    suspend fun saveParticipantAdaptation(
        label: String,
        updatedProfile: UserProfile,
        newVersion: Int,
        record: AdaptationRecord,
        updatedAtMs: Long = record.timestampMs
    ) {
        val normalized = normalizeLabel(label)
        val clamped = ProfileValidator.clamp(updatedProfile)
        context.profileDataStore.edit { prefs ->
            val currentMap = decodeParticipantEntries(prefs[Keys.PARTICIPANT_PROFILES_JSON]).toMutableMap()
            val previousState = currentMap[normalized]?.state ?: ParticipantProfileState()
            val nextHistory = (previousState.adaptationHistory + record).takeLast(MAX_HISTORY_SIZE)
            currentMap[normalized] = DecodedProfileEntry(
                state = ParticipantProfileState(
                    speedScale = clamped.speedScale,
                    fieldGapOffset = clamped.fieldGapOffset,
                    tickDuration = clamped.tickDuration,
                    repeatMessage = clamped.repeatMessage,
                    profileVersion = newVersion,
                    adaptationHistory = nextHistory
                ),
                updatedAtMs = updatedAtMs
            )
            prefs[Keys.ACTIVE_PARTICIPANT] = normalized
            prefs[Keys.PARTICIPANT_PROFILES_JSON] = encodeParticipantEntries(currentMap)
            prefs[Keys.HAS_UNSYNCED_USER_DATA] = true
        }
    }

    suspend fun resetParticipantProfile(label: String, updatedAtMs: Long = System.currentTimeMillis()) {
        val normalized = normalizeLabel(label)
        context.profileDataStore.edit { prefs ->
            val currentMap = decodeParticipantEntries(prefs[Keys.PARTICIPANT_PROFILES_JSON]).toMutableMap()
            currentMap[normalized] = DecodedProfileEntry(
                state = ParticipantProfileState(),
                updatedAtMs = updatedAtMs
            )
            prefs[Keys.PARTICIPANT_PROFILES_JSON] = encodeParticipantEntries(currentMap)
            prefs[Keys.HAS_UNSYNCED_USER_DATA] = true
            if (normalized == DEFAULT_PARTICIPANT) {
                prefs.remove(Keys.LEGACY_SPEED_SCALE)
                prefs.remove(Keys.LEGACY_FIELD_GAP_OFFSET)
                prefs.remove(Keys.LEGACY_TICK_DURATION)
                prefs.remove(Keys.LEGACY_REPEAT_MESSAGE)
            }
        }
    }

    suspend fun migrateDataOwnerIfNeeded(signedInUid: String?, hasQuizRecords: Boolean) {
        context.profileDataStore.edit { prefs ->
            val hasMigrated = prefs[Keys.HAS_MIGRATED_DATA_OWNER] ?: false
            val existingOwner = prefs[Keys.DATA_OWNER_UID]
            val result = AccountOwnership.migrateDataOwnerUid(
                hasMigrated = hasMigrated,
                existingOwnerUid = existingOwner,
                signedInUid = signedInUid
            )
            if (result.shouldPersistOwner) {
                if (result.newOwnerUid != null) {
                    prefs[Keys.DATA_OWNER_UID] = result.newOwnerUid
                    val hasProfileData = decodeParticipantEntries(prefs[Keys.PARTICIPANT_PROFILES_JSON]).isNotEmpty() ||
                        prefs.contains(Keys.LEGACY_SPEED_SCALE)
                    if (hasQuizRecords || hasProfileData) {
                        prefs[Keys.HAS_UNSYNCED_USER_DATA] = true
                    }
                } else {
                    prefs.remove(Keys.DATA_OWNER_UID)
                }
            }
            if (result.shouldMarkMigrated) {
                prefs[Keys.HAS_MIGRATED_DATA_OWNER] = true
            }
        }
    }

    suspend fun setDataOwnerUid(uid: String?) {
        val normalized = AccountOwnership.normalizeUid(uid)
        context.profileDataStore.edit { prefs ->
            if (normalized != null) {
                prefs[Keys.DATA_OWNER_UID] = normalized
            } else {
                prefs.remove(Keys.DATA_OWNER_UID)
            }
        }
    }

    suspend fun markHasUnsyncedUserData(hasUnsynced: Boolean) {
        context.profileDataStore.edit { prefs ->
            prefs[Keys.HAS_UNSYNCED_USER_DATA] = hasUnsynced
        }
    }

    /**
     * Clears only user data (participant profiles, adaptation history, active participant, legacy profile keys)
     * and sets `dataOwnerUid` to [newOwnerUid]. Device settings remain untouched.
     */
    suspend fun clearLocalUserData(newOwnerUid: String? = null) {
        val normalized = AccountOwnership.normalizeUid(newOwnerUid)
        context.profileDataStore.edit { prefs ->
            prefs.remove(Keys.ACTIVE_PARTICIPANT)
            prefs.remove(Keys.PARTICIPANT_PROFILES_JSON)
            prefs.remove(Keys.LEGACY_SPEED_SCALE)
            prefs.remove(Keys.LEGACY_FIELD_GAP_OFFSET)
            prefs.remove(Keys.LEGACY_TICK_DURATION)
            prefs.remove(Keys.LEGACY_REPEAT_MESSAGE)
            prefs[Keys.HAS_UNSYNCED_USER_DATA] = false
            if (normalized != null) {
                prefs[Keys.DATA_OWNER_UID] = normalized
            } else {
                prefs.remove(Keys.DATA_OWNER_UID)
            }
        }
    }

    suspend fun applyCloudSyncUpdates(
        deviceCalibration: DeviceCalibrationSnapshot?,
        mergedProfiles: Map<String, SyncedParticipantProfile>?
    ) {
        if (deviceCalibration == null && mergedProfiles == null) return
        context.profileDataStore.edit { prefs ->
            if (deviceCalibration != null) {
                val clamped = ProfileValidator.clamp(
                    UserProfile(amplitudeScale = deviceCalibration.amplitudeScale)
                ).amplitudeScale
                prefs[Keys.AMPLITUDE_SCALE] = clamped
                prefs[Keys.DEVICE_SETTINGS_UPDATED_AT_MS] = deviceCalibration.updatedAtMs
                if (deviceCalibration.hasCompletedCalibration) {
                    prefs[Keys.HAS_COMPLETED_CALIBRATION] = true
                }
            }
            if (mergedProfiles != null) {
                val currentMap = decodeParticipantEntries(prefs[Keys.PARTICIPANT_PROFILES_JSON]).toMutableMap()
                for ((rawLabel, synced) in mergedProfiles) {
                    val label = normalizeLabel(rawLabel)
                    currentMap[label] = DecodedProfileEntry(
                        state = synced.state,
                        updatedAtMs = synced.updatedAtMs
                    )
                }
                prefs[Keys.PARTICIPANT_PROFILES_JSON] = encodeParticipantEntries(currentMap)
            }
        }
    }

    private fun encodeParticipantEntries(map: Map<String, DecodedProfileEntry>): String {
        val root = JSONObject()
        for ((label, entry) in map) {
            root.put(label, participantEntryToJson(entry))
        }
        return root.toString()
    }

    private fun decodeParticipantEntries(raw: String?): Map<String, DecodedProfileEntry> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val result = LinkedHashMap<String, DecodedProfileEntry>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val label = keys.next()
                jsonToParticipantEntry(root.getJSONObject(label))?.let { entry ->
                    result[label] = entry
                }
            }
            result
        }.getOrElse { emptyMap() }
    }

    private fun participantEntryToJson(entry: DecodedProfileEntry): JSONObject {
        val state = entry.state
        return JSONObject().apply {
            put("speedScale", state.speedScale.toDouble())
            put("fieldGapOffset", state.fieldGapOffset)
            put("tickDuration", state.tickDuration)
            put("repeatMessage", state.repeatMessage)
            put("profileVersion", state.profileVersion)
            put("updatedAtMs", entry.updatedAtMs)
            val historyArray = JSONArray()
            for (entryRecord in state.adaptationHistory.takeLast(MAX_HISTORY_SIZE)) {
                historyArray.put(adaptationToJson(entryRecord))
            }
            put("adaptations", historyArray)
        }
    }

    private fun jsonToParticipantEntry(obj: JSONObject): DecodedProfileEntry? = runCatching {
        val clamped = ProfileValidator.clamp(
            UserProfile(
                speedScale = obj.optDouble("speedScale", 1.0).toFloat(),
                fieldGapOffset = obj.optInt("fieldGapOffset", 0),
                tickDuration = obj.optInt("tickDuration", HapticTimings.TICK),
                amplitudeScale = 1.0f,
                repeatMessage = obj.optBoolean("repeatMessage", false)
            )
        )
        val historyArray = obj.optJSONArray("adaptations") ?: JSONArray()
        val history = buildList {
            for (i in 0 until historyArray.length()) {
                jsonToAdaptation(historyArray.getJSONObject(i))?.let(::add)
            }
        }.takeLast(MAX_HISTORY_SIZE)

        val state = ParticipantProfileState(
            speedScale = clamped.speedScale,
            fieldGapOffset = clamped.fieldGapOffset,
            tickDuration = clamped.tickDuration,
            repeatMessage = clamped.repeatMessage,
            profileVersion = obj.optInt("profileVersion", 1).coerceAtLeast(1),
            adaptationHistory = history
        )
        DecodedProfileEntry(
            state = state,
            updatedAtMs = obj.optLong("updatedAtMs", 0L)
        )
    }.getOrNull()

    private fun adaptationToJson(record: AdaptationRecord): JSONObject = JSONObject().apply {
        put("timestampMs", record.timestampMs)
        put("roundType", record.roundType.name)
        put("urgencyAccuracy", record.urgencyAccuracy)
        put("directionAccuracy", record.directionAccuracy)
        put("distanceAccuracy", record.distanceAccuracy)
        put("confirmAccuracy", record.confirmAccuracy)
        val reasonsArray = JSONArray()
        record.reasons.forEach { reasonsArray.put(it) }
        put("reasons", reasonsArray)
        put("resultingVersion", record.resultingVersion)
    }

    private fun jsonToAdaptation(obj: JSONObject): AdaptationRecord? = runCatching {
        val reasonsArray = obj.optJSONArray("reasons") ?: JSONArray()
        val reasons = buildList(reasonsArray.length()) {
            for (i in 0 until reasonsArray.length()) {
                reasonsArray.optString(i)?.takeIf { it.isNotEmpty() }?.let(::add)
            }
        }
        AdaptationRecord(
            timestampMs = obj.getLong("timestampMs"),
            roundType = QuizRoundType.valueOf(obj.getString("roundType")),
            urgencyAccuracy = obj.getDouble("urgencyAccuracy"),
            directionAccuracy = obj.getDouble("directionAccuracy"),
            distanceAccuracy = obj.getDouble("distanceAccuracy"),
            confirmAccuracy = obj.getDouble("confirmAccuracy"),
            reasons = reasons,
            resultingVersion = obj.optInt("resultingVersion", 1)
        )
    }.getOrNull()

    companion object {
        const val DEFAULT_PARTICIPANT = "P1"
        const val MAX_HISTORY_SIZE = 10

        fun normalizeLabel(label: String?): String =
            label?.trim()?.ifEmpty { DEFAULT_PARTICIPANT } ?: DEFAULT_PARTICIPANT
    }
}
