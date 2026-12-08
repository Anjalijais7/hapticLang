# HapticLang — Hackathon Presentation Deck (5 Slides, 16:9)

> **Deck Target:** 16:9 widescreen · Dark + Neon Lime theme (`#0A0A0A` background, `#161616` cards, `#CBF43A` accent)
> **Project:** HapticLang: A Universal Haptic Communication Layer (`SNH-AD-02`, App Development Track)
> **Author:** Anjali Jaiswal · **Repo:** `github.com/Anjalijais7/hapticLang` · **Latest Release Tag:** `v1.4`

---

## SLIDE 01 — Basic Information

### SLIDE TITLE
HapticLang: A Universal Haptic Communication Layer

### ON-SLIDE CONTENT
- **Participant:** Anjali Jaiswal
- **Track:** App Development
- **Project ID:** `SNH-AD-02`
- **Project Title:** HapticLang: A Universal Haptic Communication Layer
- **Latest Release:** `v1.4`
- **Repository:** `github.com/Anjalijais7/hapticLang`

### SUGGESTED VISUAL
- Full-bleed dark `#0A0A0A` slide with subtle `#161616` card frame in the center.
- Display the project logo (`docs/assets/logo.png`) prominently at top-center or left-center.
- Place a high-contrast neon lime (`#CBF43A`) badge for `SNH-AD-02 · App Development` and a smaller dark pill (`#262626`) for `Release v1.4`.
- Include a clickable repo URL (`https://github.com/Anjalijais7/hapticLang`) and optional QR code at bottom-right.

### SPEAKER NOTES (~35 seconds)
> Hi everyone, I’m Anjali Jaiswal, presenting **HapticLang: A Universal Haptic Communication Layer**, Project ID **SNH-AD-02** under the **App Development** track. HapticLang is an offline-first Android app—currently at release **v1.4** on GitHub—that turns phone vibrations from a single generic buzz into a structured, machine-readable tactile language. Over the next four slides, I’ll show the problem we’re solving, how our 2-byte codec and adaptive Android engine work, the offline-first architecture, and a live walkthrough of the app.

---

## SLIDE 02 — Problem and Context

### SLIDE TITLE
Beyond the Generic Buzz: Eyes-Free Tactile Alerts

### ON-SLIDE CONTENT
- **Mapped Challenge:** `SNH-AD-02 | HapticLang: Universal Haptic Communication Layer`
- **Problem:** Phones only buzz; users cannot tell what alerts mean without looking.
- **Primary users:** Screen-busy walkers/cyclists, noisy places, and low-vision users (motivating case).
- **Secondary users:** Companions/caretakers and assistive-app designers.
- **Scope honesty:** Low-vision and assistive uses are proposed, not yet validated.
- **Why it matters:** Delivers accessible, usable, eyes-free alerts when screens and audio fail.

### SUGGESTED VISUAL
- **Left vs. Right comparison card:**
  - **Left ("Today — Generic Buzz"):** Single jagged vibration icon + `"Bzzzt"` → `"Urgent? Turn left? Routine ping?"` (muted `#8E8E8E` card).
  - **Right ("HapticLang — Structured Meaning"):** 4 colour-coded waveform blocks (`Urgency` + `Direction` + `Distance` + `Confirm`) with lime `#CBF43A` accent and `"No screen needed"` tag.
- Small callout strip at bottom highlighting `"Proposed assistive use — not yet user-validated"`.

### SPEAKER NOTES (~35 seconds)
> Today, phones communicate through screens and sound, while touch is reduced to one generic buzz. If you are walking, cycling, in a noisy crowd, or managing low vision, you still have to pull out your phone to know if an alert is urgent or directional. HapticLang tackles challenge **SNH-AD-02** by encoding structured meaning directly into vibrations—giving primary eyes-free users, and secondary companions or assistive-app designers, clear tactile alerts. To be transparent, low-vision and assistive use cases are motivating goals and have not yet been validated with those user groups.

