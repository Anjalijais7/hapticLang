# HapticLang Architecture

HapticLang is **offline-first**: Jetpack DataStore on the device is the source of truth (there is no Room database), and **guest mode is the default** so every feature works with no account. Optional email/password accounts use **Firebase Authentication**, and quiz records, device calibration, and per-participant profiles sync to **Cloud Firestore** under `users/{uid}/...` with Firestore security rules limiting each user to their own data.

## 1. Tech Stack
| Layer | Choice | Why |
|---|---|---|
| Language | **Kotlin** | Standard language for modern Android |
| UI | **Jetpack Compose** (`ui`, `ui-graphics`, `material3`, `activity-compose` via Compose BOM) | Declarative UI, Canvas charts, and state-driven tab shell in `MainActivity` |
| Architecture | **MVVM**: `HapticLangViewModel` + `StateFlow`, unidirectional data flow | Testable, lifecycle-safe state |
| Local data (source of truth) | **Jetpack DataStore Preferences** (`androidx.datastore:datastore-preferences`) | Stores settings/profiles (`ProfileStore`) and JSON-serialized quiz records (`QuizStore`); no Room |
| Optional cloud sync | **Firebase Authentication** + **Cloud Firestore** (`firebase-bom`, `firebase-auth`, `firebase-firestore`, `kotlinx-coroutines-play-services`) | Optional email/password accounts and offline-persistent cloud sync under `users/{uid}/...` |
| DI | Manual `AppContainer` | Simple dependency wiring with no DI framework |
| Build | Gradle Kotlin DSL + version catalog (`gradle/libs.versions.toml`) | Applies `google-services` plugin only if `app/google-services.json` exists |
| Testing | **JUnit 4** (`junit:junit`), plus AndroidX JUnit / Espresso / Compose UI Test in `app/build.gradle.kts` | Pure-Kotlin JVM unit tests for domain and cloud merge/error-mapping logic |
| Platform APIs | `VibratorManager` (API 31+) / `Vibrator` (API 26–30), `VibrationEffect.createWaveform` | Haptic playback and capability detection |
| Min SDK | 26 | Required for `VibrationEffect` with amplitude control |

## 2. Layers
```
ui/        Compose screens, reusable Canvas/Material 3 components, results insights, theme, ViewModel, PlaybackController
             screens/     WelcomeScreen, ComposerScreen (Message + Phrases), TrainScreen, QuizScreen, ResultsScreen, SettingsScreen
             components/  HapticComponents, PatternVisualizer, AccountAuthForm
             results/     ChartInsights
             theme/       Color, Type, Theme
domain/    PURE Kotlin, zero Android imports (fast JVM unit tests)
             model/       HapticMessage, enums, HapticPattern, Segment, RenderContext, UserProfile
             codec/       HapticCodec (2-byte wire format: domain 0 navigation, domain 1 phrases)
             encode/      HapticEncoder, HapticDecoder, HapticTimings
             phrase/      PhraseCatalog (8 fixed phrases), PhraseEncoder
             train/       TrainingCatalog (11 elements across 4 field sections)
             quiz/        QuizEngine, QuizModels, Scoring, ResultsAnalyzer, WeaknessModel
             profile/     PersonalisationEngine, ProfileValidator
data/      Jetpack DataStore Preferences + org.json serialization (local source of truth)
             ProfileStore (device settings, calibration timestamps, dataOwnerUid, per-participant profiles & history)
             QuizStore    (QuizRecord list with stable IDs and selectionMode stored as a JSON array in DataStore)
             WelcomeGate  (WelcomeChoice + pure first-launch Welcome gate logic)
             cloud/       AccountOwnership (single-owner transition/upload-guard rules), AuthRepository,
                          AuthErrorMapper, CloudSyncEngine (pure merge/migration), CloudSyncRepository, FirebaseBridge
di/        AppContainer (wires DeviceCapabilities, HapticPlayer, ProfileStore, QuizStore,
                         AuthRepository, CloudSyncRepository)
platform/  DeviceCapabilities, HapticPlayer
```

