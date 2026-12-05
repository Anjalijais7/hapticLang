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

The language has **11 encoded elements that combine into 72 distinct messages** (4 directions x 3 urgencies x 3 distances x 2 confirmation states).

## 3. Target Users
- Pedestrians and cyclists who need navigation cues without looking at the screen
- Users in noisy environments where audio alerts fail
- Visually impaired users (a motivating use case, not a validated claim)

## 4. Scope

### Must-have (covers every item the problem statement lists)
| # | Feature | Problem statement item |
|---|---|---|
| M1 | Composer: pick urgency, direction, distance, confirm; play and see it | Semantic-to-haptic conversion |
| M2 | The 11-element, 72-message language (HAPTIC_SPEC.md) | Multiple haptic patterns |
| M3 | Capability tiers (no vibrator / on-off / amplitude control) plus onboarding amplitude calibration | Device capability adaptation, intensity |
| M4 | Environment modes: Quiet, Walking, Pocket (manual toggle) | Environmental conditions, repetition |
| M5 | Training: learn each element with visual plus vibration | Learning support |
| M6 | Quiz with a fixed protocol (Section 6) | Haptic feedback decoding, recognition accuracy |
| M7 | User profile that adapts timing, spacing, tick length and repetition | User personalisation |
| M8 | Results screen: per-field accuracy, full-message accuracy, chance floors, confusion matrix, before/after training | Measurable recognition accuracy |
| M9 | On-screen visualiser driven by the same timeline as the vibration | Demo clarity |
| M10 | `HapticCodec`: 2-byte versioned wire format | "Machine-readable" |
| M11 | Programmatic decoder plus conformance, distinguishability and jitter tests | Decoding, encoding quality |

### Stretch (only after all must-haves work)
- S1: Tier 3 rendering with `PRIMITIVE_TICK` (texture)
- S2: Android Intent so other apps can send a HapticLang payload
- S3: Accelerometer auto-suggestion of Walking mode
- S4: Navigation demo screen (simulated route sending live messages)
- S5: CSV export of quiz results
- S6: GitHub Actions CI (build plus unit tests)

### Out of scope
- Backend, accounts, cloud sync, iOS
- Microphone-based noise detection (permission and privacy trade-off)
- Direct frequency control (not exposed by the waveform API; see HAPTIC_SPEC.md Section 9.3)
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
- 10 randomised trials per round, drawn without replacement from a balanced set.
- One **pre-training** round (before any training) and one **post-training** round.
- Every record stores context tags: environment mode, hand or pocket, case on or off, and phone model.
- Fallback comparison on one phone: a "Force full-strength mode" toggle simulates a phone without amplitude control.

## 7. Constraints and Assumptions
- Solo project; **submission deadline Dec 6, 2026**.
- Native Android: **Kotlin, Jetpack Compose, MVVM**, minimum Android 8.0 (API 26).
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
