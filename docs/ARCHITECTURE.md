# HapticLang Architecture

HapticLang is **fully offline**: it has no backend, no network access (`android.permission.VIBRATE` is the only manifest permission), and no authentication. Participants are identified only by anonymous local labels (default `P1`).

## 1. Tech Stack
| Layer | Choice | Why |
|---|---|---|
| Language | **Kotlin** | Standard language for modern Android |
| UI | **Jetpack Compose** (`ui`, `ui-graphics`, `material3`, `activity-compose` via Compose BOM) | Declarative UI, Canvas charts, and state-driven tab shell in `MainActivity` |
| Architecture | **MVVM**: `HapticLangViewModel` + `StateFlow`, unidirectional data flow | Testable, lifecycle-safe state |
| Local data | **Jetpack DataStore Preferences** (`androidx.datastore:datastore-preferences`) | Stores settings/profiles (`ProfileStore`) and JSON-serialized quiz records (`QuizStore`) |
| DI | Manual `AppContainer` | Simple dependency wiring with no DI framework |
| Build | Gradle Kotlin DSL + version catalog (`gradle/libs.versions.toml`) | Standard Android build setup |
| Testing | **JUnit 4** (`junit:junit`), plus AndroidX JUnit / Espresso / Compose UI Test in `app/build.gradle.kts` | Pure-Kotlin JVM unit tests for domain logic |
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
data/      Jetpack DataStore Preferences + org.json serialization
             ProfileStore (device settings + per-participant profiles & adaptation history)
             QuizStore    (QuizRecord list stored as a JSON array in DataStore)
di/        AppContainer (wires DeviceCapabilities, HapticPlayer, ProfileStore, QuizStore)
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
**Pattern invariants** (checked by tests): `timings.size == amplitudes.size`, the first entry is an off period (`0`), and no duration is zero or negative. Playback always uses `repeat = -1`, because `createWaveform` with a repeat index of `0` or more loops forever. `DeviceCapabilities.detectTier` resolves hardware to `NONE`, `ON_OFF`, or `AMPLITUDE` (`PRIMITIVES` is present in `CapabilityTier` for spec compatibility; runtime playback uses waveforms).

## 4. Architecture and Data Flow
Playback flow:
```
UI → ViewModel → domain (codec, encoder) → HapticPlayer → Vibrator
```
Specifically, user selections in `ComposerScreen` or `TrainScreen` pass through `HapticLangViewModel` to `HapticCodec.encode(message)` (producing the 2-byte payload shown in UI) and `HapticEncoder.render(message, renderContext)` (producing a `HapticPattern`), which `PlaybackController` sends to `HapticPlayer.play(pattern, tier)` while emitting `PlaybackState` from one `SystemClock.elapsedRealtime()` clock to drive `PatternVisualizer`.

Quiz and personalisation flow:
```
quiz results → Scoring → DataStore → PersonalisationEngine
```
During a round, `QuizEngine` generates balanced trials, `HapticLangViewModel` records each submitted trial into `QuizStore` (JSON in DataStore Preferences), and on round completion `Scoring.scoreRecords` computes per-field and full-message accuracy. Those accuracies feed `PersonalisationEngine.adapt`, whose updated `UserProfile` and `AdaptationRecord` are saved per anonymous participant label in `ProfileStore` (DataStore Preferences) and read back by `ResultsAnalyzer` on the Results tab.

## 5. Playback, Lifecycle and Platform Details
- **One clock for vibration and visuals:** `PlaybackController` records `SystemClock.elapsedRealtime()` at `play()` and emits `PlaybackState.Playing(progressMs, totalMs)` every 16 ms from that timeline (supporting a `latencyOffsetMs` calibration offset).
- **Getting the vibrator:** `VibratorManager.defaultVibrator` on API 31+, `Context.VIBRATOR_SERVICE` on API 26–30.
- **Cancel on exit:** `DisposableEffect` on lifecycle `ON_PAUSE`/`ON_STOP` in `MainActivity`, tab switches, quiz exit, and `HapticLangViewModel.onCleared()` call `stopPlayback()` / `vibrator.cancel()`, so vibration stops when leaving a screen or backgrounding the app.
- **Permission:** `android.permission.VIBRATE` only.
- **Waveform API:** `VibrationEffect.createWaveform(timings, amplitudes, -1)` for `AMPLITUDE` devices and `VibrationEffect.createWaveform(timings, -1)` for `ON_OFF` devices.

## 6. Folder Structure
```
app/src/main/java/com/anjali/hapticlang/
  MainActivity.kt
  di/         AppContainer.kt
  data/       ProfileStore.kt, QuizStore.kt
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
  BudgetTest.kt, CodecTest.kt, ConformanceTest.kt, DistinguishabilityTest.kt,
  ExampleUnitTest.kt, GapRulesTest.kt, JitterTest.kt, PatternValidityTest.kt,
  PersonalisationEngineTest.kt, ProfileValidatorTest.kt, QuizEngineTest.kt,
  ResultsAnalyzerTest.kt, ScoringTest.kt, TrainingCatalogTest.kt
docs/
  PRD.md, HAPTIC_SPEC.md, ARCHITECTURE.md, TASKS.md
```

## 7. Design Decisions
- **Fully offline, privacy by default:** no backend, no network access, no authentication, and all quiz records and adaptive profiles stay on-device in Jetpack DataStore under anonymous participant labels.
- **Domain is pure Kotlin:** all 72 messages, codec round-trips, scoring, results analysis, and personalisation rules run as fast JVM unit tests with zero Android dependencies.
- **Amplitude carries no meaning:** environment presets and user calibration never alter what a message encodes.
- **One timeline:** `PlaybackController` feeds both the vibrator and `PatternVisualizer` so visuals stay synchronized with haptics (and still work in visual-only mode on `NONE` devices).

## 8. Testing
- **JVM unit tests (`./gradlew test`):** `CodecTest`, `ConformanceTest`, `DistinguishabilityTest`, `GapRulesTest`, `JitterTest`, `PatternValidityTest`, `BudgetTest`, `TrainingCatalogTest`, `QuizEngineTest`, `ScoringTest`, `ResultsAnalyzerTest`, `PersonalisationEngineTest`, and `ProfileValidatorTest`.
- **Build verification (`./gradlew assembleDebug`):** compiles resources, Compose UI, and debug APK.
- **Manual:** in hand vs pocket, case on vs off, Quiet vs Walking mode, and vibration switched off in system settings.
- **User pilot:** PRE-training and POST-training rounds logged locally under anonymous participant labels and inspected in the Results tab.
