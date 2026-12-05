package com.anjali.hapticlang.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.anjali.hapticlang.domain.encode.HapticTimings
import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.model.UserProfile
import com.anjali.hapticlang.domain.profile.AdaptationRecord
import com.anjali.hapticlang.domain.profile.ParticipantProfileState
import com.anjali.hapticlang.domain.profile.ProfileValidator
import com.anjali.hapticlang.domain.quiz.QuizRoundType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.profileDataStore by preferencesDataStore(name = "hapticlang_profile")

data class StoredPreferences(
    val activeParticipant: String = ProfileStore.DEFAULT_PARTICIPANT,
    val amplitudeScale: Float = 1.0f,
    val environment: Environment = Environment.QUIET,
    val forceFullStrength: Boolean = false,
    val hasCompletedCalibration: Boolean = false,
    val hasSeenVibrationHint: Boolean = false,
    val participantProfiles: Map<String, ParticipantProfileState> = emptyMap()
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
        val ENVIRONMENT = stringPreferencesKey("environment")
        val FORCE_FULL_STRENGTH = booleanPreferencesKey("force_full_strength")
        val HAS_COMPLETED_CALIBRATION = booleanPreferencesKey("has_completed_calibration")
        val HAS_SEEN_VIBRATION_HINT = booleanPreferencesKey("has_seen_vibration_hint")
        val ACTIVE_PARTICIPANT = stringPreferencesKey("active_participant")
        val PARTICIPANT_PROFILES_JSON = stringPreferencesKey("participant_profiles_json")

        // Legacy single-profile keys kept for seamless migration to participant "P1".
        val LEGACY_SPEED_SCALE = floatPreferencesKey("speed_scale")
        val LEGACY_FIELD_GAP_OFFSET = intPreferencesKey("field_gap_offset")
        val LEGACY_TICK_DURATION = intPreferencesKey("tick_duration")
        val LEGACY_REPEAT_MESSAGE = booleanPreferencesKey("repeat_message")
    }

    val preferences: Flow<StoredPreferences> = context.profileDataStore.data.map { prefs ->
        val activeLabel = normalizeLabel(prefs[Keys.ACTIVE_PARTICIPANT])
        val ampScale = ProfileValidator.clamp(
            UserProfile(amplitudeScale = prefs[Keys.AMPLITUDE_SCALE] ?: 1.0f)
        ).amplitudeScale

        val parsedMap = decodeParticipantProfiles(prefs[Keys.PARTICIPANT_PROFILES_JSON]).toMutableMap()
        if (parsedMap.isEmpty() && prefs.contains(Keys.LEGACY_SPEED_SCALE)) {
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
            parsedMap[DEFAULT_PARTICIPANT] = ParticipantProfileState(
                speedScale = clampedLegacy.speedScale,
                fieldGapOffset = clampedLegacy.fieldGapOffset,
                tickDuration = clampedLegacy.tickDuration,
                repeatMessage = clampedLegacy.repeatMessage,
                profileVersion = 1
            )
        }

        StoredPreferences(
            activeParticipant = activeLabel,
            amplitudeScale = ampScale,
            environment = ProfileValidator.parseEnvironment(prefs[Keys.ENVIRONMENT]),
            forceFullStrength = prefs[Keys.FORCE_FULL_STRENGTH] ?: false,
            hasCompletedCalibration = prefs[Keys.HAS_COMPLETED_CALIBRATION] ?: false,
            hasSeenVibrationHint = prefs[Keys.HAS_SEEN_VIBRATION_HINT] ?: false,
            participantProfiles = parsedMap
        )
    }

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

    suspend fun saveCalibration(amplitudeScale: Float) {
        val clamped = ProfileValidator.clamp(
            UserProfile(amplitudeScale = amplitudeScale)
        ).amplitudeScale
        context.profileDataStore.edit { prefs ->
            prefs[Keys.AMPLITUDE_SCALE] = clamped
            prefs[Keys.HAS_COMPLETED_CALIBRATION] = true
        }
    }

    suspend fun dismissVibrationHint() {
        context.profileDataStore.edit { prefs ->
            prefs[Keys.HAS_SEEN_VIBRATION_HINT] = true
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
        record: AdaptationRecord
    ) {
        val normalized = normalizeLabel(label)
        val clamped = ProfileValidator.clamp(updatedProfile)
        context.profileDataStore.edit { prefs ->
            val currentMap = decodeParticipantProfiles(prefs[Keys.PARTICIPANT_PROFILES_JSON]).toMutableMap()
            val previousState = currentMap[normalized] ?: ParticipantProfileState()
            val nextHistory = (previousState.adaptationHistory + record).takeLast(MAX_HISTORY_SIZE)
            currentMap[normalized] = ParticipantProfileState(
                speedScale = clamped.speedScale,
                fieldGapOffset = clamped.fieldGapOffset,
                tickDuration = clamped.tickDuration,
                repeatMessage = clamped.repeatMessage,
                profileVersion = newVersion,
                adaptationHistory = nextHistory
            )
            prefs[Keys.ACTIVE_PARTICIPANT] = normalized
            prefs[Keys.PARTICIPANT_PROFILES_JSON] = encodeParticipantProfiles(currentMap)
        }
    }

    suspend fun resetParticipantProfile(label: String) {
        val normalized = normalizeLabel(label)
        context.profileDataStore.edit { prefs ->
            val currentMap = decodeParticipantProfiles(prefs[Keys.PARTICIPANT_PROFILES_JSON]).toMutableMap()
            currentMap[normalized] = ParticipantProfileState()
            prefs[Keys.PARTICIPANT_PROFILES_JSON] = encodeParticipantProfiles(currentMap)
            if (normalized == DEFAULT_PARTICIPANT) {
                prefs.remove(Keys.LEGACY_SPEED_SCALE)
                prefs.remove(Keys.LEGACY_FIELD_GAP_OFFSET)
                prefs.remove(Keys.LEGACY_TICK_DURATION)
                prefs.remove(Keys.LEGACY_REPEAT_MESSAGE)
            }
        }
    }

    private fun encodeParticipantProfiles(map: Map<String, ParticipantProfileState>): String {
        val root = JSONObject()
        for ((label, state) in map) {
            root.put(label, participantStateToJson(state))
        }
        return root.toString()
    }

    private fun decodeParticipantProfiles(raw: String?): Map<String, ParticipantProfileState> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val result = LinkedHashMap<String, ParticipantProfileState>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val label = keys.next()
                jsonToParticipantState(root.getJSONObject(label))?.let { state ->
                    result[label] = state
                }
            }
            result
        }.getOrElse { emptyMap() }
    }

    private fun participantStateToJson(state: ParticipantProfileState): JSONObject = JSONObject().apply {
        put("speedScale", state.speedScale.toDouble())
        put("fieldGapOffset", state.fieldGapOffset)
        put("tickDuration", state.tickDuration)
        put("repeatMessage", state.repeatMessage)
        put("profileVersion", state.profileVersion)
        val historyArray = JSONArray()
        for (entry in state.adaptationHistory.takeLast(MAX_HISTORY_SIZE)) {
            historyArray.put(adaptationToJson(entry))
        }
        put("adaptations", historyArray)
    }

    private fun jsonToParticipantState(obj: JSONObject): ParticipantProfileState? = runCatching {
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

        ParticipantProfileState(
            speedScale = clamped.speedScale,
            fieldGapOffset = clamped.fieldGapOffset,
            tickDuration = clamped.tickDuration,
            repeatMessage = clamped.repeatMessage,
            profileVersion = obj.optInt("profileVersion", 1).coerceAtLeast(1),
            adaptationHistory = history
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