---

## SLIDE 03 — Solution Overview

### SLIDE TITLE
One Invariant 2-Byte Code, Locally Calibrated Rendering

### ON-SLIDE CONTENT
- **Workflow:** Input → 2-byte `HapticCodec` → Context render → Playback → Optional sync.
- **Tech stack:** Kotlin `2.2.10`, Compose BOM `2026.02.01`, DataStore `1.3.0`, Firebase BOM `34.9.0`.
- **Hardware APIs:** `VibratorManager`/`Vibrator`, `VibrationEffect.createWaveform`, `ConnectivityManager`.
- **What was built:** 6 screens, 72-message + 8-phrase codec/engine, `PatternVisualizer`, adaptive quiz, Results, Auth/sync.
- **Release tags:** `stable-v1` (MVP) → `v1.1` (theme) → `v1.2` (sync) → `v1.3` (adaptive) → `v1.4` (phrases).

### SUGGESTED VISUAL
Place the **5-stage Workflow Diagram** across the top 60% of the slide (left-to-right), with a compact tech/milestone bar underneath.

#### Precise Drawing Specification (for Figma / PowerPoint / Google Slides)
Draw 5 rounded rectangular nodes (`#161616` fill, `1px` `#3A3A3A` border, `#CBF43A` title badges) connected left-to-right by solid `#CBF43A` arrows (and one dashed arrow to Optional Cloud Sync):
1. **Box 1 — Input Encoding:** Label `"Message / Phrase Input"`; sub-pills: `Urgency (3)`, `Direction (4)`, `Distance (3)`, `Confirm (2)` = `72 msgs` + `8 Phrases`.
2. **Box 2 — 2-Byte Wire Codec:** Label `"HapticCodec (2 bytes)"`; show byte layout chip `0x10 0x2A` (`Byte 0: ver+domain`, `Byte 1: fields/phraseId`).
3. **Box 3 — Context-Aware Renderer:** Label `"HapticEncoder / PhraseEncoder"`; show 3 stacked input sub-badges feeding into it:
   - `Device Tier` (`NONE` / `ON_OFF` / `AMPLITUDE`)
   - `User Profile` (`speedScale`, `fieldGapOffset`, `tickDuration`, `repeatMessage`)
   - `Environment` (`QUIET` / `WALKING` / `POCKET`)
4. **Box 4 — Tactile Playback & Visualiser:** Label `"PlaybackController (1 clock)"`; split into two parallel outputs: `HapticPlayer → Vibrator` and `PatternVisualizer` (`SystemClock.elapsedRealtime()`).
5. **Box 5 — Optional Cloud Sync (dashed arrow from DataStore):** Label `"Optional Sync (Signed-in)"`; sub-labels: `Firebase Auth` + `Cloud Firestore (users/{uid}/...)`.

#### Mermaid Diagram Version
```mermaid
flowchart LR
    A["1. Input Encoding\n72 Navigation Msgs (4 fields)\nor 8 Quick Phrases"] --> B["2. 2-Byte Codec\nHapticCodec\nByte 0: ver + domain\nByte 1: payload"]
    B --> C["3. Context Renderer\nHapticEncoder / PhraseEncoder"]
    C1["Device Tier\nNONE / ON_OFF / AMPLITUDE"] --> C
    C2["User Profile\nspeed, gap, tick, repeat"] --> C
    C3["Environment\nQUIET / WALKING / POCKET"] --> C
    C --> D["4. Tactile Playback\nPlaybackController (1 clock)\nHapticPlayer + PatternVisualizer"]
    D -. "Local DataStore\n(optional when signed in)" .-> E["5. Optional Cloud Sync\nFirebase Auth + Firestore\nusers/{uid}/..."]
```

