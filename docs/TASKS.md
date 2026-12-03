# HapticLang Task Plan (solo, Dec 2 to Dec 6, 2026)

**Submission deadline:** Dec 6, 2026 (confirm the exact time on the portal)
**Feature-complete:** Dec 4 night | **User testing and APK:** Dec 5 | **Docs, slides, video, submit:** Dec 6 morning (don't wait for the last hour)

Estimates assume you are new to Compose; roughly 25 hours total.

## Day 1, Dec 2: Project setup + pure-Kotlin core (about 6 h)
- [ ] Create the Android Studio project (Kotlin, Compose, min SDK 26); push to GitHub; add `/docs`
- [ ] Models: enums, `HapticMessage`, `HapticPattern`, `RenderContext`, `UserProfile`
- [ ] `HapticCodec` (2-byte format)
- [ ] `HapticEncoder.render` following HAPTIC_SPEC v0.2 (urgency, direction, distance, confirm)
- [ ] `HapticDecoder` (takes the same context)
- [ ] Unit tests: conformance, codec, timing budget, gap ratios, pattern validity
- [ ] `HapticPlayer` (VibratorManager on API 31+, cancel on stop) and a test screen with one button per direction
- [ ] **Checkpoint:** you can feel Left, Right, Straight and Turn around on your phone

## Day 2, Dec 3: Adaptation + composer + visualiser (about 6 h)
- [ ] `DeviceCapabilities` (tiers 0 to 2)
- [ ] Onboarding calibration screen (`amplitudeScale`)
- [ ] Environment toggle: Quiet, Walking, Pocket
- [ ] Composer screen (four selectors, shows the 2-byte payload, Play)
- [ ] `PlaybackController` and `PatternVisualizer`, driven by one clock
- [ ] Unit tests: distinguishability matrix and jitter robustness
- [ ] **Checkpoint:** a full demo of encode, play, visualise, adapt already works

## Day 3, Dec 4: Learning loop (about 7 h)
- [ ] Training screen (including the "closer = more taps" rule)
- [ ] `QuizEngine`: 10 randomised trials without replacement, pre and post rounds
- [ ] Room: `QuizRecord` with context tags (if short on time, store JSON in DataStore)
- [ ] Results screen: per-field accuracy, chance floors, chance-corrected score, confusion matrix, before/after
- [ ] `PersonalisationEngine` and DataStore profile; show profile changes on screen
- [ ] "Force full-strength mode" toggle for the fallback comparison
- [ ] **Feature complete tonight. Commit and tag it.**

## Day 4, Dec 5: Testing and polish (about 4 h)
- [ ] Pilot test with at least 5 people (pre and post training); record phone model, hand or pocket, case
- [ ] Tune timings from what they confuse (HAPTIC_SPEC Section 12), then re-run the unit tests
- [ ] Error states: no vibrator, vibration disabled in system settings, battery saver
- [ ] Build the APK and attach it to a GitHub Release
- [ ] Take screenshots; fill the README results table with real numbers

## Day 5, Dec 6: Submission package (about 3 h)
- [ ] README finished (author, repo link, screenshots, results)
- [ ] Slides (PPT or PDF) on Drive, "Anyone with the link: Viewer"; open the link in a private window to check
- [ ] Demo video, under 5:00 (checklist below), link opens without login
- [ ] Fill and submit the form; screenshot the confirmation

### Demo video checklist
- [ ] Screen recording with the visualiser
- [ ] Second camera or phone on a hard table so the buzz is audible; a shot of a hand holding the phone
- [ ] Composer: one message shown as 2-byte payload, pattern and vibration
- [ ] Environment toggle (Quiet vs Walking) and capability handling
- [ ] Quiz with a real accuracy number, per-field with chance floors
- [ ] Personalisation visibly changing after mistakes
- [ ] Ends with results and the tech stack

## Stretch (only after Day 3 is done)
S1 primitives rendering, S2 Intent API, S3 accelerometer auto-suggest, S4 navigation demo, S5 CSV export, S6 GitHub Actions CI.

## Cut order if time runs out
1. All stretch items 2. Room (use DataStore JSON) 3. Confusion matrix polish.
**Never cut:** codec, encoder, player, capability tiers, environment modes, calibration, quiz, results, visualiser, personalisation, unit tests.

## Daily rule
Commit at the end of every work session. A working app on GitHub beats a perfect app on your laptop.
