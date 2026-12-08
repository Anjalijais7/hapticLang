package com.anjali.hapticlang.ui

import android.os.Build
import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.anjali.hapticlang.data.ProfileStore
import com.anjali.hapticlang.data.QuizStore
import com.anjali.hapticlang.data.WelcomeChoice
import com.anjali.hapticlang.data.cloud.AccountOwnership
import com.anjali.hapticlang.data.cloud.AccountTransitionDecision
import com.anjali.hapticlang.data.cloud.AuthOpResult
import com.anjali.hapticlang.data.cloud.AuthRepository
import com.anjali.hapticlang.data.cloud.AuthUser
import com.anjali.hapticlang.data.cloud.CloudSyncEngine
import com.anjali.hapticlang.data.cloud.CloudSyncRepository
import com.anjali.hapticlang.data.cloud.SyncState
import com.anjali.hapticlang.di.AppContainer
import com.anjali.hapticlang.domain.codec.HapticCodec
import com.anjali.hapticlang.domain.encode.HapticEncoder
import com.anjali.hapticlang.domain.model.CapabilityTier
import com.anjali.hapticlang.domain.model.Confirm
import com.anjali.hapticlang.domain.model.Direction
import com.anjali.hapticlang.domain.model.Distance
import com.anjali.hapticlang.domain.model.Environment
import com.anjali.hapticlang.domain.model.HapticMessage
import com.anjali.hapticlang.domain.model.HapticPattern
import com.anjali.hapticlang.domain.model.RenderContext
import com.anjali.hapticlang.domain.model.Urgency
import com.anjali.hapticlang.domain.model.UserProfile
import com.anjali.hapticlang.domain.phrase.Phrase
import com.anjali.hapticlang.domain.phrase.PhraseEncoder
import com.anjali.hapticlang.domain.profile.AdaptationRecord
import com.anjali.hapticlang.domain.profile.ParticipantProfileState
import com.anjali.hapticlang.domain.profile.PersonalisationEngine
import com.anjali.hapticlang.domain.profile.ProfileValidator
import com.anjali.hapticlang.domain.quiz.CaseState
import com.anjali.hapticlang.domain.quiz.ElementWeakness
import com.anjali.hapticlang.domain.quiz.HoldingType
import com.anjali.hapticlang.domain.quiz.QuizEngine
import com.anjali.hapticlang.domain.quiz.QuizRecord
import com.anjali.hapticlang.domain.quiz.QuizRoundType
import com.anjali.hapticlang.domain.quiz.QuizSummary
import com.anjali.hapticlang.domain.quiz.Scoring
import com.anjali.hapticlang.domain.quiz.SelectionMode
import com.anjali.hapticlang.domain.quiz.WeaknessModel
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class AccountUiState(
    val isConfigured: Boolean = false,
    val user: AuthUser? = null,
    val syncState: SyncState = SyncState.Idle,
    val isAuthBusy: Boolean = false,
    val isSigningOut: Boolean = false,
    val isDeletingCloudData: Boolean = false,
    val pendingAdoptPromptForUid: String? = null,
    val showSignOutUnsyncedConfirm: Boolean = false,
    val authError: String? = null,
    val authNotice: String? = null
)

data class HapticUiState(
    val isLoaded: Boolean = false,
    val activeParticipant: String = ProfileStore.DEFAULT_PARTICIPANT,
    val profileVersion: Int = 1,
    val adaptationHistory: List<AdaptationRecord> = emptyList(),
    val knownParticipants: List<String> = listOf(ProfileStore.DEFAULT_PARTICIPANT),
    val profile: UserProfile = UserProfile(),
    val environment: Environment = Environment.QUIET,
    val detectedTier: CapabilityTier = CapabilityTier.NONE,
    val forceFullStrength: Boolean = false,
    val hasCompletedCalibration: Boolean = false,
    val hasSeenVibrationHint: Boolean = false,
    val hasSeenWelcome: Boolean = false,
    val welcomeChoice: WelcomeChoice = WelcomeChoice.NONE,
    val activeTrainingItemId: String? = null,
    val selectedPhrase: Phrase? = null,
    val selectedMessage: HapticMessage = HapticMessage(
        urgency = Urgency.MEDIUM,
        direction = Direction.LEFT,
        distance = Distance.MID,
        confirm = Confirm.NONE
    )
) {
    val renderContext: RenderContext
        get() = RenderContext(
            profile = profile,
            tier = detectedTier,
            environment = environment,
            forceFullStrength = forceFullStrength
        )

    val pattern: HapticPattern
        get() = HapticEncoder.render(selectedMessage, renderContext)

    val hexPayload: String
        get() = HapticCodec.encode(selectedMessage)
            .joinToString(" ") { "0x%02X".format(it) }

    val selectedPhrasePattern: HapticPattern?
        get() = selectedPhrase?.let { PhraseEncoder.render(it, renderContext) }

    val selectedPhraseHexPayload: String?
        get() = selectedPhrase?.let { phrase ->
            HapticCodec.encode(phrase).joinToString(" ") { "0x%02X".format(it) }
        }
}

