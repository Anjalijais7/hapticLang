# HapticLang Specification v0.3

One invariant code, locally calibrated rendering: the *meaning* of a message never changes, only how it is rendered on a given phone, user and environment.

**Changes from v0.2 (found by testing on a real Samsung phone):** the four directions were too similar (short pulses and 80 ms gaps blurred together). Directions now differ in both pulse **count** and pulse **length**, gaps are longer, and the timing budget and speed range were adjusted to match.

All times are in milliseconds at the baseline (speedScale = 1.0, Quiet environment). **Put every constant in one `HapticTimings` object so they can be re-tuned in one place.**

## 1. Message Structure
A message always has **three fields in a fixed order, plus an optional fourth**, separated by a long FIELD_GAP so users can tell where a field ends:

```
[1 URGENCY] -gap- [2 DIRECTION] -gap- [3 DISTANCE] -gap- [4 CONFIRM, only if needed]
```

Amplitude carries **no meaning**. It is used only for calibration and environment, so adaptation can never change a message's meaning.

## 2. Timing Constants
| Name | Value | Meaning |
|---|---|---|
| TAP | 100 | short pulse in the direction field |
| LONG | 450 | long pulse in the direction field |
| TICK | 70 | distance tap (never below 60) |
| DIR_GAP | 150 | gap between pulses inside the direction field |
| TICK_GAP | 110 | gap between ticks, and inside the confirm field |
| FIELD_GAP | 400 | gap between fields (at least 2.5x DIR_GAP and 3.5x TICK_GAP) |
| REPEAT_GAP | max(1000, 3 x FIELD_GAP) | gap between repeats when repeat is on |

## 3. Field 1: Urgency (one pulse; longer means more urgent)
| Urgency | Pattern |
|---|---|
| Low | 1 pulse, 100 |
| Medium | 1 pulse, 250 |
| High | 1 pulse, 500 |

## 4. Field 2: Direction (four clearly different feels)
| Direction | Feel | Pattern | Total |
|---|---|---|---|
| Right | one long buzz | LONG | 450 |
| Left | two quick taps | TAP, TAP | 350 |
| Straight | three quick taps | TAP, TAP, TAP | 600 |
| Turn around | two long buzzes | LONG, LONG | 1,050 |

Each direction differs from every other in pulse count, pulse length or total length (Left and Straight differ by one tap; Right and Turn around differ by one long buzz). Memory aid: **one long = right, two taps = left, three taps = straight, two longs = turn around.**

## 5. Field 3: Distance (count of ticks; closer means more taps)
| Distance | Pattern | Total |
|---|---|---|
| Far | 1 tick | 70 |
| Mid | 2 ticks | 250 |
| Near | 3 ticks | 430 |

Ticks are separated by TICK_GAP. Teach this rule explicitly in training: **"closer = more taps".**

## 6. Field 4: Confirmation (only when action is required)
Two pulses of 120 with TICK_GAP between (total 350). It differs from Near (3 ticks of 70) by pulse count and length.

## 7. Worked Example
**Left, High, Near, Action required**

```
500                           urgency (High)
-400-
100 150 100                   direction (Left: 2 taps)
-400-
70 110 70 110 70              distance (Near: 3 ticks)
-400-
120 110 120                   confirm
```
Total = 500 + 400 + 350 + 400 + 430 + 400 + 350 = **2,830 ms**.
Longest message (High, Turn around, Near, Confirm) = **3,530 ms**. Shortest (Low, Left, Far, no confirm) = **1,320 ms**.

## 8. Timing Budget (enforced by unit tests, default profile)
| Case | Limit | Worst case |
|---|---|---|
| Quiet, speedScale 1.0 | at most 3.6 s | 3.53 s |
| Walking or Pocket, one play, speedScale 1.0 | at most 4.0 s | 3.89 s |
| Quiet, speedScale 1.2 | at most 4.3 s | 4.24 s |
| Walking or Pocket, one play, speedScale 1.2 | at most 4.8 s | 4.67 s |

Personalisation may exceed these slightly by design (extra spacing helps users who struggle). FIELD_GAP never exceeds 600 after all adjustments, and REPEAT_GAP is at least 3x FIELD_GAP.

## 9. Rendering Context (what may change, and what may not)
| Factor | May change | Must never change |
|---|---|---|
| Amplitude | calibration, environment | urgency meaning |
| Time scaling (speedScale 0.8 to 1.2) | all durations proportionally | field order, relative ratios |
| Spacing | FIELD_GAP offset (up to +100) | in-field gaps |
| Repetition | whole message plays twice (Walking, Pocket, or "repeat" learning aid) | the message |