## 3. Key Types
```kotlin
enum class Direction { LEFT, RIGHT, STRAIGHT, TURN_AROUND }
enum class Urgency { LOW, MEDIUM, HIGH }
enum class Distance { FAR, MID, NEAR }
enum class Confirm { NONE, ACTION_REQUIRED }

data class HapticMessage(
    val urgency: Urgency,
    val direction: Direction,
    val distance: Distance,
    val confirm: Confirm
)

enum class Environment { QUIET, WALKING, POCKET }
enum class CapabilityTier { NONE, ON_OFF, AMPLITUDE, PRIMITIVES }

data class UserProfile(
    val speedScale: Float = 1.0f,
    val fieldGapOffset: Int = 0,
    val tickDuration: Int = HapticTimings.TICK,
    val amplitudeScale: Float = 1.0f,
    val repeatMessage: Boolean = false
)

data class RenderContext(
    val profile: UserProfile = UserProfile(),
    val tier: CapabilityTier = CapabilityTier.AMPLITUDE,
    val environment: Environment = Environment.QUIET,
    val forceFullStrength: Boolean = false
)

// Repeats are unrolled into the arrays; segments carry field labels for PatternVisualizer.
data class HapticPattern(
    val timings: LongArray,
    val amplitudes: IntArray,
    val segments: List<Segment>
)
```
**Pattern invariants** (checked by tests): `timings.size == amplitudes.size`, the first entry is an off period (`0`), and no duration is zero or negative. Playback always uses `repeat = -1`, because `createWaveform` with a repeat index of `0` or more loops forever. `DeviceCapabilities.detectTier` resolves hardware to `NONE`, `ON_OFF`, or `AMPLITUDE` (`PRIMITIVES` is present in `CapabilityTier` for spec compatibility; runtime playback uses waveforms). Every `QuizRecord` also carries a stable `id: String` (`roundId` + trial number for new rounds, or a deterministic fallback assigned by `CloudSyncEngine.migrateLegacyRecords` for legacy records) and `selectionMode: SelectionMode` (`RANDOM` or `ADAPTIVE`, stored locally in `QuizStore`).

## 4. Architecture and Data Flow
Playback flow:
```
UI → ViewModel → domain (codec, encoder / phrase encoder) → PlaybackController → HapticPlayer → Vibrator
                                                                   └──────────→ PatternVisualizer (same clock)
```
User selections in `ComposerScreen` (both the `Message` composer and the 8-item `Phrases` board) or `TrainScreen` pass through `HapticLangViewModel` to `HapticCodec.encode(...)` (producing the 2-byte payload shown in UI) and `HapticEncoder.render(...)` / `PhraseEncoder.render(...)` (producing a `HapticPattern`), which `PlaybackController` sends to `HapticPlayer.play(pattern, tier)` while emitting `PlaybackState` from one `SystemClock.elapsedRealtime()` clock to drive `PatternVisualizer`.

Quiz, adaptive practice, personalisation, and optional sync flow:
```
quiz results → Scoring & WeaknessModel → DataStore → PersonalisationEngine & QuizEngine (adaptive PRACTICE)
                                              ↕ (optional, when signed in & owner matches)
                                     CloudSyncRepository ↔ Firebase Auth/Firestore
```
During a round, `QuizEngine` generates balanced 5- or 10-trial rounds (or `WeaknessModel`-weighted adaptive trials in `PRACTICE` when `Focus on my weak spots` is enabled and `>= 5` answered trials exist), and `HapticLangViewModel` saves each submitted trial into `QuizStore` (JSON in DataStore Preferences). On round completion, `Scoring.scoreRecords` computes per-field and full-message accuracy and feeds `PersonalisationEngine.adapt`, whose updated `UserProfile` and `AdaptationRecord` are persisted per participant label in `ProfileStore`. On the Results tab, `ResultsAnalyzer` excludes `PRACTICE` rounds and pairs each participant's first `PRE` and latest `POST` round, while `ChartInsights` populates the info dialog for every chart card.

