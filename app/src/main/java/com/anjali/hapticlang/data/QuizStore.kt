package com.anjali.hapticlang.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.anjali.hapticlang.data.cloud.CloudSyncEngine
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.model.HapticMessage
import com.anjali.hapticlang.domain.model.Urgency
import com.anjali.hapticlang.domain.model.UserProfile
import com.anjali.hapticlang.domain.quiz.CaseState
import com.anjali.hapticlang.domain.quiz.HoldingType
import com.anjali.hapticlang.domain.quiz.QuizRecord
import com.anjali.hapticlang.domain.quiz.QuizRoundType
import com.anjali.hapticlang.domain.quiz.SelectionMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.quizDataStore by preferencesDataStore(name = "hapticlang_quiz")

/**
 * Stores QuizRecord history as a JSON array in DataStore Preferences using org.json.
 */
class QuizStore(private val context: Context) {

    private val recordsKey = stringPreferencesKey("quiz_records_json")

    val records: Flow<List<QuizRecord>> = context.quizDataStore.data.map { prefs ->
        CloudSyncEngine.migrateLegacyRecords(decodeRecords(prefs[recordsKey])).records
    }

    suspend fun getRecordsSnapshot(): List<QuizRecord> {
        migrateLegacyIdsIfNeeded()
        return records.first()
    }

    suspend fun migrateLegacyIdsIfNeeded() {
        context.quizDataStore.edit { prefs ->
            val decoded = decodeRecords(prefs[recordsKey])
            val migration = CloudSyncEngine.migrateLegacyRecords(decoded)
            if (migration.migratedAny) {
                prefs[recordsKey] = encodeRecords(migration.records)
            }
        }
    }

    suspend fun appendRecord(record: QuizRecord) {
        context.quizDataStore.edit { prefs ->
            val current = CloudSyncEngine.migrateLegacyRecords(
                decodeRecords(prefs[recordsKey])
            ).records.toMutableList()
            val withId = if (record.id.isBlank()) {
                record.copy(id = CloudSyncEngine.deterministicLegacyRecordId(record))
            } else {
                record
            }
            if (current.none { it.id == withId.id }) {
                current.add(withId)
            }
            prefs[recordsKey] = encodeRecords(current)
        }
    }

    suspend fun replaceRecords(records: List<QuizRecord>) {
        val normalized = CloudSyncEngine.migrateLegacyRecords(records).records
        context.quizDataStore.edit { prefs ->
            prefs[recordsKey] = encodeRecords(normalized)
        }
    }

    suspend fun clearAll() {
        context.quizDataStore.edit { prefs ->
            prefs.remove(recordsKey)
        }
    }

    private fun encodeRecords(list: List<QuizRecord>): String {
        val array = JSONArray()
        for (r in list) {
            array.put(recordToJson(r))
        }
        return array.toString()
    }

    private fun decodeRecords(raw: String?): List<QuizRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    jsonToRecord(array.getJSONObject(i))?.let(::add)
                }
            }
        }.getOrElse { emptyList() }
    }

    private fun recordToJson(r: QuizRecord): JSONObject = JSONObject().apply {
        put("id", r.id)
        put("participant", r.participant)
        put("timestampMs", r.timestampMs)
        put("roundType", r.roundType.name)
        put("trialCount", r.trialCount)
        put("feedbackShown", r.feedbackShown)
        put("seed", r.seed)
        put("trialNumber", r.trialNumber)
        put("expected", messageToJson(r.expected))
        put("actual", messageToJson(r.actual))
        put("urgencyCorrect", r.urgencyCorrect)
        put("directionCorrect", r.directionCorrect)
        put("distanceCorrect", r.distanceCorrect)
        put("confirmCorrect", r.confirmCorrect)
        put("fullCorrect", r.fullCorrect)
        put("replaysUsed", r.replaysUsed)
        put("environment", r.environment.name)
        put("tier", r.tier.name)
        put("forceFullStrength", r.forceFullStrength)
        put("deviceModel", r.deviceModel)
        put("holding", r.holding.name)
        put("caseState", r.caseState.name)
        put("profile", profileToJson(r.profile))
        put("profileVersion", r.profileVersion)
        put("selectionMode", r.selectionMode.name)
    }

    private fun jsonToRecord(obj: JSONObject): QuizRecord? = runCatching {
        val expected = jsonToMessage(obj.getJSONObject("expected"))
        val actual = jsonToMessage(obj.getJSONObject("actual"))
        val selectionMode = obj.optString("selectionMode", SelectionMode.RANDOM.name).let { raw ->
            runCatching { SelectionMode.valueOf(raw) }.getOrDefault(SelectionMode.RANDOM)
        }
        QuizRecord(
            participant = obj.getString("participant"),
            timestampMs = obj.getLong("timestampMs"),
            roundType = QuizRoundType.valueOf(obj.getString("roundType")),
            trialCount = obj.optInt("trialCount", 10),
            feedbackShown = obj.optBoolean("feedbackShown", false),
            seed = obj.optLong("seed", 0L),
            trialNumber = obj.getInt("trialNumber"),
            expected = expected,
            actual = actual,
            urgencyCorrect = obj.getBoolean("urgencyCorrect"),
            directionCorrect = obj.getBoolean("directionCorrect"),
            distanceCorrect = obj.getBoolean("distanceCorrect"),
            confirmCorrect = obj.getBoolean("confirmCorrect"),
            fullCorrect = obj.getBoolean("fullCorrect"),
            replaysUsed = obj.getInt("replaysUsed"),
            environment = Environment.valueOf(obj.getString("environment")),
            tier = CapabilityTier.valueOf(obj.getString("tier")),
            forceFullStrength = obj.getBoolean("forceFullStrength"),
            deviceModel = obj.getString("deviceModel"),
            holding = HoldingType.valueOf(obj.getString("holding")),
            caseState = CaseState.valueOf(obj.getString("caseState")),
            profile = jsonToProfile(obj.getJSONObject("profile")),
            profileVersion = obj.optInt("profileVersion", 1),
            id = obj.optString("id", ""),
            selectionMode = selectionMode
        )
    }.getOrNull()

    private fun messageToJson(m: HapticMessage): JSONObject = JSONObject().apply {
        put("urgency", m.urgency.name)
        put("direction", m.direction.name)
        put("distance", m.distance.name)
        put("confirm", m.confirm.name)
    }

    private fun jsonToMessage(obj: JSONObject): HapticMessage = HapticMessage(
        urgency = Urgency.valueOf(obj.getString("urgency")),
        direction = Direction.valueOf(obj.getString("direction")),
        distance = Distance.valueOf(obj.getString("distance")),
        confirm = Confirm.valueOf(obj.getString("confirm"))
    )

    private fun profileToJson(p: UserProfile): JSONObject = JSONObject().apply {
        put("speedScale", p.speedScale.toDouble())
        put("fieldGapOffset", p.fieldGapOffset)
        put("tickDuration", p.tickDuration)
        put("amplitudeScale", p.amplitudeScale.toDouble())
        put("repeatMessage", p.repeatMessage)
    }

    private fun jsonToProfile(obj: JSONObject): UserProfile = UserProfile(
        speedScale = obj.getDouble("speedScale").toFloat(),
        fieldGapOffset = obj.getInt("fieldGapOffset"),
        tickDuration = obj.getInt("tickDuration"),
        amplitudeScale = obj.getDouble("amplitudeScale").toFloat(),
        repeatMessage = obj.getBoolean("repeatMessage")
    )
}