### 9.1 Amplitude
`amplitude = clamp(170 x amplitudeScale x envMultiplier, 1, 255)`
- `amplitudeScale` comes from a 10-second onboarding calibration (too weak / just right / too strong), range 0.6 to 1.5.
- Same amplitude for every pulse in a message.

### 9.2 Environment modes (manual toggle; accelerometer auto-suggestion is a stretch goal)
| Mode | Amplitude x | FIELD_GAP x | Repeat |
|---|---|---|---|
| Quiet | 1.0 | 1.0 | no |
| Walking | 1.25 | 1.3 | twice |
| Pocket | 1.5 | 1.3 | twice |

Microphone-based noise sensing is deliberately excluded to avoid the microphone permission and the privacy cost.

### 9.3 Device capability tiers
| Tier | Condition | Rendering |
|---|---|---|
| 0 | no vibrator | visual-only mode; the visualiser still works |
| 1 | vibrator, no amplitude control | same timings at full strength |
| 2 | amplitude control | calibrated amplitude (Section 9.1) |
| 3 (stretch) | API 30+ and `arePrimitivesSupported` for the primitives used | ticks rendered as `PRIMITIVE_TICK`; falls back to Tier 2 if any primitive is unsupported |

**Frequency:** the waveform API exposes only timing and amplitude, so HapticLang does not set frequency directly. Tier 3 is the closest public handle on texture. This is documented as a limitation.

### 9.4 Personalisation (learning profile)
Stored: `speedScale`, `fieldGapOffset`, `tickDuration`, `amplitudeScale`, `repeatMessage`.
After each quiz round:
- Any element below 70%: `speedScale` +0.1 (max 1.2; durations scale up, so the message plays slower and pulses are longer) and `fieldGapOffset` +50 (max +100). If tick accuracy is low, `tickDuration` +10 (max 100).
- Overall accuracy below 60%: `repeatMessage = true` (repetition as a learning aid).
- All elements above 90%: `speedScale` -0.1 (min 0.8), `fieldGapOffset` -50 (min 0).

## 10. Wire Format (HapticCodec): what makes it "machine-readable"
Two bytes:

```
byte 0:  [ version : 4 bits ][ domain : 4 bits ]    version = 1, domain 0 = navigation
byte 1:  [ direction : 2 ][ urgency : 2 ][ distance : 2 ][ confirm : 1 ][ reserved : 1 ]
```
Direction: 0 Left, 1 Right, 2 Straight, 3 Turn around. Urgency 0-2. Distance 0-2. Confirm 0/1.
`HapticCodec.encode(message): ByteArray(2)` and `decode(bytes): Result` (unknown version or domain returns an error, never a crash).
Other domains (e.g. 1 = alerts) are reserved so the language can grow beyond navigation. Optional stretch: expose the codec through an Android Intent so other apps can send a payload.

## 11. Unit Tests (pure Kotlin, no phone needed)
1. **Conformance:** `decode(render(encode(m), ctx), ctx) == m` for all 72 messages, across all environment modes, speedScale 0.8 / 1.0 / 1.2 and capability tiers. (This checks the code is consistent with itself, not that humans can perceive it; only the quiz proves that.)
2. **Distinguishability:** every pair of the 72 rendered patterns differs structurally (a different field signature), checked by a pairwise matrix.
3. **Jitter robustness:** with plus or minus 15% random noise on durations and gaps, the decoder still returns the correct message for all 72.
4. **Timing budget:** Section 8, using the default profile.
5. **Gap ratios:** FIELD_GAP at least 2.5x DIR_GAP and 3.5x TICK_GAP, REPEAT_GAP at least 3x FIELD_GAP, FIELD_GAP at most 600.
6. **Codec:** round trip for all 72, and rejection of unknown versions.
7. **Pattern validity:** `timings.size == amplitudes.size`, the first entry is an off period, and there are no zero or negative durations.

## 12. Known Risks and Tuning Notes
- **Direction confusion** is the biggest risk (it showed up in the first phone test). Tune on the phone with your eyes closed before freezing the constants.
- Weak motors blur short pulses: raise TAP and TICK, or lengthen DIR_GAP and TICK_GAP.
- Phone vibration settings can scale or mute app vibrations (for example a vibration intensity setting, Battery Saver, or a manufacturer "touch feedback" option). Set the phone's vibration intensity to high while testing.
- Cases and pockets dampen vibration: test both, and use Pocket mode.
- Amplitude feels different on each phone: that is why calibration exists.
- **Plan B if directions are still confusable:** on phones with amplitude control, add a second channel (a strength shape, such as a rising or falling buzz) for direction only, and keep the timing patterns as the fallback.