### SPEAKER NOTES (~35 seconds)
> HapticLang separates meaning from hardware rendering. A user selection—either one of 72 four-field navigation messages or 8 quick phrases—encodes into a versioned 2-byte `HapticCodec` payload. Our pure-Kotlin engine then renders that code using device capability tier, personal learning profile, and environment preset, driving both `HapticPlayer` and our synchronised `PatternVisualizer` from one system clock. Built in Kotlin `2.2.10` and Jetpack Compose across six screens, it evolved through five tagged milestones from `stable-v1` MVP to `v1.4` with adaptive quiz practice, Results analytics, and optional Firebase sync.

---

## SLIDE 04 — Track-Specific Guidance (App Development)

### SLIDE TITLE
Android Architecture, Dual Data Flows & Track Checklist

### ON-SLIDE CONTENT
- **Layers:** `ui` (Compose) → `domain` (pure-Kotlin codec/quiz/profile) → `data` & `platform` via `AppContainer`.
- **Flow 1 (Offline-first):** UI → `ViewModel` → `domain` → `ProfileStore` / `QuizStore` (DataStore).
- **Flow 2 (Cloud sync):** DataStore + `AccountOwnership` → `CloudSyncRepository` → Firebase Auth & Firestore.
- **Core screens:** Composer (+ Phrases), Train, Quiz (+ Weak Spots), Results, Settings (+ Calibration/Account).

| Track Checklist | HapticLang Implementation |
|---|---|
| **Platform** | Android (`minSdk 26`, `compileSdk`/`targetSdk 37`, portrait) |
| **Framework** | Kotlin `2.2.10`, Jetpack Compose BOM `2026.02.01`, Material 3 |
| **Backend & APIs** | No custom server; Firebase Auth/Firestore, `Vibrator`, `ConnectivityManager` |
| **Database** | Jetpack DataStore `1.3.0` (`org.json`); optional Cloud Firestore |
| **Authentication** | Guest mode default; optional Firebase email/password + reset |
| **Device capabilities & APIs** | `VibratorManager`/`Vibrator`, `createWaveform`, `SystemClock`, `VIBRATE` |
| **Architecture** | MVVM (`StateFlow`), manual `AppContainer`, pure-Kotlin `domain` |
| **Deployment & build** | Gradle KTS (`AGP 9.5.3`), 88 unit tests, GitHub Releases APK |

### SUGGESTED VISUAL
- **Two-column layout:**
  - **Left (45%):** Two stacked horizontal flow strips clearly separated:
    1. **Offline-First Local Flow (Default Guest):** `Compose UI ↔ HapticLangViewModel ↔ Pure-Kotlin Domain ↔ DataStore (ProfileStore & QuizStore)` with a green/lime `"Works 100% Offline"` badge.
    2. **Authenticated Cloud Sync Flow (Optional):** `DataStore ↔ AccountOwnership Guard ↔ CloudSyncRepository (CloudSyncEngine) ↔ Firebase Auth / Firestore (users/{uid}/...)` with `"Owner-only firestore.rules"` badge.
  - **Right (55%):** Clean dark-themed 2-column Track Checklist table (`#161616` rows, `#CBF43A` category headers).

### SPEAKER NOTES (~35 seconds)
> From an App Development standpoint, HapticLang uses MVVM with manual `AppContainer` injection and a zero-Android-import `domain` layer verified by 88 JVM unit tests. Notice our two distinct data flows: by default, every screen runs offline-first against Jetpack DataStore as the local source of truth. When a user optionally signs in with Firebase Authentication, `AccountOwnership` prevents guest or cross-account data mixing, and `CloudSyncRepository` merges records by ID and last-write-wins timestamp into owner-isolated Cloud Firestore rules. Even without `google-services.json`, the app compiles and runs seamlessly in guest mode.

---

## SLIDE 05 — Impact and Demo Summary

### SLIDE TITLE
Expected Impact, Key Differentiators & 6-Step Live Demo

