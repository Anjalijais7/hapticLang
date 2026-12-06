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
ui/        Compose screens, reusable Canvas/Material 3 components, theme, ViewModel, PlaybackController
             screens/     ComposerScreen, TrainScreen, QuizScreen, ResultsScreen, SettingsScreen
             components/  HapticComponents, PatternVisualizer
             theme/       Color, Type, Theme
domain/    PURE Kotlin, zero Android imports (fast JVM unit tests)
             model/       HapticMessage, enums, HapticPattern, Segment, RenderContext, UserProfile
             codec/       HapticCodec (2-byte wire format)
             encode/      HapticEncoder, HapticDecoder, HapticTimings
             train/       TrainingCatalog (11 elements across 4 field sections)
             quiz/        QuizEngine, QuizModels, Scoring, ResultsAnalyzer
             profile/     PersonalisationEngine, ProfileValidator
data/      Jetpack DataStore Preferences + org.json serialization (local source of truth)
             ProfileStore (device settings, calibration timestamps, per-participant profiles & history)
             QuizStore    (QuizRecord list with stable IDs stored as a JSON array in DataStore)
             cloud/       AuthRepository, AuthErrorMapper, CloudSyncEngine (pure merge/migration),
                          CloudSyncRepository, FirebaseBridge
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
**Pattern invariants** (checked by tests): `timings.size == amplitudes.size`, the first entry is an off period (`0`), and no duration is zero or negative. Playback always uses `repeat = -1`, because `createWaveform` with a repeat index of `0` or more loops forever. `DeviceCapabilities.detectTier` resolves hardware to `NONE`, `ON_OFF`, or `AMPLITUDE` (`PRIMITIVES` is present in `CapabilityTier` for spec compatibility; runtime playback uses waveforms). Every `QuizRecord` also carries a stable `id: String` (`roundId` + trial number for new rounds, or a deterministic fallback assigned by `CloudSyncEngine.migrateLegacyRecords` for legacy records).

## 4. Architecture and Data Flow
Playback flow:
```
UI → ViewModel → domain (codec, encoder) → HapticPlayer → Vibrator
```
User selections in `ComposerScreen` or `TrainScreen` pass through `HapticLangViewModel` to `HapticCodec.encode(message)` (producing the 2-byte payload shown in UI) and `HapticEncoder.render(message, renderContext)` (producing a `HapticPattern`), which `PlaybackController` sends to `HapticPlayer.play(pattern, tier)` while emitting `PlaybackState` from one `SystemClock.elapsedRealtime()` clock to drive `PatternVisualizer`.

Quiz, personalisation, and optional sync flow:
```
quiz results → Scoring → DataStore → PersonalisationEngine
                             ↕ (optional, when signed in)
                    CloudSyncRepository ↔ Firebase Auth/Firestore
```
During a round, `QuizEngine` generates balanced trials and `HapticLangViewModel` saves each submitted trial into `QuizStore` (JSON in DataStore Preferences). On round completion, `Scoring.scoreRecords` computes per-field and full-message accuracy and feeds `PersonalisationEngine.adapt`, whose updated `UserProfile` and `AdaptationRecord` are persisted per participant label in `ProfileStore` and read by `ResultsAnalyzer` on the Results tab.

When a user optionally signs in with Firebase Authentication (email/password), `CloudSyncRepository` syncs on app start, after sign-in, after each completed round, and via **Sync now** in Settings:
- `users/{uid}/quizRecords/{recordId}`: merges local and cloud records by `id` with zero duplicates (uploading local-only records and saving cloud-only records locally).
- `users/{uid}/settings/device`: merges shared device calibration (`amplitudeScale`) via last-write-wins (`updatedAtMs`).
- `users/{uid}/participantProfiles/{label}`: merges per-participant adaptive profiles via last-write-wins (`updatedAtMs`).
- `firestore.rules` limits reads, writes, and deletes to the authenticated owner (`request.auth.uid == userId`) and validates field schemas and bounds.

## 5. Privacy & Guest Mode
- **Guest mode by default:** Every feature works locally with no account; sync failures, offline state, or missing Firebase configuration never crash the app or block quizzes.
- **Minimal cloud data:** When signed in, only the user's email, quiz results, device calibration, and participant profile settings are stored in `users/{uid}/...`. Participant labels (such as `P1`) are anonymous study labels, not real names.
- **User control:** Signing out or deleting cloud data (`Delete cloud data` in Settings removes `quizRecords`, `settings`, `participantProfiles`, and `users/{uid}`) leaves local DataStore data on the device untouched.