sealed interface QuizPhase {
    data object Setup : QuizPhase

    data class InProgress(
        val participant: String,
        val roundType: QuizRoundType,
        val trialCount: Int,
        val feedbackEnabled: Boolean,
        val seed: Long,
        val holding: HoldingType,
        val caseState: CaseState,
        val profileAtStart: UserProfile,
        val profileVersionAtStart: Int,
        val trials: List<HapticMessage>,
        val roundId: String = UUID.randomUUID().toString(),
        val currentIndex: Int = 0,
        val hasPlayedInitial: Boolean = false,
        val replaysUsed: Int = 0,
        val isSubmitted: Boolean = false,
        val selectedUrgency: Urgency? = null,
        val selectedDirection: Direction? = null,
        val selectedDistance: Distance? = null,
        val selectedConfirm: Confirm? = null,
        val roundRecords: List<QuizRecord> = emptyList(),
        val selectionMode: SelectionMode = SelectionMode.RANDOM,
        val isAdaptivePractice: Boolean = false
    ) : QuizPhase {
        val currentTrialNumber: Int get() = currentIndex + 1
        val expectedMessage: HapticMessage get() = trials[currentIndex]
        val canSubmit: Boolean
            get() = !isSubmitted &&
                hasPlayedInitial &&
                selectedUrgency != null &&
                selectedDirection != null &&
                selectedDistance != null &&
                selectedConfirm != null
        val canReplay: Boolean get() = !isSubmitted && hasPlayedInitial && replaysUsed < MAX_REPLAYS

        val correctFieldCount: Int
            get() {
                val exp = expectedMessage
                return listOf(
                    selectedUrgency == exp.urgency,
                    selectedDirection == exp.direction,
                    selectedDistance == exp.distance,
                    selectedConfirm == exp.confirm
                ).count { it }
            }

        companion object {
            const val MAX_REPLAYS = 2
        }
    }

    data class Summary(
        val participant: String,
        val roundType: QuizRoundType,
        val summary: QuizSummary,
        val adaptationReasons: List<String>,
        val previousProfile: UserProfile,
        val updatedProfile: UserProfile,
        val previousVersion: Int,
        val newVersion: Int,
        val selectionMode: SelectionMode = SelectionMode.RANDOM,
        val isAdaptivePractice: Boolean = false,
        val nextWeakSpots: List<ElementWeakness> = emptyList(),
        val totalParticipantTrials: Int = 0
    ) : QuizPhase
}

/**
 * Shared state holder for per-participant UserProfile, shared device calibration,
 * Environment, CapabilityTier, Composer, Training, Quiz rounds, and optional Account/Cloud Sync.
 */
