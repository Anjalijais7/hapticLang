<p align="center">
  <img src="docs/assets/logo.png" width="120" alt="HapticLang logo" />
</p>

# HapticLang: A Universal Haptic Communication Layer

> SNH-AD-02 submission. A machine-readable tactile language for Android that turns structured information into adaptive vibration patterns.

## The Problem
Phones communicate mostly through text, visuals and sound. Touch is reduced to one generic buzz, so users must look at the screen to know what an alert means.

## The Solution
HapticLang encodes **urgency, direction, distance and confirmation** into one short vibration sequence: **11 encoded elements that combine into 72 distinct messages**. It is *one invariant code with locally calibrated rendering*: the meaning never changes, while strength, spacing and repetition adapt to the phone, the user and the environment. Messages travel as a versioned **2-byte wire format**, so other apps can use the same layer.

HapticLang is **offline-first**: Jetpack DataStore on the device is the source of truth, and **guest mode is the default** with every feature working without an account. Optional email/password accounts use Firebase Authentication and sync quiz records, device calibration, and participant profiles to Cloud Firestore under `users/{uid}/...`, where Firestore security rules limit each user to their own data.

## Features
- **Composer tab**: Interactive message builder (`Urgency`, `Direction`, `Distance`, `Confirm`), environment presets (`QUIET`, `WALKING`, `POCKET`), live 2-byte wire payload (`0x.. 0x..`), capability tier badge, and synchronized `PatternVisualizer`
- **Train tab**: Four swipeable tabs (`Urgency`, `Direction`, `Distance`, `Confirm`) covering all 11 elements from `TrainingCatalog` with memory aids and highlighted pattern previews
- **Quiz tab**: Configurable 5- or 10-trial rounds across `PRE-training` (feedback locked off), `PRACTICE`, and `POST-training`, with phone-held and case context tags, up to 2 replays per trial, and post-round summary
- **Results tab**: Participant and device-model filters, overall recognition hero + trend sparkline, PRE vs POST per-field chart with 80% target and chance levels, 2×2 per-field gauges, per-participant PRE/POST trend, confusion heat maps, ranked confused pairs, and data clearing (`PRACTICE` rounds excluded)
- **Settings & calibration**: Optional Account card (guest mode by default; email/password sign-in, sign-up, password reset, manual/auto sync status, sign out, and delete cloud data), first-launch amplitude calibration slider + test/save, `Force full-strength mode` toggle, per-participant profile switching/reset, and last-10 adaptation history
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
- **Local Persistence (Source of Truth)**: Jetpack DataStore Preferences (`androidx.datastore:datastore-preferences`) storing settings and per-participant profiles as preferences/JSON and quiz records as JSON (`org.json`) — there is no Room database
- **Optional Cloud Account & Sync**: Firebase Authentication (email/password) and Cloud Firestore with persistent offline cache (`firebase-bom`, `firebase-auth`, `firebase-firestore`, `kotlinx-coroutines-play-services`) scoped by `firestore.rules` to `users/{uid}/...`
- **Testing**: JUnit 4 (plus AndroidX Test / Espresso / Compose UI Test dependencies in `app/build.gradle.kts`)

## Architecture and data flow
Pure-Kotlin domain layer (model, codec, encoder, decoder, quiz, personalisation) with Jetpack Compose UI on top, Jetpack DataStore as the local source of truth, a thin Android platform layer for vibration, and an optional cloud sync branch. Details in [ARCHITECTURE.md](docs/ARCHITECTURE.md).

- **Playback**: `UI → ViewModel → domain (codec, encoder) → HapticPlayer → Vibrator`
- **Quiz & personalisation**: `quiz results → Scoring → DataStore → PersonalisationEngine`
- **Optional cloud sync (when signed in)**: `DataStore ↔ CloudSyncRepository ↔ Firebase Auth/Firestore`

## Privacy
- Guest mode is the default and stores all data locally on the phone with no account or network calls.
- If you create an account, only your email address, quiz results, device calibration, and participant profile settings are stored in your private Firestore space (`users/{uid}/...`). Participant labels (such as `P1`) are anonymous study labels, not real names.
- Signing out or deleting cloud data keeps your local DataStore records and settings intact on the device.

## How to build
**Requirements:** Android Studio and a physical Android phone (emulators do not vibrate).

1. Clone the repo: `git clone <repo-url>`
2. **Optional cloud features:** Place your Firebase `google-services.json` in `app/google-services.json` (and enable Email/Password sign-in and Cloud Firestore in the Firebase console, using `firestore.rules`). Without `app/google-services.json`, the `google-services` Gradle plugin is skipped automatically and the app still builds and runs in guest mode.
3. Open the project in Android Studio, let Gradle sync, connect a physical phone with USB debugging enabled, and press **Run**.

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