## 6. Playback, Lifecycle and Platform Details
- **One clock for vibration and visuals:** `PlaybackController` records `SystemClock.elapsedRealtime()` at `play()` and emits `PlaybackState.Playing(progressMs, totalMs)` every 16 ms from that timeline (supporting a `latencyOffsetMs` calibration offset).
- **Getting the vibrator:** `VibratorManager.defaultVibrator` on API 31+, `Context.VIBRATOR_SERVICE` on API 26–30.
- **Cancel on exit:** `DisposableEffect` on lifecycle `ON_PAUSE`/`ON_STOP` in `MainActivity`, tab switches, quiz exit, and `HapticLangViewModel.onCleared()` call `stopPlayback()` / `vibrator.cancel()`, so vibration stops when leaving a screen or backgrounding the app.
- **Permission:** `android.permission.VIBRATE` is declared in `AndroidManifest.xml` (Firebase libraries merge network permissions for optional sync).
- **Waveform API:** `VibrationEffect.createWaveform(timings, amplitudes, -1)` for `AMPLITUDE` devices and `VibrationEffect.createWaveform(timings, -1)` for `ON_OFF` devices.

## 7. Folder Structure
```
firestore.rules
app/src/main/java/com/anjali/hapticlang/
  MainActivity.kt
  di/         AppContainer.kt
  data/       ProfileStore.kt, QuizStore.kt
    cloud/    AuthErrorMapper.kt, AuthRepository.kt, CloudSyncEngine.kt,
              CloudSyncRepository.kt, FirebaseBridge.kt
  platform/   DeviceCapabilities.kt, HapticPlayer.kt
  domain/
    model/    HapticMessage.kt, HapticPattern.kt, RenderContext.kt
    codec/    HapticCodec.kt
    encode/   HapticEncoder.kt, HapticDecoder.kt, HapticTimings.kt
    train/    TrainingCatalog.kt
    quiz/     QuizEngine.kt, QuizModels.kt, Scoring.kt, ResultsAnalyzer.kt
    profile/  PersonalisationEngine.kt, ProfileValidator.kt
  ui/
    HapticLangViewModel.kt, PlaybackController.kt
    components/ HapticComponents.kt, PatternVisualizer.kt
    screens/    ComposerScreen.kt, TrainScreen.kt, QuizScreen.kt, ResultsScreen.kt, SettingsScreen.kt
    theme/      Color.kt, Theme.kt, Type.kt
app/src/test/java/com/anjali/hapticlang/
  AuthErrorMapperTest.kt, BudgetTest.kt, CloudSyncMergeTest.kt, CodecTest.kt,
  ConformanceTest.kt, DistinguishabilityTest.kt, ExampleUnitTest.kt, GapRulesTest.kt,
  JitterTest.kt, PatternValidityTest.kt, PersonalisationEngineTest.kt, ProfileValidatorTest.kt,
  QuizEngineTest.kt, ResultsAnalyzerTest.kt, ScoringTest.kt, TrainingCatalogTest.kt
docs/
  PRD.md, HAPTIC_SPEC.md, ARCHITECTURE.md, TASKS.md
```

## 8. Design Decisions & How to Build
- **Offline-first, guest mode default:** DataStore stays the local source of truth; cloud auth and Firestore sync are purely additive and optional.
- **Domain is pure Kotlin:** all 72 messages, codec round-trips, scoring, results analysis, personalisation rules, and `CloudSyncEngine` merge/migration logic run as fast JVM unit tests with zero Android or Firebase dependencies.
- **Amplitude carries no meaning:** environment presets and user calibration never alter what a message encodes.
- **One timeline:** `PlaybackController` feeds both the vibrator and `PatternVisualizer` so visuals stay synchronized with haptics (and still work in visual-only mode on `NONE` devices).
- **How to build:** Cloud login and sync require `app/google-services.json` (plus Email/Password Auth and Cloud Firestore enabled in Firebase). If `app/google-services.json` is absent, `app/build.gradle.kts` skips applying the `google-services` plugin, the project still compiles, and the app runs in guest mode with `"Cloud sync isn't set up in this build"` shown in Settings.

## 9. Testing
- **JVM unit tests (`./gradlew test`):** `CodecTest`, `ConformanceTest`, `DistinguishabilityTest`, `GapRulesTest`, `JitterTest`, `PatternValidityTest`, `BudgetTest`, `TrainingCatalogTest`, `QuizEngineTest`, `ScoringTest`, `ResultsAnalyzerTest`, `PersonalisationEngineTest`, `ProfileValidatorTest`, `CloudSyncMergeTest`, and `AuthErrorMapperTest`.
- **Build verification (`./gradlew assembleDebug`):** compiles resources, Compose UI, and debug APK.
- **Manual:** in hand vs pocket, case on vs off, Quiet vs Walking mode, vibration switched off in system settings, and guest vs signed-in sync/offline flows.
- **User pilot:** PRE-training and POST-training rounds logged locally (and optionally synced per user) under anonymous participant labels and inspected in the Results tab.
