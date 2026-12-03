# HapticLang: A Universal Haptic Communication Layer

> SNH-AD-02 submission. A machine-readable tactile language for Android that turns structured information into adaptive vibration patterns.

## The Problem
Phones communicate mostly through text, visuals and sound. Touch is reduced to one generic buzz, so users must look at the screen to know what an alert means.

## The Solution
HapticLang encodes **urgency, direction, distance and confirmation** into one short vibration sequence: **11 encoded elements that combine into 72 distinct messages**. It is *one invariant code with locally calibrated rendering*: the meaning never changes, while strength, spacing and repetition adapt to the phone, the user and the environment. Messages travel as a versioned **2-byte wire format**, so other apps can use the same layer.

## Features
- Semantic-to-haptic conversion with a documented language ([HAPTIC_SPEC.md](docs/HAPTIC_SPEC.md))
- Device capability tiers and a 10-second amplitude calibration
- Environment modes: Quiet, Walking, Pocket
- Personalisation from quiz mistakes (timing, spacing, tap length, repetition)
- Training mode and quiz with measurable recognition accuracy (per-field, full-message, chance-corrected)
- On-screen visualiser driven by the same timeline as the vibration
- Programmatic decoder with conformance, distinguishability and jitter-robustness tests

## Results (pilot study)
> *Fill in after testing. This is a pilot with __ users on one phone, not a statistical claim.*

| Metric | Chance | Before training | After training |
|---|---|---|---|
| Direction | 25% | __ % | __ % |
| Urgency | 33% | __ % | __ % |
| Distance | 33% | __ % | __ % |
| Confirm | 50% | __ % | __ % |
| Full message | 1.4% | __ % | __ % |

Tested on: __ (phone model, Android version).

## Tech Stack
Kotlin, Jetpack Compose (Material 3), MVVM with ViewModel and StateFlow, Coroutines and Flow, Room, DataStore, Navigation Compose, JUnit. Android SDK min API 26.

## Architecture
Pure-Kotlin domain layer (codec, encoder, decoder, quiz, personalisation) with Compose UI on top and a thin platform layer for vibration. Details in [ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Getting Started
**Requirements:** Android Studio and a physical Android phone (emulators do not vibrate).

1. Clone the repo: `git clone <repo-url>`
2. Open it in Android Studio and let Gradle sync.
3. Enable USB debugging on your phone and connect it.
4. Press **Run**.

**Run the tests:** `./gradlew test`

**Install the APK directly:** download `hapticlang.apk` from the Releases page.

> If you feel nothing, check your phone's vibration settings, Battery Saver and any manufacturer "touch feedback" option, and Do Not Disturb. Behaviour varies by phone, so verify on yours.

## Documentation
[PRD](docs/PRD.md) | [Haptic language spec](docs/HAPTIC_SPEC.md) | [Architecture](docs/ARCHITECTURE.md) | [Task plan](docs/TASKS.md)

## Limitations
- Vibration strength and precision vary between phones; calibration reduces but does not remove this.
- The waveform API exposes timing and amplitude only, so frequency is not set directly; a primitives-based texture tier is a stretch goal.
- Not yet validated with visually impaired users.
- The pilot is small and on a single phone.

## Author
__ (your name), KIET Deemed to be University