### ON-SLIDE CONTENT
- **Impact:** Fast-to-learn, offline-reliable, eyes-free tactile alerts.
- **Differentiators:** 2-byte protocol; device/user/environment adaptation; adaptive learning.
- **6-step demo:**
  1. **Welcome & Calibration** — guest entry, tier, slider.
  2. **Composer & Phrases** — payload, playhead, environment.
  3. **Train** — 4 tabs, memory aids.
  4. **Quiz** — `Weak spots`, 2-replay limit.
  5. **Personalisation** — adaptive `speedScale`, gap updates.
  6. **Results** — `PRE`/`POST` bars, heat maps.
- **Pilot (`n = 4`, 40 trials):** 0% PRE → 40% POST (1.4% chance; indicative).
- **POST fields:** 85% Direction, 80% Distance, 90% Confirm, 50% Urgency.
- **Next:** Intent API, threshold calibration, caretaker pairing.

### SUGGESTED VISUAL
- **Left/Top (60%):** Two large phone screenshots side-by-side:
  1. `ComposerScreen` mid-playback showing the `0x.. 0x..` chip and `PatternVisualizer` playhead moving across colour-coded bands.
  2. `ResultsScreen` showing `AccuracyByFieldCard` (`PRE` vs `POST`, `80%` target dashed line, chance-floor diamonds).
- **Right/Bottom (40%):** Vertical 6-step numbered demo strip (`1`–`6` in `#CBF43A` circles) paired with a dark footer pill showing `Pilot (n = 4, 40 trials): 0% PRE → 40% POST (1.4% chance); indicative only`.

### SPEAKER NOTES (~35 seconds)
> HapticLang turns vibration into a learnable, reliable eyes-free channel. Unlike ad-hoc vibration patterns, it pairs a versioned 2-byte protocol with hardware, user, and environment adaptation plus a chance-corrected learning loop. In our 6-step demo: first, watch guest onboarding and hardware calibration; second, live `0x.. 0x..` encoding and the synced playhead in Composer; third, guided training across all 11 elements; fourth, adaptive `Weak spots` in Quiz; fifth, automatic profile tuning after mistakes; and sixth, paired `PRE` versus `POST` results against the 80% target. In our 4-participant pilot (40 counted trials): full-message recognition rose from 0% PRE to 40% POST (vs. 1.4% chance); field accuracy reached 85% Direction, 80% Distance, 90% Confirm, and 50% Urgency (indicative, not statistically conclusive). Next steps include an Android Intent API, threshold calibration, and paired caretaker messaging.

---

## Deck Preparation Guide

### (a) Screenshots to Capture & Slide Mapping

> Note: No device screenshots are currently committed under `docs/screenshots/` in the repository. Only `docs/assets/logo.png` exists today.

| Screenshot to Capture | Exact Screen & State to Show | Belongs On |
|---|---|---|
| **App Logo** (`docs/assets/logo.png`) | Existing asset in repo | **Slide 01** (and header motif) |
| **Welcome Screen** (`WelcomeScreen`) | Sign in / Create account / `Continue as guest` button | **Slide 04** (optional) & **Slide 05** (Demo Step 1) |
| **Settings & Calibration** (`SettingsScreen`) | Detected `CapabilityTier`, `amplitudeScale` slider, `Force full-strength mode` | **Slide 04** & **Slide 05** (Demo Step 1) |
| **Composer — Message Mode** (`ComposerScreen`) | Mid-playback showing `0x10 0x2A` 2-byte payload badge, `PatternVisualizer` white playhead, Environment chips (`QUIET`/`WALKING`/`POCKET`) | **Slide 02**, **Slide 03**, **Slide 05** (Demo Step 2) |
| **Composer — Phrase Board** (`ComposerScreen`) | Segmented `Phrases` tab with the 8 quick-tap phrase pills | **Slide 03** or **Slide 04** |
| **Train Screen** (`TrainScreen`) | One of the 4 swipeable `HorizontalPager` tabs with memory aid + highlighted preview | **Slide 05** (Demo Step 3) |
| **Quiz Setup & Trial** (`QuizScreen`) | `WeakSpotsCard` (`Focus on my weak spots`) + active trial with 2-replay counter | **Slide 05** (Demo Step 4) |
| **Settings — Personalisation History** (`SettingsScreen`) | Updated `speedScale`, `fieldGapOffset`, `tickDuration`, and `AdaptationRecord` card | **Slide 05** (Demo Step 5) |
| **Results Dashboard** (`ResultsScreen`) | Hero card, `AccuracyByFieldCard` (`80%` target + chance diamonds), confusion heat map, and `ChartInsights` dialog | **Slide 04** & **Slide 05** (Demo Step 6) |

