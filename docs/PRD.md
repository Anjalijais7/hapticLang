# HapticLang: Product Requirements (SNH-AD-02)

## 1. Problem Statement
Phones talk to us through text, visuals and sound. Touch is barely used, and when it is, it is one generic buzz that carries no meaning. A user cannot tell a navigation alert from a message, or an urgent alert from a routine one, without looking. That fails when eyes are busy (walking, cycling), in noisy places, and for people with low vision.

## 2. Proposed Solution
**HapticLang** is a small, machine-readable "tactile language" for Android. Structured information is converted into a short vibration sequence that carries four things at once: **direction** (left, right, straight, turn around), **urgency** (low, medium, high), **distance** (far, mid, near) and **confirmation** (action required or not).

It is *one invariant code, locally calibrated rendering*: the meaning of a message never changes, but how it is rendered adapts to:
- the **phone's vibration hardware** (capability tiers and amplitude calibration),
- the **user's learning profile** (timing, spacing and repetition adapt to the elements they get wrong),
- the **environment** (Quiet, Walking, Pocket modes change strength, spacing and repetition).

Messages travel as a compact **2-byte wire format**, so any app could send them. A built-in **training mode and quiz** teaches the language and measures how accurately people decode it.

The language has **11 encoded elements that combine into 72 distinct navigation messages** (4 directions x 3 urgencies x 3 distances x 2 confirmation states), plus **8 fixed communicative phrases** on a second codec domain (`Yes`, `No`, `Thank you`, `Slow down`, `Need water`, `Come here`, `Stop`, `I need help`).

## 3. Target Users
- Pedestrians and cyclists who need navigation cues without looking at the screen
- Users in noisy environments where audio alerts fail
- Visually impaired and Deafblind / assistive-technology users (motivating use cases only; not yet validated with those users)

## 4. Scope

### Implemented features (covers every item the problem statement lists)
| # | Feature | Problem statement item |
|---|---|---|
| M1 | Composer: pick urgency, direction, distance, confirm (plus Phrase Board); play and see it | Semantic-to-haptic conversion |
| M2 | The 11-element, 72-message language (`HAPTIC_SPEC.md`) + 8 fixed phrases (domain 1) | Multiple haptic patterns |
| M3 | Capability tiers (no vibrator / on-off / amplitude control) plus onboarding amplitude calibration | Device capability adaptation, intensity |
| M4 | Environment modes: Quiet, Walking, Pocket (manual toggle) | Environmental conditions, repetition |
| M5 | Training: 4 swipeable field tabs covering all 11 elements with visual plus vibration | Learning support |
| M6 | Quiz with `PRE-training`, `PRACTICE` (optional adaptive weak-spot targeting), and `POST-training` rounds (Section 6) | Haptic feedback decoding, recognition accuracy |
| M7 | Per-participant profile (`speedScale`, `fieldGapOffset`, `tickDuration`, `repeatMessage`) plus spaced-repetition `WeaknessModel` | User personalisation |
| M8 | Results screen: per-field accuracy, full-message accuracy, chance floors, confusion heat maps, ranked confused pairs, info panels, before/after pairing | Measurable recognition accuracy |
| M9 | On-screen visualiser driven by the same timeline as the vibration | Demo clarity |
| M10 | `HapticCodec`: 2-byte versioned wire format (domain 0 navigation, domain 1 phrases) | "Machine-readable" |
| M11 | Programmatic decoder plus 24 JVM unit test suites (88 tests) covering conformance, distinguishability, jitter, codec, quiz, results, personalisation, and account isolation | Decoding, encoding quality |
| M12 | Offline-first guest mode (DataStore) with optional Firebase Auth (email/password), Cloud Firestore sync, Welcome gate, and per-account data isolation | Optional cloud persistence |

### Stretch / Future work
- S1: Tier 3 rendering with `PRIMITIVE_TICK` (texture)
- S2: Android Intent API so other apps can send a HapticLang payload
- S3: Accelerometer auto-suggestion of Walking mode
- S4: Two-way caretaker messaging with pairing and consent, and typed text to haptics
- S5: Threshold-based calibration test and Firebase App Check

### Out of scope
- Custom backend server, iOS app
- Microphone-based noise detection (permission and privacy trade-off)
- Direct frequency control (not exposed by `VibrationEffect.createWaveform`; see `HAPTIC_SPEC.md` Section 9.3)
- Background delivery
- Publishing on Google Play (no fee needed for this hackathon)

## 5. Success Metrics
All accuracy numbers come from a **pilot study** (at least 5 users, one phone, labelled as a pilot, not a statistical claim).

| Metric | Target | Chance floor |
|---|---|---|
| Direction accuracy after training | at least 80% | 25% |
| Urgency accuracy after training | at least 80% | 33% |
| Distance accuracy after training | at least 80% | 33% |
| Confirm accuracy after training | at least 80% | 50% |
| Full-message accuracy | reported (stretch: at least 50%) | 1.4% |
| Improvement | post-training higher than pre-training | |
| Chance-corrected score per field | reported as (accuracy - chance) / (1 - chance) | |
| Message playback time | at most 3.6 s in Quiet mode and 4.0 s per play in any mode (default profile, speedScale 1.0; see HAPTIC_SPEC.md Section 8) | |

Note: 80% full-message accuracy would need about 95% accuracy on each of the four fields, which is why the headline target is per-field.

## 6. Quiz Protocol
- Configurable **5 or 10 trials** per round (default 5), drawn without replacement.
- Three round types:
  - **PRE-training:** feedback is locked off; balanced random selection.
  - **PRACTICE:** feedback toggleable; optional "Focus on my weak spots" adaptive selection using `WeaknessModel` once at least 5 answered trials exist for the participant.
  - **POST-training:** feedback toggleable (kept off in the pilot protocol); balanced random selection with a distinct sequence from the participant's prior PRE rounds.
- Up to 2 replays per trial before submitting (plus post-submit review replay when feedback is on).
- Every record stores context tags: `environment`, `holding` (`Hand`, `Pocket`, or `Table`), `caseState` (`On` or `Off`), `deviceModel`, `tier`, `forceFullStrength`, `profileVersion`, and `selectionMode`.
- Results analysis (`ResultsAnalyzer`) excludes `PRACTICE` rounds and compares each participant's first `PRE` round against their latest `POST` round across paired participants.
- Fallback comparison on one phone: a "Force full-strength mode" toggle simulates a phone without amplitude control (`amplitude = 255`).

## 7. Constraints and Assumptions
- Solo project; **SNH-AD-02 submission**.
- Native Android: **Kotlin, Jetpack Compose, MVVM**, minimum Android 8.0 (API 26), compile/target SDK 37.
- Offline-first local DataStore; guest mode works fully without an account, with optional Firebase Auth + Cloud Firestore sync.
- One physical phone for testing (emulators do not vibrate).
- Judges cannot feel vibrations in a video, so the demo uses the visualiser and an audible buzz on a hard surface.

## 8. Submission Mapping
| Submission field | Source |
|---|---|
| Problem Statement | Section 1 |
| Proposed Solution | Section 2 |
| Technologies Used | ARCHITECTURE.md, Section 1 |
| PPT or PDF (Drive link) | Slides from Sections 1, 2, 5 plus screenshots; share as "Anyone with the link: Viewer" |
| GitHub link | Repository with README.md and /docs |
| Demo video (max 5 min) | Checklist in TASKS.md, Phase 7 |
