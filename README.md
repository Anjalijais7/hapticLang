<p align="center">
  <img src="docs/assets/logo.png" width="120" alt="HapticLang logo" />
</p>

<h1 align="center">HapticLang: A Universal Haptic Communication Layer</h1>

<p align="center">
  An offline-first tactile communication layer for Android that encodes structured meaning into locally calibrated vibration patterns and a 2-byte wire format.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-min%20SDK%2026-3DDC84?logo=android&logoColor=white" alt="Android min SDK 26" />
  <img src="https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-BOM%202026.02.01-4285F4?logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/github/v/release/Anjalijais7/hapticLang?label=Release" alt="GitHub Release" />
</p>

<p align="center">
  SNH-AD-02 submission, App Development track
</p>

## Table of Contents

- [The Problem and Our Solution](#the-problem-and-our-solution)
- [Highlights](#highlights)
- [The Haptic Language](#the-haptic-language)
- [Architecture](#architecture)
- [App Development Track Checklist](#app-development-track-checklist)
- [Tech Stack](#tech-stack)
- [Screenshots](#screenshots)
- [Testing](#testing)
- [Pilot Study](#pilot-study)
- [Getting Started](#getting-started)
- [Privacy and Security](#privacy-and-security)
- [Honest Limitations](#honest-limitations)
- [Future Work](#future-work)
- [Project Structure](#project-structure)
- [Documentation and Author](#documentation-and-author)

---

## The Problem and Our Solution

**The Problem:** Phones rely heavily on screens and audio. Touch is mostly reduced to a single generic buzz, so users cannot tell what an alert means or how urgent it is without looking at the screen.

**Our Solution:** HapticLang defines a structured, machine-readable tactile language for Android. It encodes four fields—**urgency**, **direction**, **distance**, and **confirmation**—into **72 distinct vibration patterns** built from **11 encoded elements**, plus **8 quick-tap communicative phrases** on a second codec domain. It follows *one invariant code, locally calibrated rendering*: the semantic payload never changes, while strength, spacing, tick duration, and repetition adapt to the phone's vibrator hardware, the user's learning profile, and the listening environment.

---

## Highlights

- **Message Composer**: Interactive `Urgency`, `Direction`, `Distance`, and `Confirm` selectors, live `0x.. 0x..` 2-byte wire payload badge, capability tier indicator, environment selector, and `Play`/`Replay`/`Stop` controls.
- **72-Message Navigation Language**: Combines 3 urgencies, 4 directions, 3 distances, and 2 confirmation states (`3 × 4 × 3 × 2 = 72`) separated by explicit `FIELD_GAP` silences (`400 ms` baseline).
- **2-Byte Wire Format (`HapticCodec`)**: Versioned `ByteArray(2)` payload supporting Domain `0` (navigation messages) and Domain `1` (phrases), with safe `DecodeResult.Error` handling for invalid versions, domains, or lengths.
- **Phrase Board**: Segmented `Phrases` view inside the Composer tab with 8 quick-tap phrases (`Yes`, `No`, `Thank you`, `Slow down`, `Need water`, `Come here`, `Stop`, `I need help`) encoded via Domain `1` (`0x11 0x00`–`0x11 0x07`).
- **Guided Training (`TrainScreen`)**: Four swipeable `HorizontalPager` tabs (`Urgency`, `Direction`, `Distance`, `Confirm`) covering all 11 elements from `TrainingCatalog` with memory aids and field-highlighted visual previews.
- **Structured Quiz (`QuizScreen`)**: Configurable 5- or 10-trial rounds across `PRE-training` (feedback locked off), `PRACTICE`, and `POST-training` (distinct trial sequence from `PRE`), with `Hand`/`Pocket`/`Table` holding tags, `On`/`Off` case tags, and up to 2 replays per trial.
- **Adaptive Practice & Weak Spots (`WeaknessModel`)**: Exponentially decayed error tracking (`halfLifeTrials = 20.0`, Laplace smoothing) powers the `Weak spots` card in Quiz Setup and weighted `PRACTICE` sampling (`Focus on my weak spots`) once 5+ answered trials are recorded.
- **Results Dashboard & Info Panels (`ResultsScreen`)**: Participant and device-model filters, overall recognition hero card with `POST` sparkline, interactive `PRE` vs `POST` field bar chart with 80% target and chance-floor diamonds, 2×2 `RingGauge` grid, per-participant trend chart, swipeable confusion heat-map matrices, ranked confused pairs, and `ChartInsights` info dialogs on every card (`PRACTICE` rounds excluded; first `PRE` and latest `POST` paired per participant).
- **Per-Participant Personalisation (`PersonalisationEngine`)**: Adapts `speedScale` (`0.8x`–`1.2x`), `fieldGapOffset` (`0`–`+100 ms`), `tickDuration` (`60`–`100 ms`), and `repeatMessage` per participant label (`P1`, etc.) after each completed round, storing the last 10 adaptation records.
- **Environment Modes**: Manual `QUIET`, `WALKING`, and `POCKET` presets adjust amplitude multiplier (`1.0x`, `1.25x`, `1.5x`), field-gap multiplier (`1.0x`, `1.3x`, `1.3x`, capped at `600 ms`), and automatic message repetition (`WALKING` and `POCKET` play twice).
- **Calibration & Capability Tiers**: Hardware detection via `DeviceCapabilities` (`NONE`, `ON_OFF`, `AMPLITUDE`; `PRIMITIVES` defined in the enum for spec compatibility), onboarding `amplitudeScale` calibration (`0.6x`–`1.5x`), `Force full-strength mode` toggle for single-device fallback comparisons, and visual-only mode when `NONE` is detected.
- **Synchronised Visualiser (`PatternVisualizer`)**: Renders colour-coded field bands, pulse bars, field brackets, repeat dividers, and a moving white playhead from the same `SystemClock.elapsedRealtime()` timeline as `HapticPlayer`.
- **Optional Accounts & Cloud Sync**: Guest mode works fully offline by default; first-launch `WelcomeScreen` and Settings `Account` card support optional Firebase email/password sign-in, sign-up, password reset, manual/auto Cloud Firestore sync under `users/{uid}/...`, and `Delete cloud data`.
- **Per-Account Data Isolation (`AccountOwnership`)**: Enforces single-account ownership (`dataOwnerUid`) on local user data, prompts to adopt or discard existing guest data on sign-in, wipes prior account data on account switch or sign-out (while keeping shared device calibration), and blocks uploads if ownership mismatches.

---

## The Haptic Language

Every baseline navigation message follows a fixed four-slot sequence separated by `FIELD_GAP = 400 ms` (with `DIR_GAP = 150 ms`, `TICK_GAP = 110 ms`, `TAP = 100 ms`, `LONG = 450 ms`, `TICK = 70 ms`, `MIN_PULSE = 60 ms`, `CONFIRM_PULSE = 120 ms`, and `REPEAT_GAP = max(1000, 3 × FIELD_GAP)`):

```text
[1. Urgency] --FIELD_GAP-- [2. Direction] --FIELD_GAP-- [3. Distance] [--FIELD_GAP-- 4. Confirm]
```

### Field Encodings (`HapticTimings`)

**Field 1 — Urgency** (1 pulse; longer means more urgent):

| Value | Constant | Duration (baseline) | Feel |
|---|---|---|---|
| `LOW` | `URGENCY_LOW` | `100 ms` | Short single pulse |
| `MEDIUM` | `URGENCY_MEDIUM` | `250 ms` | Medium single pulse |
| `HIGH` | `URGENCY_HIGH` | `500 ms` | Long single pulse |

**Field 2 — Direction** (pulse count and pulse length):

| Value | Pulses | Intra-field gap (`DIR_GAP`) | Total duration (baseline) | Feel |
|---|---|---|---|---|
| `RIGHT` | `LONG` (`450 ms`) | — | `450 ms` | One long buzz |
| `LEFT` | `TAP, TAP` (`100, 100 ms`) | `150 ms` | `350 ms` | Two quick taps |
| `STRAIGHT` | `TAP, TAP, TAP` (`100, 100, 100 ms`) | `150 ms` | `600 ms` | Three quick taps |
| `TURN_AROUND` | `LONG, LONG` (`450, 450 ms`) | `150 ms` | `1,050 ms` | Two long buzzes |

**Field 3 — Distance** (count of `TICK` pulses; closer = more taps):

| Value | Ticks (`TICK = 70 ms`) | Intra-field gap (`TICK_GAP`) | Total duration (baseline) | Feel |
|---|---|---|---|---|
| `FAR` | 1 tick (`70 ms`) | — | `70 ms` | One tap |
| `MID` | 2 ticks (`70, 70 ms`) | `110 ms` | `250 ms` | Two taps |
| `NEAR` | 3 ticks (`70, 70, 70 ms`) | `110 ms` | `430 ms` | Three taps |

**Field 4 — Confirm** (optional; included only when action is required):

| Value | Pulses | Intra-field gap (`TICK_GAP`) | Total duration (baseline) | Feel |
|---|---|---|---|---|
| `NONE` | Omitted | — | `0 ms` | Field omitted |
| `ACTION_REQUIRED` | `120, 120 ms` (`CONFIRM_PULSE`) | `110 ms` | `350 ms` | Two firm taps at the end |

### Worked Example (`HIGH`, `LEFT`, `NEAR`, `ACTION_REQUIRED`)

Wire payload: `0x10 0x2A` (`version = 1`, `domain = 0`, `direction = 0 (LEFT)`, `urgency = 2 (HIGH)`, `distance = 2 (NEAR)`, `confirm = 1 (ACTION_REQUIRED)`). Baseline duration in `QUIET` mode (`speedScale = 1.0`):

```text
0 ms lead-in (off)
[Urgency: HIGH]        500 ms ON
[FIELD_GAP]            400 ms OFF
[Direction: LEFT]      100 ms ON | 150 ms OFF | 100 ms ON          (350 ms)
[FIELD_GAP]            400 ms OFF
[Distance: NEAR]       70 ms ON | 110 ms OFF | 70 ms ON | 110 ms OFF | 70 ms ON   (430 ms)
[FIELD_GAP]            400 ms OFF
[Confirm: ACTION_REQ]  120 ms ON | 110 ms OFF | 120 ms ON          (350 ms)
---------------------------------------------------------------------------
Total duration = 500 + 400 + 350 + 400 + 430 + 400 + 350 = 2,830 ms
```

Across all 72 messages in baseline `QUIET` mode (`speedScale = 1.0`), durations range from `1,320 ms` (`LOW, LEFT, FAR, NONE`) to `3,530 ms` (`HIGH, TURN_AROUND, NEAR, ACTION_REQUIRED`).

### 2-Byte Wire Format (`HapticCodec`)

| Byte | Bits `7..4` | Bits `3..0` | Description |
|---|---|---|---|
| **Byte 0** | `version` (`4` bits, currently `1`) | `domain` (`4` bits: `0` = Navigation, `1` = Phrases, `2..15` reserved) | Header byte (`0x10` for navigation, `0x11` for phrases) |

| Byte 1 (Domain `0`: Navigation) | Bits `7..6` | Bits `5..4` | Bits `3..2` | Bit `1` | Bit `0` |
|---|---|---|---|---|---|
| **Field** | `direction` (`2` bits) | `urgency` (`2` bits) | `distance` (`2` bits) | `confirm` (`1` bit) | `reserved` (`1` bit, `0`) |
| **Values** | `0`=Left, `1`=Right, `2`=Straight, `3`=Turn around | `0`=Low, `1`=Medium, `2`=High (`3`=Error) | `0`=Far, `1`=Mid, `2`=Near (`3`=Error) | `0`=None, `1`=Action required | Unused (`0`) |

| Byte 1 (Domain `1`: Phrases) | Bits `7..0` |
|---|---|
| **Field** | `phraseId` (`8` bits): `0`=Yes, `1`=No, `2`=Thank you, `3`=Slow down, `4`=Need water, `5`=Come here, `6`=Stop, `7`=I need help (`8..255`=Error) |

---

## Architecture

### a. Layered Architecture

```mermaid
flowchart TD
    UI["UI Layer (Jetpack Compose Screens, PatternVisualizer, ChartInsights)"]
    VM["ViewModel Layer (HapticLangViewModel, PlaybackController)"]
    Domain["Domain Layer - Pure Kotlin (HapticCodec, HapticEncoder, HapticDecoder, PhraseEncoder, QuizEngine, Scoring, ResultsAnalyzer, WeaknessModel, PersonalisationEngine)"]
    Data["Data Layer (ProfileStore, QuizStore via DataStore Preferences, WelcomeGate, AccountOwnership, CloudSyncEngine, CloudSyncRepository, AuthRepository)"]
    Platform["Platform Layer (HapticPlayer, DeviceCapabilities, Android Vibrator / VibratorManager)"]
    Cloud["Optional External Services (Firebase Authentication, Cloud Firestore)"]

    UI --> VM
    VM --> Domain
    VM --> Data
    VM --> Platform
    Data -. "Optional when signed in" .-> Cloud
```

The codebase separates UI, state management, local/cloud data, and Android hardware behind a pure-Kotlin `domain` package with zero Android or Firebase imports. `AppContainer` wires `DeviceCapabilities`, `HapticPlayer`, `ProfileStore`, `QuizStore`, `AuthRepository`, and `CloudSyncRepository` manually into `HapticLangViewModel`. Firebase Auth and Cloud Firestore sit outside the core app loop as an optional sync target.

### b. Message Pipeline

```mermaid
flowchart LR
    Sel["User Selection (Composer / Train / Quiz)"] --> Msg["HapticMessage or Phrase"]
    Msg --> Codec["HapticCodec (2-byte payload)"]
    Msg --> Ctx["RenderContext (UserProfile, CapabilityTier, Environment, forceFullStrength)"]
    Ctx --> Enc["HapticEncoder or PhraseEncoder"]
    Enc --> Pat["HapticPattern (timings, amplitudes, segments)"]
    Pat --> PC["PlaybackController (SystemClock.elapsedRealtime)"]
    PC --> HP["HapticPlayer -> Vibrator (createWaveform, repeat = -1)"]
    PC --> Vis["PatternVisualizer (same timeline)"]
```

A selected `HapticMessage` (or `Phrase`) is encoded in two directions: `HapticCodec` produces the 2-byte wire payload shown in the UI, while `HapticEncoder` (or `PhraseEncoder`) applies `RenderContext` to produce a `HapticPattern` with unrolled repeats and labelled `Segment` entries. `PlaybackController` starts `HapticPlayer` on the device vibrator and emits 16 ms progress ticks from a single `SystemClock.elapsedRealtime()` clock to animate `PatternVisualizer` in lockstep (even on `CapabilityTier.NONE` devices where `HapticPlayer` is a no-op).

### c. Data Flow (Offline-First vs Optional Cloud Sync)

```mermaid
flowchart LR
    UI["Compose UI"] <--> VM["HapticLangViewModel"]
    VM <--> DS["Jetpack DataStore (ProfileStore & QuizStore - Local Source of Truth)"]
    DS -->|"Ownership check: dataOwnerUid == uid"| SyncRepo["CloudSyncRepository (CloudSyncEngine merge)"]
    SyncRepo <-->|"Optional when signed in & online"| FS["Cloud Firestore (users/{uid}/...)"]
```

Jetpack DataStore (`ProfileStore` and `QuizStore`) is always the local source of truth, so guest mode runs completely offline with zero network dependencies. When a user optionally signs in, `CloudSyncRepository` merges `quizRecords` by deterministic ID without duplicates and merges device calibration and participant profiles by `updatedAtMs` last-write-wins. `AccountOwnership` enforces that local user data belongs to at most one `dataOwnerUid` at a time and blocks uploads on any ownership mismatch.

### d. Learning Loop

```mermaid
flowchart LR
    Ans["Quiz Trial Answers (QuizEngine)"] --> Log["QuizStore (QuizRecord)"]
    Log --> Score["Scoring (per-field & full-message accuracy)"]
    Log --> Weak["WeaknessModel (exponential decay + confusion pairs)"]
    Weak -->|"PRACTICE: Focus on my weak spots"| AdaptQ["QuizEngine.generateAdaptiveTrials"]
    AdaptQ --> Ans
    Score --> Pers["PersonalisationEngine.adapt"]
    Pers --> Prof["Updated UserProfile & AdaptationRecord (ProfileStore)"]
    Prof -->|"Next round RenderContext"| Ans
```

Every submitted trial is logged in `QuizStore` and scored by `Scoring` at the end of a round. `PersonalisationEngine` updates `speedScale`, `fieldGapOffset`, `tickDuration`, and `repeatMessage` per participant based on the round's field and overall accuracies, persisting the new profile version in `ProfileStore`. Across rounds, `WeaknessModel` aggregates all answered trials (`PRE`, `PRACTICE`, `POST`) to surface the top 3 weak spots and bias subsequent `PRACTICE` rounds toward difficult elements.

### e. Account-Transition Flow

```mermaid
flowchart TD
    SignIn["Sign In / Sign Up as uid"] --> Check{"AccountOwnership.decideAccountTransition"}
    Check -->|"owner == uid"| Sync["SyncNormally (merge local & cloud)"]
    Check -->|"owner == null & hasLocalUserData"| Prompt["Ask User: Adopt guest data or Start fresh?"]
    Prompt -->|"Add to my account"| Adopt["Set dataOwnerUid = uid & Sync"]
    Prompt -->|"Start fresh"| WipeNew["Wipe local user data, set dataOwnerUid = uid & Sync"]
    Check -->|"owner == null & empty"| Claim["Set dataOwnerUid = uid & Sync"]
    Check -->|"owner != uid (account switch)"| WipeSwitch["Wipe previous account local data, set uid & Sync"]
    SignOut["Sign Out"] --> Guard{"mayHaveUnsyncedData?"}
    Guard -->|"Yes"| Warn["Confirm 'Sign out anyway?'"]
    Guard -->|"No"| Clear["Sign out, wipe local user data, reset Welcome gate"]
    Warn -->|"Confirmed"| Clear
```

On sign-in or startup migration, `AccountOwnership.decideAccountTransition` prevents guest data or a previous user's records from silently merging into a different account. Switching accounts wipes local quiz records and participant profiles (preserving device calibration) before syncing the incoming account, and `canUploadUserData` re-verifies `dataOwnerUid == signedInUid` inside `CloudSyncRepository` right before any Firestore batch write. On sign-out, the app attempts a final sync when online, warns if unsynced local changes could be lost, and then clears local user data and returns to the Welcome screen.

---

## App Development Track Checklist

| Category | Implementation in HapticLang |
|---|---|
| **Platform** | Android (`minSdk 26`, `compileSdk 37`, `targetSdk 37`, portrait `MainActivity`) |
| **Framework** | Kotlin (`2.2.10`) + Jetpack Compose (Material 3, Canvas, `HorizontalPager`) |
| **Backend & APIs** | No custom backend server; optional Firebase Authentication & Cloud Firestore; Android platform `Vibrator`/`VibratorManager` and `ConnectivityManager` APIs |
| **Database** | Jetpack DataStore Preferences (`androidx.datastore:datastore-preferences`) with `org.json` locally (source of truth); optional Cloud Firestore (`users/{uid}/...`) in the cloud |
| **Authentication** | Guest mode by default (no account required); optional Firebase Authentication (email/password + password reset) |
| **Device Capabilities & APIs Used** | `VibratorManager.defaultVibrator` (API 31+), `Context.VIBRATOR_SERVICE` (API 26–30), `Vibrator.hasVibrator()`, `Vibrator.hasAmplitudeControl()`, `VibrationEffect.createWaveform(timings, amplitudes, -1)`, `VibrationEffect.createWaveform(timings, -1)`, `Vibrator.cancel()`, `SystemClock.elapsedRealtime()`, `ConnectivityManager` (`NetworkCapabilities.NET_CAPABILITY_INTERNET`), `android.permission.VIBRATE` |
| **Architecture** | MVVM (`HapticLangViewModel` + `StateFlow`) with manual `AppContainer` DI, pure-Kotlin `domain` layer, and offline-first `data` layer |
| **Deployment & Build** | Gradle Kotlin DSL (`9.5.3` AGP, version catalog `gradle/libs.versions.toml`), 88 JVM unit tests (`./gradlew test`), debug/release builds (`./gradlew assembleDebug`), APK distribution via GitHub Releases |

---

## Tech Stack

| Layer | Library / Tool | Version / Reference (`gradle/libs.versions.toml` & `app/build.gradle.kts`) |
|---|---|---|
| **Language** | Kotlin | `2.2.10` (`kotlin-compose` plugin) |
| **Build System** | Android Gradle Plugin + Gradle Kotlin DSL | AGP `9.5.3`, Google Services plugin `4.6.0` (applied conditionally if `app/google-services.json` exists) |
| **UI Toolkit** | Jetpack Compose BOM, Material 3, UI, UI Graphics, UI Tooling Preview, Activity Compose | `androidx.compose:compose-bom:2026.02.01`, `androidx.activity:activity-compose:1.8.0` |
| **Core & Lifecycle** | AndroidX Core KTX, Lifecycle Runtime KTX | `androidx.core:core-ktx:1.10.1`, `androidx.lifecycle:lifecycle-runtime-ktx:2.6.1` |
| **Local Persistence** | Jetpack DataStore Preferences + `org.json` | `androidx.datastore:datastore-preferences:1.3.0` |
| **Optional Cloud** | Firebase BOM (Auth, Firestore with persistent local cache), Kotlinx Coroutines Play Services | `com.google.firebase:firebase-bom:34.9.0`, `org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.11.0` |
| **Unit Testing** | JUnit 4 (JVM) | `junit:junit:4.13.2` |
| **Android Test Deps** | AndroidX JUnit, Espresso Core, Compose UI Test JUnit4 | `androidx.test.ext:junit:1.1.5`, `androidx.test.espresso:espresso-core:3.5.1` |

---

## Screenshots

<!-- Add device screenshots under docs/screenshots/ and embed them here once captured. -->

Screenshot capture checklist (not yet added to the repository):
- [ ] Welcome screen (Sign in / Create account / Continue as guest)
- [ ] Composer screen with `PatternVisualizer` active and 2-byte payload chip
- [ ] Train screen showing one of the 4 swipeable field tabs
- [ ] Quiz screen (active trial and setup screen)
- [ ] Weak spots card (`WeakSpotsCard` in Quiz Setup)
- [ ] Results screen (hero card, field bar chart, 2×2 gauges, confusion heat map, info dialog)
- [ ] Settings & Calibration screen (capability tier, calibration slider, profile, adaptation history, account card)

---

## Testing

The pure-Kotlin domain, data-merge, ownership, welcome-gate, and results-insight logic is verified by **88 JVM unit tests across 24 test suites** (`./gradlew test`, all passing with 0 failures and 0 skipped):

| Suite | Tests | Scope |
|---|---|---|
| `ConformanceTest` | 2 | All 72 messages round-trip `decode(render(m, ctx), ctx) == m` across environments, speeds (`0.8`/`1.0`/`1.2`), tiers, and adaptive offsets |
| `CodecTest` | 4 | 2-byte `HapticCodec` round-trip for all 72 messages, bit-layout check (`0x10 0x2A`), and error rejection for bad versions/domains/lengths |
| `BudgetTest` | 3 | Spec reference durations (`1,320 ms`, `2,830 ms`, `3,530 ms`) and timing budgets across `QUIET`, `WALKING`, and `POCKET` |
| `GapRulesTest` | 1 | `FIELD_GAP >= 2.5 × DIR_GAP`, `>= 3.5 × TICK_GAP`, `<= 600 ms`, and `REPEAT_GAP >= max(1000, 3 × FIELD_GAP)` |
| `DistinguishabilityTest` | 1 | Pairwise structural distinctness across all 2,556 pairs of the 72 messages |
| `JitterTest` | 1 | +/- 15% random timing/gap jitter robustness across all 72 messages in 3 contexts (1,080 trials) |
| `PatternValidityTest` | 1 | Leading `0 ms` off period, equal array lengths, positive durations, valid amplitudes, segment sum equality, tier/force-full amplitudes, `REPEAT_GAP` unrolling |
| `PhraseTest` | 6 | `PhraseCatalog` (`0..7`), pairwise distinctness, `< 3 s` in Quiet mode, pattern validity, and Domain `1` codec round-trip/rejection |
| `TrainingCatalogTest` | 2 | 4 sections and all 11 elements present with non-empty memory aids |
| `QuizEngineTest` | 5 | Balanced 5- and 10-trial generation without replacement, `PRE` feedback lock, and distinct `POST` trial sequences |
| `AdaptiveQuizEngineTest` | 6 | `WeaknessModel`-weighted `PRACTICE` sampling, top-3 weak element coverage, and `< 5` trials fallback |
| `WeaknessModelTest` | 5 | Exponential trial decay, Laplace smoothing, top weak spots, confusion pair tracking, and empty/unanswered handling |
| `ScoringTest` | 4 | Per-field and full-message accuracy, chance floors, chance-corrected scores, and confusion matrices |
| `ResultsAnalyzerTest` | 2 | `PRACTICE` filtering, participant/device filters, confused-pair formatting, and target/delta helpers |
| `ResultsRoundAssignmentTest` | 6 | Strict `roundType` grouping, first-`PRE`/latest-`POST` selection, extra-round ignoring, and paired summaries |
| `ChartInsightsTest` | 6 | Plain-language insight sentences for every Results card across empty, single, and paired datasets |
| `PersonalisationEngineTest` | 6 | `< 70%` slowdown/gap/tick rules, `< 60%` repeat activation, `>= 90%` speedup/repeat-off rules, and bounds |
| `ProfileValidatorTest` | 4 | Parameter clamping, environment parsing, calibration context, and effective amplitude calculation |
| `AccountOwnershipTest` | 11 | Single-owner migration, transition decisions (sync, adopt/discard, wipe), upload guard, and unsynced sign-out check |
| `CloudSyncMergeTest` | 5 | Deterministic legacy record ID migration, duplicate-free quiz merge, and last-write-wins calibration/profile merges |
| `AuthErrorMapperTest` | 1 | Plain-language mapping for Firebase Auth error codes and network errors |
| `WelcomeGateTest` | 4 | First-launch Welcome screen visibility rules across loading, signed-in, and seen states |
| `WelcomePostSignOutTest` | 1 | `WelcomeGate` behaviour after sign-out resets `hasSeenWelcome` |
| `ExampleUnitTest` | 1 | Default JVM sanity test |

Run the unit tests and build the debug APK from the repository root:

```bash
./gradlew test
./gradlew assembleDebug
```

---

## Pilot Study

### Protocol

- **Participants:** 4 anonymous participants (`P1`, `P2`, `P3`, `P4`) on a single physical Android phone (`40` counted trials total: `4 × 5` `PRE` trials and `4 × 5` `POST` trials).
- **Round selection:** `1` extra round was automatically excluded by the Results screen so that only each participant's first `PRE` and first `POST` round are counted.
- **Rounds:**
  1. One `PRE-training` round (**5 trials**, feedback locked **off**).
  2. Guided training in the `Train` tab (plus an optional `PRACTICE` round).
  3. One `POST-training` round (**5 trials**, distinct trial sequence; some post-training rounds in this pilot showed trial-by-trial feedback).
- **Context recorded:** Phone holding (`Hand`, `Pocket`, `Table`), `Case` (`On`/`Off`), `Environment`, `CapabilityTier`, `deviceModel`, and `profileVersion`.

### Results (Pilot — Indicative Only)

> Small single-phone pilot study (`n = 4`, `40` counted trials); indicative only and not statistically conclusive. Per the Results screen footer, `1` extra round was automatically excluded so only each participant's first `PRE` and first `POST` round are counted, and some post-training rounds showed trial-by-trial feedback.

#### Overall Full-Message Recognition (Strict First `PRE` vs. First `POST`, `n = 20` Trials per Phase)

| Metric | Chance Floor | Before Training (`PRE`) | After Training (`POST`) | Change |
|---|---|---|---|---|
| Full message (all 4 fields) | `1.4%` (`1/72`) | `0%` (`0/20`) | `40%` (`8/20`) | `+40` percentage points |

#### Accuracy by Field (Strict First `PRE` vs. First `POST`, `n = 20` Trials per Phase)

| Field | Chance Floor | `PRE` (`Accuracy by field` chart) | `POST` (`Accuracy by field` chart) | Per-Field Summary Card (`POST`) |
|---|---|---|---|---|
| Urgency | `33.3%` | `—` *(bar ~25–30%; exact tooltip not captured)* | `50%` | `60%` (`12/20`) |
| Direction | `25.0%` | `—` *(bar ~20–25%; exact tooltip not captured)* | `85%` | `85%` (`17/20`) |
| Distance | `33.3%` | `—` *(bar ~30%; exact tooltip not captured)* | `80%` | `80%` (`16/20`) |
| Confirm | `50.0%` | `55%` | `90%` (`+35` pts) | `90%` (`18/20`) |

*Note: Only `Confirm` (`55%`) had its exact `PRE` tooltip captured from the `Accuracy by field` chart; `Urgency` (~25–30%), `Direction` (~20–25%), and `Distance` (~30%) `PRE` values are visual readings from the chart bars.*

#### Per-Participant Full-Message Accuracy (`5 PRE + 5 POST` Trials Each)

| Participant | `PRE` | `POST` | Change |
|---|---|---|---|
| `P1` | `0%` | `40%` | `+40` pts |
| `P2` | `0%` | `0%` | `+0` pts |
| `P3` | `0%` | `60%` | `+60` pts |
| `P4` | `20%` | `60%` | `+40` pts |

#### Most Confused Pairs Observed

- `No → Yes` (`Confirm`, `9` times)
- `Low → Med` (`Urgency`, `6` times)
- `Near → Mid` (`Distance`, `6` times)
- `Med → High` (`Urgency`, `5` times)
- `High → Med` (`Urgency`, `5` times)

Tested device: Single physical Android device (on-off vibration mode, `CapabilityTier.ON_OFF`; exact device model and Android version not logged in the Results export).

---

## Getting Started

### Requirements
- Android Studio (recent stable release supporting AGP `9.5.3` and JDK 11+)
- A **physical Android phone** running Android 8.0 (API 26) or higher (Android emulators do not vibrate)

### Build and Run Locally
1. Clone the repository:
   ```bash
   git clone https://github.com/Anjalijais7/hapticLang.git
   ```
2. Open the project in Android Studio and let Gradle sync.
3. Connect a physical phone with USB debugging enabled and click **Run** (or run `./gradlew assembleDebug` and install the APK).
4. Run unit tests anytime with `./gradlew test`.

### Install from GitHub Releases
Download and sideload the latest APK from the repository's [GitHub Releases](https://github.com/Anjalijais7/hapticLang/releases/latest) page.

### Optional Firebase Setup (`app/google-services.json`)
- Cloud sign-in and Firestore sync require `app/google-services.json` (with Email/Password Authentication and Cloud Firestore enabled, secured by [`firestore.rules`](firestore.rules)).
- `google-services.json` contains Firebase project and client identifiers—not private server secrets. User data is protected server-side by Firestore Security Rules (`request.auth.uid == userId`).
- If `app/google-services.json` is absent, [`app/build.gradle.kts`](app/build.gradle.kts) automatically skips applying the `google-services` plugin, and the app builds and runs with every feature available in offline guest mode.

> **Troubleshooting vibration:** If you feel nothing on a physical device, check the phone's system vibration intensity slider, Battery Saver mode, Do Not Disturb, and any OEM touch-feedback setting.

---

## Privacy and Security

- **Offline guest mode by default:** Every feature (Composer, Phrase Board, Train, Quiz, Adaptive Practice, Results, Personalisation) works locally in Jetpack DataStore with zero account or network calls.
- **Minimal cloud data when signed in:** Only the account email, quiz records, shared device calibration (`amplitudeScale`), and per-participant adaptive profiles are stored under `users/{uid}/...`.
- **Anonymous study labels:** Participant labels (`P1..Pn`) are anonymous study tags rather than real names.
- **Owner-only Firestore rules:** [`firestore.rules`](firestore.rules) enforces `request.auth != null && request.auth.uid == userId` on all reads, writes, and deletes, validates field types and numeric bounds, and denies all other paths.
- **Per-account data isolation:** `AccountOwnership` tags local user data with `dataOwnerUid`, prevents mixing data across accounts, blocks mismatched uploads, wipes local user data on account switch or sign-out, and lets signed-in users delete their cloud space without erasing local data.

---

## Honest Limitations

- **Test phone hardware:** The primary test phone does not report vibration amplitude control (`CapabilityTier.ON_OFF`), so the app runs in on/off mode (`amplitude = 255`); by design, message meaning never depends on vibration strength.
- **No frequency control:** `VibrationEffect.createWaveform` exposes timing and amplitude only, not motor frequency.
- **Small pilot:** Any pilot data collected on one device is small-scale and indicative only, not statistically conclusive.
- **Not validated with assistive-technology users:** Visually impaired, Deafblind, and caretaker/companion scenarios are motivating applications only and have not been validated with those user groups.
- **Video demo visibility:** Vibrations cannot be felt over video, which is why the synchronised `PatternVisualizer` exists alongside physical testing.
- **No background delivery:** Playback runs while the app is in the foreground and cancels automatically on pause, stop, or tab exit (`MainActivity` lifecycle observer and `DisposableEffect`).

---

## Future Work

- **Two-way caretaker messaging** with explicit device pairing and user consent
- **Typed text to haptics** conversion mapped onto HapticLang domains
- **Threshold-based calibration test** (staircase/just-noticeable-difference test instead of a single slider)
- **Android Intent API** so external navigation and notification apps can send 2-byte `HapticCodec` payloads
- **Accelerometer-based Walking mode** auto-suggestion without requiring microphone permissions
- **Firebase App Check** to attest genuine app traffic before Firestore writes

---

## Project Structure

```text
hapticLang/
├── firestore.rules                               # Owner-only Firestore Security Rules and schema validators
├── docs/                                         # PRD, Haptic Spec, Architecture, Task Plan, and logo asset
└── app/src/
    ├── main/
    │   ├── AndroidManifest.xml                   # VIBRATE permission and portrait MainActivity
    │   ├── keepRules/rules.keep                  # R8 keep rules placeholder
    │   └── java/com/anjali/hapticlang/
    │       ├── MainActivity.kt                   # Edge-to-edge Compose shell, Welcome gate, 5-tab navigation
    │       ├── di/                               # Manual AppContainer dependency wiring
    │       ├── platform/                         # DeviceCapabilities tier detection and HapticPlayer wrapper
    │       ├── domain/
    │       │   ├── model/                        # HapticMessage, HapticPattern, Segment, RenderContext, UserProfile
    │       │   ├── codec/                        # 2-byte HapticCodec (Domain 0 navigation, Domain 1 phrases)
    │       │   ├── encode/                       # HapticTimings constants, HapticEncoder, and HapticDecoder
    │       │   ├── phrase/                       # PhraseCatalog (8 phrases) and PhraseEncoder
    │       │   ├── train/                        # TrainingCatalog (11 elements across 4 sections)
    │       │   ├── quiz/                         # QuizEngine, QuizModels, Scoring, ResultsAnalyzer, WeaknessModel
    │       │   └── profile/                      # PersonalisationEngine and ProfileValidator
    │       ├── data/
    │       │   ├── *.kt                          # ProfileStore, QuizStore (DataStore + JSON), WelcomeGate
    │       │   └── cloud/                        # AccountOwnership, AuthRepository, AuthErrorMapper, CloudSyncEngine, CloudSyncRepository, FirebaseBridge
    │       └── ui/
    │           ├── *.kt                          # HapticLangViewModel and PlaybackController
    │           ├── components/                   # Reusable cards/chips, AccountAuthForm, PatternVisualizer
    │           ├── results/                      # ChartInsights plain-language explanations for Results cards
    │           ├── screens/                      # Welcome, Composer (+ Phrases), Train, Quiz, Results, Settings
    │           └── theme/                        # Dark + lime Material 3 theme, colors, and typography
    └── test/java/com/anjali/hapticlang/          # 24 JVM unit test suites (88 tests)
```

---

## Documentation and Author

- **Documentation:** [Product Requirements (`PRD.md`)](docs/PRD.md) | [Haptic Language Spec (`HAPTIC_SPEC.md`)](docs/HAPTIC_SPEC.md) | [Architecture (`ARCHITECTURE.md`)](docs/ARCHITECTURE.md) | [Task Plan (`TASKS.md`)](docs/TASKS.md)
- **Author:** Anjali Jaiswal, KIET Deemed to be University
- **Acknowledgements:** Built as an Android App Development track submission (`SNH-AD-02`) using Android Jetpack Compose, Jetpack DataStore, and optional Firebase services.