---

### (b) Design Suggestions for the Deck
- **Match the App Palette (`ui/theme/Color.kt`):**
  - Slide canvas background: `#0A0A0A` (`HapticBackground`)
  - Primary card surface: `#161616` (`HapticCardBase`) with subtle `1px` border `rgba(255, 255, 255, 0.08)` (`HapticBorder`)
  - Nested pill/diagram node fill: `#232323` (`HapticNestedSurface`)
  - Primary accent (badges, arrows, numbers, key metrics): `#CBF43A` (`HapticLime`) with `#0A0A0A` dark text inside lime pills
  - Body & secondary text: `#FFFFFF` (`HapticWhite`) and `#8E8E8E` (`HapticSecondaryText`)
- **One Idea per Slide:** Keep every slide focused on one question (Who → Why → How → Android Architecture → Impact/Demo). Never cram prose paragraphs onto slides; put explanations in speaker notes.
- **Large Screenshots in Clean Frames:** Place physical-phone screenshots at 45–60% slide height inside rounded dark bezels (`20px–28px` corner radius) with subtle drop shadows so judges can read UI chips and `PatternVisualizer` bands from across a room.
- **Consistent Typography:** Use one clean geometric sans-serif (e.g., Inter or Roboto) at `>= 28 pt` for slide titles, `16–20 pt` for bullets, and `13–14 pt` monospace (`JetBrains Mono` or `Roboto Mono`) for hex payloads (`0x10 0x2A`), tags (`v1.4`), and API names.

---

### (c) Turning the Mermaid Diagram into an Image
1. Open **[https://mermaid.live](https://mermaid.live)** in your browser.
2. Paste the Mermaid code block from **Slide 03** into the left editor pane.
3. To match the dark/lime slide theme, add this init directive at the very top of the Mermaid editor before `flowchart LR`:
   ```text
   %%{init: {'theme': 'base', 'themeVariables': { 'background': '#0A0A0A', 'primaryColor': '#161616', 'primaryTextColor': '#FFFFFF', 'primaryBorderColor': '#CBF43A', 'lineColor': '#CBF43A', 'secondaryColor': '#232323', 'tertiaryColor': '#121212', 'fontFamily': 'Inter, sans-serif' }}}%%
   ```
4. In the top-right **Actions** panel on `mermaid.live`, click **Export SVG** (crisp vector for PowerPoint/Figma/Google Slides via SVG-to-EMF or Figma import) or **Export PNG** (use high resolution / `2x`–`3x` scale so text stays sharp on a 16:9 projector).
5. Drop the exported image directly onto **Slide 03** with a transparent or `#0A0A0A` background.

---

### Verification Audit
- **Pilot numbers populated:** Slide 05 (on-slide content, visual footer, and speaker notes) and `README.md` (Pilot Study section) are updated with the verified 4-participant (`P1`–`P4`, `40` counted trials) pilot results from the Results screen (`0%` PRE → `40%` POST full-message vs. `1.4%` chance; `POST` field accuracy `85%` Direction, `80%` Distance, `90%` Confirm, `50%` Urgency).
- **Remaining placeholder markers:** `0` across `SLIDES.md` and `README.md`.
- **Media status:** `docs/assets/logo.png` exists; `docs/screenshots/` has not yet been created or populated.
