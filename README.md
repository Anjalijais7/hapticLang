# HapticLang: A Universal Haptic Communication Layer

> SNH-AD-02 submission. A machine-readable tactile language for Android that turns structured information into adaptive vibration patterns.

## The Problem
Phones communicate mostly through text, visuals and sound. Touch is reduced to one generic buzz, so users must look at the screen to know what an alert means.

## The Solution
HapticLang encodes **urgency, direction, distance and confirmation** into one short vibration sequence: **11 encoded elements that combine into 72 distinct messages**. It is *one invariant code with locally calibrated rendering*: the meaning never changes, while strength, spacing and repetition adapt to the phone, the user and the environment. Messages travel as a versioned **2-byte wire format**, so other apps can use the same layer.

HapticLang is **fully offline**: there is no backend, no network access (`VIBRATE` is the only permission), and no authentication. Participants are stored only as anonymous labels (for example `P1`).

## Features
- **Composer tab**: Interactive message builder (`Urgency`, `Direction`, `Distance`, `Confirm`), environment presets (`QUIET`, `WALKING`, `POCKET`), live 2-byte wire payload (`0x.. 0x..`), capability tier badge, and synchronized `PatternVisualizer`
- **Train tab**: Four swipeable tabs (`Urgency`, `Direction`, `Distance`, `Confirm`) covering all 11 elements from `TrainingCatalog` with memory aids and highlighted pattern previews
- **Quiz tab**: Configurable 5- or 10-trial rounds across `PRE-training` (feedback locked off), `PRACTICE`, and `POST-training`, with phone-held and case context tags, up to 2 replays per trial, and post-round summary
- **Results tab**: Participant and device-model filters, overall recognition hero + trend sparkline, PRE vs POST per-field chart with 80% target and chance levels, 2×2 per-field gauges, per-participant PRE/POST trend, confusion heat maps, ranked confused pairs, and data clearing (`PRACTICE` rounds excluded)
- **Settings & calibration**: First-launch amplitude calibration slider + test/save, `Force full-strength mode` toggle, per-participant profile switching/reset, and last-10 adaptation history
- **Personalisation**: Pure-Kotlin `PersonalisationEngine` adapts `speedScale`, `fieldGapOffset`, `tickDuration`, and `repeatMessage` per participant from completed round scores
- **Visual-only fallback**: Devices with `CapabilityTier.NONE` show a banner and keep the visualiser active without vibrating
- **Programmatic decoder**: `HapticDecoder` with conformance, distinguishability, gap-rule, pattern-validity, budget, and jitter-robustness unit tests

## Results (pilot study)
> *Fill in after testing. This is a pilot with __ users on one phone, not a statistical claim.*

| Metric | Chance | Before training | After training |
|---|---|---|---|
| Direction | 25% | __ % | __ % |
| Urgency | 33.3% | __ % | __ % |
| Distance | 33.3% | __ % | __ % |
| Confirm | 50% | __ % | __ % |
| Full message | 1.4% | __ % | __ % |

Tested on: __ (phone model, Android version).

## Tech Stack
- **Language & Build**: Kotlin, Gradle Kotlin DSL, Android Gradle Plugin (min SDK 26, target/compile SDK 37)
- **UI**: Jetpack Compose (Compose BOM, Material 3, UI Graphics, Activity Compose) with state-driven bottom-bar tabs in `MainActivity`
- **Architecture**: MVVM with `HapticLangViewModel`, `StateFlow`, and manual `AppContainer`
- **Persistence**: Jetpack DataStore Preferences (`androidx.datastore:datastore-preferences`) storing settings and per-participant profiles as preferences/JSON and quiz records as JSON (`org.json`)
- **Testing**: JUnit 4 (plus AndroidX Test / Espresso / Compose UI Test dependencies in `app/build.gradle.kts`)
- **Offline by design**: Fully offline with no backend, no network access, and no user accounts

## Architecture and data flow
Pure-Kotlin domain layer (model, codec, encoder, decoder, quiz, personalisation) with Jetpack Compose UI on top, Jetpack DataStore for local persistence, and a thin Android platform layer for vibration. Details in [ARCHITECTURE.md](docs/ARCHITECTURE.md).

- **Playback**: `UI → ViewModel → domain (codec, encoder) → HapticPlayer → Vibrator`
- **Quiz & personalisation**: `quiz results → Scoring → DataStore → PersonalisationEngine`

## Getting Started
**Requirements:** Android Studio and a physical Android phone (emulators do not vibrate).

1. Clone the repo: `git clone <repo-url>`
2. Open it in Android Studio and let Gradle sync.
3. Enable USB debugging on your phone and connect it.
4. Press **Run**.

**Run unit tests:** `./gradlew test`

**Build debug APK:** `./gradlew assembleDebug`

> If you feel nothing, check your phone's vibration intensity, Battery Saver, any manufacturer "touch feedback" option, and Do Not Disturb. Behaviour varies by phone, so verify on yours.

## Documentation
[PRD](docs/PRD.md) | [Haptic language spec](docs/HAPTIC_SPEC.md) | [Architecture](docs/ARCHITECTURE.md) | [Task plan](docs/TASKS.md)

## Limitations
- Vibration strength and precision vary between phones; calibration reduces but does not remove this.
- Playback uses `VibrationEffect.createWaveform`, which exposes timing and amplitude only (not frequency).
- Not yet validated with visually impaired users.
- The pilot is small and on a single phone.

## Author
__ (your name), KIET Deemed to be University