class HapticLangViewModel(
    container: AppContainer
) : ViewModel() {

    private val profileStore: ProfileStore = container.profileStore
    private val quizStore: QuizStore = container.quizStore
    private val authRepository: AuthRepository = container.authRepository
    private val cloudSyncRepository: CloudSyncRepository = container.cloudSyncRepository
    private val playbackController = PlaybackController(
        scope = viewModelScope,
        player = container.hapticPlayer
    )

    private val _uiState = MutableStateFlow(
        HapticUiState(detectedTier = container.detectedTier)
    )
    val uiState: StateFlow<HapticUiState> = _uiState.asStateFlow()
    val playbackState: StateFlow<PlaybackState> = playbackController.state

    private val _accountState = MutableStateFlow(
        AccountUiState(
            isConfigured = cloudSyncRepository.isConfigured,
            user = authRepository.currentUser.value,
            syncState = cloudSyncRepository.syncState.value
        )
    )
    val accountState: StateFlow<AccountUiState> = _accountState.asStateFlow()

    private val _quizPhase = MutableStateFlow<QuizPhase>(QuizPhase.Setup)
    val quizPhase: StateFlow<QuizPhase> = _quizPhase.asStateFlow()

    private val _quizRecords = MutableStateFlow<List<QuizRecord>>(emptyList())
    val quizRecords: StateFlow<List<QuizRecord>> = _quizRecords.asStateFlow()

    private var storedParticipantProfiles: Map<String, ParticipantProfileState> = emptyMap()
    private var lastUsedSeed: Long = 0L
    private val startupMigrationDone = CompletableDeferred<Unit>()
    private val accountTransitionMutex = Mutex()

    init {
        viewModelScope.launch {
            profileStore.preferences.collect { stored ->
                storedParticipantProfiles = stored.participantProfiles
                val activeState = stored.activeParticipantState
                _uiState.update { current ->
                    current.copy(
                        isLoaded = true,
                        activeParticipant = stored.activeParticipant,
                        profileVersion = activeState.profileVersion,
                        adaptationHistory = activeState.adaptationHistory,
                        knownParticipants = computeKnownParticipants(
                            stored.activeParticipant,
                            stored.participantProfiles,
                            _quizRecords.value
                        ),
                        profile = stored.activeUserProfile,
                        environment = stored.environment,
                        forceFullStrength = stored.forceFullStrength,
                        hasCompletedCalibration = stored.hasCompletedCalibration,
                        hasSeenVibrationHint = stored.hasSeenVibrationHint,
                        hasSeenWelcome = stored.hasSeenWelcome,
                        welcomeChoice = stored.welcomeChoice
                    )
                }
                if (authRepository.currentUser.value != null && !stored.hasSeenWelcome) {
                    profileStore.saveWelcomeChoice(WelcomeChoice.SIGNED_IN)
                }
            }
        }
        viewModelScope.launch {
            quizStore.records.collect { records ->
                _quizRecords.value = records
                _uiState.update { current ->
                    current.copy(
                        knownParticipants = computeKnownParticipants(
                            current.activeParticipant,
                            storedParticipantProfiles,
                            records
                        )
                    )
                }
            }
        }
        viewModelScope.launch {
            playbackController.state.collect { state ->
                if (state is PlaybackState.Idle && _uiState.value.activeTrainingItemId != null) {
                    _uiState.update { it.copy(activeTrainingItemId = null) }
                }
            }
        }
        viewModelScope.launch {
            authRepository.currentUser.collect { user ->
                _accountState.update { it.copy(user = user) }
            }
        }
        viewModelScope.launch {
            cloudSyncRepository.syncState.collect { syncState ->
                _accountState.update { it.copy(syncState = syncState) }
            }
        }
        // Migrate legacy local record IDs & data ownership on first launch, then handle signed-in state.
        viewModelScope.launch {
            try {
                runCatching { quizStore.migrateLegacyIdsIfNeeded() }
                val recordsSnapshot = runCatching { quizStore.getRecordsSnapshot() }.getOrElse { emptyList() }
                val currentUser = authRepository.currentUser.value
                runCatching {
                    profileStore.migrateDataOwnerIfNeeded(
                        signedInUid = currentUser?.uid,
                        hasQuizRecords = recordsSnapshot.isNotEmpty()
                    )
                }
            } finally {
                startupMigrationDone.complete(Unit)
            }
            val currentUser = authRepository.currentUser.value
            if (currentUser != null) {
                handleSignedInUser(currentUser)
            }
        }
    }

    // --- Optional Account & Cloud Sync actions ---

    fun signIn(email: String, password: String, onSuccess: () -> Unit = {}) {
        val trimmedEmail = email.trim()
        val validationError = validateAuthInput(trimmedEmail, password, requireMinLength = false)
        if (validationError != null) {
            _accountState.update { it.copy(authError = validationError, authNotice = null) }
            return
        }
        viewModelScope.launch {
            _accountState.update { it.copy(isAuthBusy = true, authError = null, authNotice = null) }
            when (val res = authRepository.signIn(trimmedEmail, password)) {
                is AuthOpResult.Success -> {
                    _accountState.update { it.copy(isAuthBusy = false, authError = null) }
                    onSuccess()
                    val signedInUser = res.user ?: authRepository.currentUser.value
                    if (signedInUser != null) {
                        handleSignedInUser(signedInUser)
                    }
                }
                is AuthOpResult.Error -> {
                    _accountState.update { it.copy(isAuthBusy = false, authError = res.message) }
                }
            }
        }
    }

    fun signUp(email: String, password: String, onSuccess: () -> Unit = {}) {
        val trimmedEmail = email.trim()
        val validationError = validateAuthInput(trimmedEmail, password, requireMinLength = true)
        if (validationError != null) {
            _accountState.update { it.copy(authError = validationError, authNotice = null) }
            return
        }
        viewModelScope.launch {
            _accountState.update { it.copy(isAuthBusy = true, authError = null, authNotice = null) }
            when (val res = authRepository.signUp(trimmedEmail, password)) {
                is AuthOpResult.Success -> {
                    _accountState.update { it.copy(isAuthBusy = false, authError = null) }
                    onSuccess()
                    val signedInUser = res.user ?: authRepository.currentUser.value
                    if (signedInUser != null) {
                        handleSignedInUser(signedInUser)
                    }
                }
                is AuthOpResult.Error -> {
                    _accountState.update { it.copy(isAuthBusy = false, authError = res.message) }
                }
            }
        }
    }

    fun sendPasswordReset(email: String) {
        val trimmedEmail = email.trim()
        if (trimmedEmail.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()) {
            _accountState.update {
                it.copy(authError = "Enter a valid email address first to reset your password.", authNotice = null)
            }
            return
        }
        viewModelScope.launch {
            _accountState.update { it.copy(isAuthBusy = true, authError = null, authNotice = null) }
            when (val res = authRepository.sendPasswordReset(trimmedEmail)) {
                is AuthOpResult.Success -> {
                    _accountState.update {
                        it.copy(
                            isAuthBusy = false,
                            authError = null,
                            authNotice = res.message ?: "Password reset email sent."
                        )
                    }
                }
                is AuthOpResult.Error -> {
                    _accountState.update { it.copy(isAuthBusy = false, authError = res.message) }
                }
            }
        }
    }

    fun resolveGuestDataAdoption(adopt: Boolean) {
        viewModelScope.launch {
            accountTransitionMutex.withLock {
                val uid = _accountState.value.pendingAdoptPromptForUid
                    ?: authRepository.currentUser.value?.uid
                _accountState.update { it.copy(pendingAdoptPromptForUid = null) }
                if (uid == null) return@withLock

                if (adopt) {
                    profileStore.setDataOwnerUid(uid)
                    profileStore.markHasUnsyncedUserData(true)
                } else {
                    wipeLocalUserDataInMemory()
                    runCatching { quizStore.clearAll() }
                    runCatching { profileStore.clearLocalUserData(newOwnerUid = uid) }
                }

                if (cloudSyncRepository.isConfigured) {
                    cloudSyncRepository.syncNow()
                }
            }
        }
    }

    fun signOut() {
        if (_accountState.value.isSigningOut) return
        viewModelScope.launch {
            accountTransitionMutex.withLock {
                val user = authRepository.currentUser.value
                if (user == null) {
                    completeSignOutWipe()
                    return@withLock
                }

                _accountState.update {
                    it.copy(
                        isSigningOut = true,
                        authError = null,
                        authNotice = null,
                        pendingAdoptPromptForUid = null
                    )
                }

                val isOnline = cloudSyncRepository.isConfigured && cloudSyncRepository.isNetworkAvailable()
                val lastSyncSucceeded = if (isOnline) {
                    cloudSyncRepository.syncNow() is SyncState.Synced
                } else {
                    cloudSyncRepository.syncState.value is SyncState.Synced
                }

                val prefs = profileStore.getPreferencesSnapshot()
                val records = quizStore.getRecordsSnapshot()
                val hasLocalData = AccountOwnership.hasLocalUserData(records, prefs.participantProfiles)
                val mayHaveUnsynced = AccountOwnership.mayHaveUnsyncedData(
                    hasUnsyncedLocalChanges = prefs.hasUnsyncedUserData,
                    hasLocalUserData = hasLocalData,
                    lastSyncSucceeded = lastSyncSucceeded
                )

                if (mayHaveUnsynced) {
                    _accountState.update {
                        it.copy(
                            isSigningOut = false,
                            showSignOutUnsyncedConfirm = true
                        )
                    }
                } else {
                    completeSignOutWipe()
                }
            }
        }
    }

    fun confirmForceSignOut() {
        viewModelScope.launch {
            accountTransitionMutex.withLock {
                completeSignOutWipe()
            }
        }
    }

    fun dismissSignOutUnsyncedConfirm() {
        _accountState.update { it.copy(showSignOutUnsyncedConfirm = false) }
    }

    private suspend fun handleSignedInUser(user: AuthUser) {
        startupMigrationDone.await()
        accountTransitionMutex.withLock {
            val currentSignedIn = authRepository.currentUser.value ?: return@withLock
            if (currentSignedIn.uid != user.uid) return@withLock

            val prefs = profileStore.getPreferencesSnapshot()
            val records = quizStore.getRecordsSnapshot()
            val hasLocalData = AccountOwnership.hasLocalUserData(records, prefs.participantProfiles)
            when (
                AccountOwnership.decideAccountTransition(
                    ownerUid = prefs.dataOwnerUid,
                    signedInUid = currentSignedIn.uid,
                    hasLocalUserData = hasLocalData
                )
            ) {
                AccountTransitionDecision.SyncNormally -> {
                    _accountState.update { it.copy(pendingAdoptPromptForUid = null) }
                    if (cloudSyncRepository.isConfigured) {
                        cloudSyncRepository.syncNow()
                    }
                }
                AccountTransitionDecision.AskAdoptOrDiscard -> {
                    _accountState.update { it.copy(pendingAdoptPromptForUid = currentSignedIn.uid) }
                }
                AccountTransitionDecision.NothingToDoThenSync -> {
                    _accountState.update { it.copy(pendingAdoptPromptForUid = null) }
                    profileStore.setDataOwnerUid(currentSignedIn.uid)
                    if (cloudSyncRepository.isConfigured) {
                        cloudSyncRepository.syncNow()
                    }
                }
                AccountTransitionDecision.WipeThenDownload -> {
                    _accountState.update { it.copy(pendingAdoptPromptForUid = null) }
                    wipeLocalUserDataInMemory()
                    runCatching { quizStore.clearAll() }
                    runCatching { profileStore.clearLocalUserData(newOwnerUid = currentSignedIn.uid) }
                    if (cloudSyncRepository.isConfigured) {
                        cloudSyncRepository.syncNow()
                    }
                }
            }
        }
    }

    private suspend fun completeSignOutWipe() {
        authRepository.signOut()
        cloudSyncRepository.resetStatus()
        wipeLocalUserDataInMemory()
        runCatching { quizStore.clearAll() }
        runCatching { profileStore.clearLocalUserData(newOwnerUid = null) }
        runCatching { profileStore.resetWelcomeFlag() }
        _uiState.update {
            it.copy(
                hasSeenWelcome = false,
                welcomeChoice = WelcomeChoice.NONE
            )
        }
        _accountState.update {
            it.copy(
                user = null,
                syncState = SyncState.Idle,
                isSigningOut = false,
                pendingAdoptPromptForUid = null,
                showSignOutUnsyncedConfirm = false,
                authError = null,
                authNotice = null
            )
        }
    }

    private fun wipeLocalUserDataInMemory() {
        playbackController.cancel()
        storedParticipantProfiles = emptyMap()
        lastUsedSeed = 0L
        _quizRecords.value = emptyList()
        _quizPhase.value = QuizPhase.Setup
        _uiState.update { current ->
            val defaultParticipant = ProfileStore.DEFAULT_PARTICIPANT
            val defaultState = ParticipantProfileState()
            current.copy(
                activeParticipant = defaultParticipant,
                profileVersion = defaultState.profileVersion,
                adaptationHistory = emptyList(),
                knownParticipants = listOf(defaultParticipant),
                profile = defaultState.toUserProfile(deviceAmplitudeScale = current.profile.amplitudeScale),
                activeTrainingItemId = null,
                selectedPhrase = null
            )
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            _accountState.update { it.copy(authError = null, authNotice = null) }
            cloudSyncRepository.syncNow()
        }
    }

    fun deleteCloudData() {
        viewModelScope.launch {
            _accountState.update {
                it.copy(isDeletingCloudData = true, authError = null, authNotice = null)
            }
            val result = cloudSyncRepository.deleteCloudData()
            _accountState.update { current ->
                if (result.isSuccess) {
                    current.copy(
                        isDeletingCloudData = false,
                        authError = null,
                        authNotice = "Cloud data deleted. Your local data on this phone was kept."
                    )
                } else {
                    current.copy(
                        isDeletingCloudData = false,
                        authError = result.exceptionOrNull()?.message
                            ?: "Could not delete cloud data right now."
                    )
                }
            }
        }
    }

    fun clearAccountMessages() {
        _accountState.update { it.copy(authError = null, authNotice = null) }
    }

    fun completeWelcome(choice: WelcomeChoice) {
        _uiState.update { it.copy(hasSeenWelcome = true, welcomeChoice = choice) }
        viewModelScope.launch { profileStore.saveWelcomeChoice(choice) }
    }

    private fun validateAuthInput(
        email: String,
        password: String,
        requireMinLength: Boolean
    ): String? {
        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            return "Please enter a valid email address."
        }
        if (password.isEmpty()) {
            return "Please enter your password."
        }
        if (requireMinLength && password.length < 6) {
            return "Password must be at least 6 characters."
        }
        return null
    }

    // --- Existing Profile, Calibration, Composer & Training actions ---

    fun selectParticipant(label: String) {
        val normalized = ProfileStore.normalizeLabel(label)
        applyActiveParticipantLocally(normalized)
        viewModelScope.launch { profileStore.selectParticipant(normalized) }
    }

    fun setEnvironment(environment: Environment) {
        _uiState.update { it.copy(environment = environment) }
        viewModelScope.launch { profileStore.saveEnvironment(environment) }
    }

    fun setForceFullStrength(enabled: Boolean) {
        _uiState.update { it.copy(forceFullStrength = enabled) }
        viewModelScope.launch { profileStore.saveForceFullStrength(enabled) }
    }

    fun testCalibration(draftAmplitudeScale: Float) {
        val state = _uiState.value
        val testContext = ProfileValidator.calibrationContext(
            baseProfile = state.profile,
            draftAmplitudeScale = draftAmplitudeScale,
            tier = state.detectedTier,
            environment = state.environment,
            forceFullStrength = state.forceFullStrength
        )
        val samplePattern = HapticEncoder.render(
            ProfileValidator.calibrationSampleMessage,
            testContext
        )
        _uiState.update { it.copy(activeTrainingItemId = null) }
        playbackController.play(samplePattern, state.detectedTier)
    }

    fun saveCalibration(amplitudeScale: Float) {
        val clamped = ProfileValidator.clamp(
            _uiState.value.profile.copy(amplitudeScale = amplitudeScale)
        )
        _uiState.update { it.copy(profile = clamped, hasCompletedCalibration = true) }
        viewModelScope.launch { profileStore.saveCalibration(clamped.amplitudeScale) }
    }

    fun dismissVibrationHint() {
        _uiState.update { it.copy(hasSeenVibrationHint = true) }
        viewModelScope.launch { profileStore.dismissVibrationHint() }
    }

    fun resetActiveParticipantProfile() {
        val label = _uiState.value.activeParticipant
        val resetState = ParticipantProfileState()
        val updatedMap = storedParticipantProfiles.toMutableMap().apply {
            this[label] = resetState
        }
        storedParticipantProfiles = updatedMap
        _uiState.update { current ->
            current.copy(
                profile = resetState.toUserProfile(current.profile.amplitudeScale),
                profileVersion = resetState.profileVersion,
                adaptationHistory = emptyList()
            )
        }
        viewModelScope.launch { profileStore.resetParticipantProfile(label) }
    }

    fun setUrgency(urgency: Urgency) {
        _uiState.update { it.copy(selectedMessage = it.selectedMessage.copy(urgency = urgency)) }
    }

    fun setDirection(direction: Direction) {
        _uiState.update { it.copy(selectedMessage = it.selectedMessage.copy(direction = direction)) }
    }

    fun setDistance(distance: Distance) {
        _uiState.update { it.copy(selectedMessage = it.selectedMessage.copy(distance = distance)) }
    }

    fun setConfirm(confirm: Confirm) {
        _uiState.update { it.copy(selectedMessage = it.selectedMessage.copy(confirm = confirm)) }
    }

    fun playCurrent() {
        val state = _uiState.value
        _uiState.update { it.copy(activeTrainingItemId = null) }
        playbackController.play(state.pattern, state.detectedTier)
    }

    fun playTrainingItem(itemId: String, message: HapticMessage) {
        val state = _uiState.value
        val rendered = HapticEncoder.render(message, state.renderContext)
        _uiState.update { it.copy(activeTrainingItemId = itemId) }
        playbackController.play(rendered, state.detectedTier)
    }

    fun playPhrase(phrase: Phrase) {
        val state = _uiState.value
        val rendered = PhraseEncoder.render(phrase, state.renderContext)
        _uiState.update { it.copy(selectedPhrase = phrase, activeTrainingItemId = null) }
        playbackController.play(rendered, state.detectedTier)
    }

    // --- Quiz actions ---

    fun startQuizRound(
        participant: String,
        roundType: QuizRoundType,
        trialCount: Int,
        requestedFeedback: Boolean,
        holding: HoldingType,
        caseState: CaseState,
        focusWeakSpots: Boolean = true
    ) {
        playbackController.cancel()
        val label = ProfileStore.normalizeLabel(participant)
        val (participantProfile, participantVersion) = applyActiveParticipantLocally(label)
        viewModelScope.launch { profileStore.selectParticipant(label) }

        val feedbackEnabled = QuizEngine.effectiveFeedbackEnabled(roundType, requestedFeedback)

        val nowSeed = System.nanoTime()
        val initialSeed = if (nowSeed == lastUsedSeed) nowSeed + 1L else nowSeed

        val isAdaptivePractice = roundType == QuizRoundType.PRACTICE && focusWeakSpots
        val seed: Long
        val trials: List<HapticMessage>
        val selectionMode: SelectionMode

        if (isAdaptivePractice) {
            val weaknessModel = WeaknessModel.fromRecords(
                participant = label,
                records = _quizRecords.value
            )
            seed = initialSeed
            trials = QuizEngine.generateAdaptiveTrials(
                seed = seed,
                count = trialCount,
                weaknessModel = weaknessModel
            )
            selectionMode = if (weaknessModel.totalTrials >= QuizEngine.MIN_ADAPTIVE_TRIALS) {
                SelectionMode.ADAPTIVE
            } else {
                SelectionMode.RANDOM
            }
        } else {
            // Ensure a participant's POST round never receives an identical sequence to their PRE round.
            val forbiddenPreSequences = if (roundType == QuizRoundType.POST) {
                _quizRecords.value
                    .filter { it.participant == label && it.roundType == QuizRoundType.PRE }
                    .groupBy { it.seed }
                    .values
                    .map { group -> group.sortedBy { it.trialNumber }.map { it.expected } }
                    .toSet()
            } else {
                emptySet()
            }

            val generated = QuizEngine.generateDistinctTrials(
                trialCount = trialCount,
                initialSeed = initialSeed,
                forbiddenSequences = forbiddenPreSequences
            )
            seed = generated.first
            trials = generated.second
            selectionMode = SelectionMode.RANDOM
        }
        lastUsedSeed = seed

        _quizPhase.value = QuizPhase.InProgress(
            participant = label,
            roundType = roundType,
            trialCount = trialCount,
            feedbackEnabled = feedbackEnabled,
            seed = seed,
            holding = holding,
            caseState = caseState,
            profileAtStart = participantProfile,
            profileVersionAtStart = participantVersion,
            trials = trials,
            selectionMode = selectionMode,
            isAdaptivePractice = isAdaptivePractice
        )
    }

    fun playQuizTrial() {
        val phase = _quizPhase.value as? QuizPhase.InProgress ?: return
        val state = _uiState.value
        val roundContext = state.renderContext.copy(profile = phase.profileAtStart)
        val rendered = HapticEncoder.render(phase.expectedMessage, roundContext)

        if (phase.isSubmitted) {
            // Post-submit review play is allowed when feedback is ON and does not count as a replay.
            if (phase.feedbackEnabled) {
                playbackController.play(rendered, state.detectedTier)
            }
            return
        }

        if (phase.hasPlayedInitial && !phase.canReplay) return

        _quizPhase.value = if (!phase.hasPlayedInitial) {
            phase.copy(hasPlayedInitial = true)
        } else {
            phase.copy(replaysUsed = phase.replaysUsed + 1)
        }
        playbackController.play(rendered, state.detectedTier)
    }

    fun selectQuizUrgency(urgency: Urgency) {
        val phase = _quizPhase.value as? QuizPhase.InProgress ?: return
        if (phase.isSubmitted) return
        _quizPhase.value = phase.copy(selectedUrgency = urgency)
    }

    fun selectQuizDirection(direction: Direction) {
        val phase = _quizPhase.value as? QuizPhase.InProgress ?: return
        if (phase.isSubmitted) return
        _quizPhase.value = phase.copy(selectedDirection = direction)
    }

    fun selectQuizDistance(distance: Distance) {
        val phase = _quizPhase.value as? QuizPhase.InProgress ?: return
        if (phase.isSubmitted) return
        _quizPhase.value = phase.copy(selectedDistance = distance)
    }

    fun selectQuizConfirm(confirm: Confirm) {
        val phase = _quizPhase.value as? QuizPhase.InProgress ?: return
        if (phase.isSubmitted) return
        _quizPhase.value = phase.copy(selectedConfirm = confirm)
    }

    fun submitQuizTrial() {
        val phase = _quizPhase.value as? QuizPhase.InProgress ?: return
        if (!phase.canSubmit) return

        playbackController.cancel()
        val state = _uiState.value
        val expected = phase.expectedMessage
        val actual = HapticMessage(
            urgency = phase.selectedUrgency!!,
            direction = phase.selectedDirection!!,
            distance = phase.selectedDistance!!,
            confirm = phase.selectedConfirm!!
        )

        val record = QuizRecord(
            participant = phase.participant,
            timestampMs = System.currentTimeMillis(),
            roundType = phase.roundType,
            trialCount = phase.trialCount,
            feedbackShown = phase.feedbackEnabled,
            seed = phase.seed,
            trialNumber = phase.currentTrialNumber,
            expected = expected,
            actual = actual,
            urgencyCorrect = expected.urgency == actual.urgency,
            directionCorrect = expected.direction == actual.direction,
            distanceCorrect = expected.distance == actual.distance,
            confirmCorrect = expected.confirm == actual.confirm,
            fullCorrect = expected == actual,
            replaysUsed = phase.replaysUsed,
            environment = state.environment,
            tier = state.detectedTier,
            forceFullStrength = state.forceFullStrength,
            deviceModel = Build.MODEL ?: "Unknown",
            holding = phase.holding,
            caseState = phase.caseState,
            profile = phase.profileAtStart,
            profileVersion = phase.profileVersionAtStart,
            id = CloudSyncEngine.buildTrialRecordId(phase.roundId, phase.currentTrialNumber),
            selectionMode = phase.selectionMode
        )

        viewModelScope.launch {
            quizStore.appendRecord(record)
            profileStore.markHasUnsyncedUserData(true)
        }

        _quizPhase.value = phase.copy(
            isSubmitted = true,
            roundRecords = phase.roundRecords + record
        )
    }

    fun advanceAfterSubmit() {
        val phase = _quizPhase.value as? QuizPhase.InProgress ?: return
        if (!phase.isSubmitted) return

        playbackController.cancel()
        val nextIndex = phase.currentIndex + 1
        if (nextIndex < phase.trials.size) {
            _quizPhase.value = phase.copy(
                currentIndex = nextIndex,
                hasPlayedInitial = false,
                replaysUsed = 0,
                isSubmitted = false,
                selectedUrgency = null,
                selectedDirection = null,
                selectedDistance = null,
                selectedConfirm = null
            )
            return
        }

        // Round completed: score, run PersonalisationEngine, persist participant profile & history.
        val summary = Scoring.scoreRecords(phase.roundRecords)
        val adaptation = PersonalisationEngine.adapt(phase.profileAtStart, summary)
        val didChange = adaptation.updatedProfile != phase.profileAtStart
        val newVersion = if (didChange) phase.profileVersionAtStart + 1 else phase.profileVersionAtStart
        val adaptationRecord = AdaptationRecord(
            timestampMs = System.currentTimeMillis(),
            roundType = phase.roundType,
            urgencyAccuracy = summary.urgency.accuracy,
            directionAccuracy = summary.direction.accuracy,
            distanceAccuracy = summary.distance.accuracy,
            confirmAccuracy = summary.confirm.accuracy,
            reasons = adaptation.reasons,
            resultingVersion = newVersion
        )

        val previousState = storedParticipantProfiles[phase.participant] ?: ParticipantProfileState()
        val updatedHistory = (previousState.adaptationHistory + adaptationRecord)
            .takeLast(ProfileStore.MAX_HISTORY_SIZE)
        val updatedParticipantState = ParticipantProfileState(
            speedScale = adaptation.updatedProfile.speedScale,
            fieldGapOffset = adaptation.updatedProfile.fieldGapOffset,
            tickDuration = adaptation.updatedProfile.tickDuration,
            repeatMessage = adaptation.updatedProfile.repeatMessage,
            profileVersion = newVersion,
            adaptationHistory = updatedHistory
        )
        storedParticipantProfiles = storedParticipantProfiles.toMutableMap().apply {
            this[phase.participant] = updatedParticipantState
        }

        _uiState.update { current ->
            val withCurrentAmp = updatedParticipantState.toUserProfile(current.profile.amplitudeScale)
            current.copy(
                activeParticipant = phase.participant,
                profile = withCurrentAmp,
                profileVersion = newVersion,
                adaptationHistory = updatedHistory,
                knownParticipants = computeKnownParticipants(
                    phase.participant,
                    storedParticipantProfiles,
                    _quizRecords.value
                )
            )
        }

        viewModelScope.launch {
            profileStore.saveParticipantAdaptation(
                label = phase.participant,
                updatedProfile = adaptation.updatedProfile,
                newVersion = newVersion,
                record = adaptationRecord
            )
            if (authRepository.currentUser.value != null && cloudSyncRepository.isConfigured) {
                cloudSyncRepository.syncNow()
            }
        }

        val allParticipantRecords = (_quizRecords.value + phase.roundRecords).distinctBy { it.id }
        val updatedWeaknessModel = WeaknessModel.fromRecords(
            participant = phase.participant,
            records = allParticipantRecords
        )

        _quizPhase.value = QuizPhase.Summary(
            participant = phase.participant,
            roundType = phase.roundType,
            summary = summary,
            adaptationReasons = adaptation.reasons,
            previousProfile = phase.profileAtStart,
            updatedProfile = adaptation.updatedProfile,
            previousVersion = phase.profileVersionAtStart,
            newVersion = newVersion,
            selectionMode = phase.selectionMode,
            isAdaptivePractice = phase.isAdaptivePractice,
            nextWeakSpots = updatedWeaknessModel.topWeakElements(3),
            totalParticipantTrials = updatedWeaknessModel.totalTrials
        )
    }

    fun resetQuizToSetup() {
        playbackController.cancel()
        _quizPhase.value = QuizPhase.Setup
    }

    fun clearAllQuizData() {
        playbackController.cancel()
        _quizPhase.value = QuizPhase.Setup
        viewModelScope.launch { quizStore.clearAll() }
    }

    fun stopPlayback() {
        _uiState.update { it.copy(activeTrainingItemId = null) }
        playbackController.cancel()
    }

    override fun onCleared() {
        playbackController.cancel()
        super.onCleared()
    }

    private fun applyActiveParticipantLocally(label: String): Pair<UserProfile, Int> {
        val state = storedParticipantProfiles[label] ?: ParticipantProfileState()
        val currentAmp = _uiState.value.profile.amplitudeScale
        val userProfile = state.toUserProfile(currentAmp)
        _uiState.update { current ->
            current.copy(
                activeParticipant = label,
                profile = userProfile,
                profileVersion = state.profileVersion,
                adaptationHistory = state.adaptationHistory,
                knownParticipants = computeKnownParticipants(
                    label,
                    storedParticipantProfiles,
                    _quizRecords.value
                )
            )
        }
        return userProfile to state.profileVersion
    }

    private fun computeKnownParticipants(
        active: String,
        profiles: Map<String, ParticipantProfileState>,
        records: List<QuizRecord>
    ): List<String> = (profiles.keys + records.map { it.participant } + active)
        .distinct()
        .sorted()

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(HapticLangViewModel::class.java)) {
                return HapticLangViewModel(container) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