When a user optionally signs in with Firebase Authentication (email/password) from `WelcomeScreen` or `SettingsScreen`, `AccountOwnership` enforces single-account ownership of local user data (`dataOwnerUid`):
- Same account (`owner == signedIn`): syncs normally.
- Guest data present (`owner == null && hasLocalUserData`): prompts to adopt local data into the account or start fresh (wiping local user data).
- Different account (`owner != signedIn`): wipes previous account's local user data (keeping device calibration/settings) before downloading the new account's cloud data.
- `AccountOwnership.canUploadUserData` blocks any Firestore upload if `dataOwnerUid != signedInUid`.
- Signing out checks `AccountOwnership.mayHaveUnsyncedData` (warning if offline or unsynced changes exist), wipes local user data, clears `dataOwnerUid`, and resets `hasSeenWelcome` so the Welcome screen is shown next.

When signed in and ownership matches, `CloudSyncRepository` syncs on app start, after sign-in, after each completed round, and via **Sync now** in Settings:
- `users/{uid}/quizRecords/{recordId}`: merges local and cloud records by `id` with zero duplicates (uploading local-only records and saving cloud-only records locally; Firestore rules validate the 24 synced fields).
- `users/{uid}/settings/device`: merges shared device calibration (`amplitudeScale`) via last-write-wins (`updatedAtMs`).
- `users/{uid}/participantProfiles/{label}`: merges per-participant adaptive profiles via last-write-wins (`updatedAtMs`).
- `firestore.rules` limits reads, writes, and deletes to the authenticated owner (`request.auth.uid == userId`) and validates field schemas and bounds.

