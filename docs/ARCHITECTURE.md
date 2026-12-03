# HapticLang Architecture

## 1. Tech Stack
| Layer | Choice | Why |
|---|---|---|
| Language | **Kotlin** | The standard language for modern Android |
| UI | **Jetpack Compose** (Material 3) + Navigation Compose | Current Android UI toolkit |
| Architecture | **MVVM**: `ViewModel` + `StateFlow`, unidirectional data flow | Testable, reviewer-friendly |
| Async | **Kotlin Coroutines + Flow** | Playback timeline, quiz flow |
| Local data | **Room** (quiz history) + **DataStore** (user profile) | Idiomatic persistence |
| DI | Manual `AppContainer` (no framework) | Keeps the build simple; Hilt is optional |
| Build | Gradle Kotlin DSL + version catalog | Standard setup |
| Testing | JUnit4 + `kotlinx-coroutines-test` | Pure-Kotlin domain tests |
| Platform APIs | `VibratorManager` (API 31+) / `Vibrator` (API 26-30), `VibrationEffect.createWaveform`, `SensorManager` (stretch) | Haptics |
| CI (stretch) | GitHub Actions: `./gradlew test assembleDebug` | Shows engineering hygiene |
| Min SDK | 26 | `VibrationEffect` with amplitudes |

If time gets tight, drop Room and store quiz history as JSON in DataStore.

## 2. Layers
```
ui/        Compose screens + ViewModels (Home, Calibration, Composer, Training, Quiz, Results)
domain/    PURE Kotlin, no Android imports (fast unit tests)
             model/    HapticMessage, enums, HapticPattern, Segment, RenderContext
             codec/    HapticCodec (2-byte wire format)
             encode/   HapticEncoder, HapticDecoder
             quiz/     QuizEngine, Scoring (accuracy, chance-corrected, confusion matrix)
             profile/  PersonalisationEngine
data/      Room (QuizRecord), DataStore (UserProfile), repositories
platform/  HapticPlayer, DeviceCapabilities, MotionMonitor (stretch)
```

## 3. Key Types
```kotlin
enum class Direction { LEFT, RIGHT, STRAIGHT, TURN_AROUND }
enum class Urgency { LOW, MEDIUM, HIGH }
enum class Distance { FAR, MID, NEAR }
enum class Confirm { NONE, ACTION_REQUIRED }

data class HapticMessage(val urgency: Urgency, val direction: Direction,
                         val distance: Distance, val confirm: Confirm)

enum class Environment { QUIET, WALKING, POCKET }
enum class CapabilityTier { NONE, ON_OFF, AMPLITUDE, PRIMITIVES }

data class UserProfile(val speedScale: Float, val fieldGapOffset: Int,
                       val tickDuration: Int, val amplitudeScale: Float,
                       val repeatMessage: Boolean)

data class RenderContext(val profile: UserProfile, val tier: CapabilityTier,
                         val environment: Environment, val forceFullStrength: Boolean)

// Repeats are unrolled into the arrays; segments carry field labels for the visualiser.
data class HapticPattern(val timings: LongArray, val amplitudes: IntArray,
                         val segments: List<Segment>)
```
**Pattern invariants** (checked by tests): `timings.size == amplitudes.size`, the first entry is an off period, no zero or negative durations. Playback always uses `repeat = -1`, because `createWaveform` with a repeat index of 0 or more loops forever.

## 4. Data Flow
```
User picks message
  -> HapticCodec.encode(message)            (2-byte payload, shown in UI)
  -> HapticEncoder.render(message, context) (HapticPattern)
  -> PlaybackController.start(pattern)
        |- HapticPlayer.play(pattern)       (vibrates)
        |- progress Flow from one clock     (drives PatternVisualizer)
```
Quiz:
```
QuizEngine.nextTrial() -> play hidden -> user answers
  -> Scoring + QuizRecord (with context tags) -> Room
  -> PersonalisationEngine.update(profile) -> DataStore
```

## 5. Playback, Lifecycle and Platform Details
- **One clock for vibration and visuals.** `PlaybackController` records `SystemClock.elapsedRealtime()` at `play()` and emits progress from that same timeline; it can apply a small `latencyOffsetMs` tuned on your phone, since `Vibrator` has no progress callback.
- **Getting the vibrator:** `VibratorManager.defaultVibrator` on API 31+, `Context.VIBRATOR_SERVICE` on API 26-30.
- **Cancel on exit:** call `vibrator.cancel()` when the screen stops (`DisposableEffect` / `ViewModel.onCleared`), so nothing keeps buzzing in the background.
- **Permission:** `android.permission.VIBRATE` only.
- **Why `createWaveform`:** it is the simplest API that supports timing plus amplitude from API 26. Newer APIs (compositions and primitives) are used only in stretch Tier 3, behind `arePrimitivesSupported`, because one unsupported primitive makes a whole composition fail.

## 6. Folder Structure
```
app/src/main/java/.../hapticlang/
  ui/ (screens, viewmodels, components/PatternVisualizer.kt)
  domain/ (model, codec, encode, quiz, profile)
  data/ (db, datastore, repository)
  platform/ (HapticPlayer, DeviceCapabilities, MotionMonitor)
app/src/test/java/.../hapticlang/
  CodecTest, ConformanceTest, DistinguishabilityTest, JitterTest, BudgetTest
docs/  PRD.md, HAPTIC_SPEC.md, ARCHITECTURE.md, TASKS.md
```

## 7. Design Decisions
- **Domain is pure Kotlin**, so all 72 messages are verified on your laptop in seconds.
- **Amplitude carries no meaning**, so environment and calibration can never change what a message says.
- **One timeline** feeds the vibration and the visualiser, so the demo always matches.
- **No backend:** everything stays on the device (privacy by default).

## 8. Testing
- Unit tests: the seven tests listed in HAPTIC_SPEC.md Section 11.
- Manual: in hand vs pocket, case on vs off, Quiet vs Walking mode, vibration switched off in system settings.
- User pilot: at least 5 people, pre-training and post-training rounds, logged in the app.