## 5. Privacy & Guest Mode
- **Guest mode by default:** Every feature works locally with no account; sync failures, offline state, or missing Firebase configuration never crash the app or block quizzes.
- **Minimal cloud data:** When signed in, only the user's email, quiz results, device calibration, and participant profile settings are stored in `users/{uid}/...`. Participant labels (such as `P1`) are anonymous study labels, not real names.
- **Per-account isolation & user control:** Local user data is isolated per `uid` and wiped on account switch or sign-out (while cloud data remains in the user's account). Deleting cloud data (`Delete cloud data` in Settings removes `quizRecords`, `settings`, `participantProfiles`, and `users/{uid}`) leaves local DataStore data on the device untouched.

## 6. Playback, Lifecycle and Platform Details
- **One clock for vibration and visuals:** `PlaybackController` records `SystemClock.elapsedRealtime()` at `play()` and emits `PlaybackState.Playing(progressMs, totalMs)` every 16 ms from that timeline (supporting a `latencyOffsetMs` calibration offset).
- **Getting the vibrator:** `VibratorManager.defaultVibrator` on API 31+, `Context.VIBRATOR_SERVICE` on API 26–30.
- **Cancel on exit:** `DisposableEffect` on lifecycle `ON_PAUSE`/`ON_STOP` in `MainActivity`, tab switches, quiz exit, and `HapticLangViewModel.onCleared()` call `stopPlayback()` / `vibrator.cancel()`, so vibration stops when leaving a screen or backgrounding the app.
- **Permission:** `android.permission.VIBRATE` is declared in `AndroidManifest.xml` (Firebase libraries merge network permissions for optional sync).
- **Waveform API:** `VibrationEffect.createWaveform(timings, amplitudes, -1)` for `AMPLITUDE` devices and `VibrationEffect.createWaveform(timings, -1)` for `ON_OFF` devices.

## 7. Folder Structure
```
firestore.rules
app/src/main/keepRules/rules.keep
app/src/main/java/com/anjali/hapticlang/
  MainActivity.kt
  di/         AppContainer.kt
  data/       ProfileStore.kt, QuizStore.kt, WelcomeGate.kt
    cloud/    AccountOwnership.kt, AuthErrorMapper.kt, AuthRepository.kt,
              CloudSyncEngine.kt, CloudSyncRepository.kt, FirebaseBridge.kt
  platform/   DeviceCapabilities.kt, HapticPlayer.kt
  domain/
    model/    HapticMessage.kt, HapticPattern.kt, RenderContext.kt
    codec/    HapticCodec.kt
    encode/   HapticEncoder.kt, HapticDecoder.kt, HapticTimings.kt
    phrase/   PhraseCatalog.kt, PhraseEncoder.kt
    train/    TrainingCatalog.kt
    quiz/     QuizEngine.kt, QuizModels.kt, Scoring.kt, ResultsAnalyzer.kt, WeaknessModel.kt
    profile/  PersonalisationEngine.kt, ProfileValidator.kt
  ui/
    HapticLangViewModel.kt, PlaybackController.kt
    components/ AccountAuthForm.kt, HapticComponents.kt, PatternVisualizer.kt
    results/    ChartInsights.kt
    screens/    WelcomeScreen.kt, ComposerScreen.kt, TrainScreen.kt, QuizScreen.kt,
                ResultsScreen.kt, SettingsScreen.kt, PlaceholderScreens.kt
    theme/      Color.kt, Theme.kt, Type.kt
app/src/test/java/com/anjali/hapticlang/
  AccountOwnershipTest.kt, AdaptiveQuizEngineTest.kt, AuthErrorMapperTest.kt, BudgetTest.kt,
  ChartInsightsTest.kt, CloudSyncMergeTest.kt, CodecTest.kt, ConformanceTest.kt,
  DistinguishabilityTest.kt, ExampleUnitTest.kt, GapRulesTest.kt, JitterTest.kt,
  PatternValidityTest.kt, PersonalisationEngineTest.kt, PhraseTest.kt, ProfileValidatorTest.kt,
  QuizEngineTest.kt, ResultsAnalyzerTest.kt, ResultsRoundAssignmentTest.kt, ScoringTest.kt,
  TrainingCatalogTest.kt, WeaknessModelTest.kt, WelcomeGateTest.kt, WelcomePostSignOutTest.kt
docs/
  PRD.md, HAPTIC_SPEC.md, ARCHITECTURE.md, TASKS.md, assets/logo.png
```

## 8. Design Decisions & How to Build
- **Offline-first, guest mode default:** DataStore stays the local source of truth; cloud auth and Firestore sync are purely additive and optional.
- **Domain is pure Kotlin:** all 72 navigation messages, 8 phrases, codec round-trips, weakness modeling, scoring, results analysis, personalisation rules, `CloudSyncEngine` merge/migration, and `AccountOwnership` rules run as fast JVM unit tests with zero Android or Firebase dependencies.
- **Amplitude carries no meaning:** environment presets and user calibration never alter what a message encodes.
- **One timeline:** `PlaybackController` feeds both the vibrator and `PatternVisualizer` so visuals stay synchronized with haptics (and still work in visual-only mode on `NONE` devices).
- **How to build:** Cloud login and sync require `app/google-services.json` (plus Email/Password Auth and Cloud Firestore enabled in Firebase). If `app/google-services.json` is absent, `app/build.gradle.kts` skips applying the `google-services` plugin, the project still compiles, and the app runs in guest mode with `"Cloud sync isn't set up in this build"` shown in Settings and Welcome.

## 9. Testing
- **JVM unit tests (`./gradlew test`, 88 tests across 24 suites):** `AccountOwnershipTest`, `AdaptiveQuizEngineTest`, `AuthErrorMapperTest`, `BudgetTest`, `ChartInsightsTest`, `CloudSyncMergeTest`, `CodecTest`, `ConformanceTest`, `DistinguishabilityTest`, `ExampleUnitTest`, `GapRulesTest`, `JitterTest`, `PatternValidityTest`, `PersonalisationEngineTest`, `PhraseTest`, `ProfileValidatorTest`, `QuizEngineTest`, `ResultsAnalyzerTest`, `ResultsRoundAssignmentTest`, `ScoringTest`, `TrainingCatalogTest`, `WeaknessModelTest`, `WelcomeGateTest`, and `WelcomePostSignOutTest`.
- **Build verification (`./gradlew assembleDebug`):** compiles resources, Compose UI, and debug APK.
- **Manual:** in hand vs pocket vs table, case on vs off, Quiet vs Walking vs Pocket mode, vibration switched off in system settings, and guest vs signed-in sync/offline/account-switch flows.
- **User pilot:** PRE-training and POST-training rounds logged locally (and optionally synced per user) under anonymous participant labels (`P1..Pn`) and inspected in the Results tab.
