# HapticLang Specification v0.2

One invariant code, locally calibrated rendering: the *meaning* of a message never changes, only how it is rendered on a given phone, user and environment.

All times are in milliseconds at the baseline (speedScale = 1.0, Quiet environment). **Tune on your real phone before freezing.**

## 1. Message Structure
A message always has **three fields in a fixed order, plus an optional fourth**, separated by a long FIELD_GAP so users can tell where a field ends:

```
[1 URGENCY] -gap- [2 DIRECTION] -gap- [3 DISTANCE] -gap- [4 CONFIRM, only if needed]
```

Amplitude carries **no meaning**. It is used only for calibration and environment. This is why adaptation can never change a message's meaning.

## 2. Timing Constants
| Name | Value | Meaning |
|---|---|---|
| SHORT | 80 | short pulse |
| LONG | 240 | long pulse |
| TICK | 60 | distance tap (never below 60, the blur floor) |
| GAP | 80 | gap between pulses inside a field |
| FIELD_GAP | 300 | gap between fields (at least 3.5x GAP) |
| REPEAT_GAP | max(1000, 3 x FIELD_GAP) | gap between repeats when repeat is on |

## 3. Field 1: Urgency (one pulse; longer means more urgent)
| Urgency | Pattern |
|---|---|
| Low | 1 pulse, 100 |
| Medium | 1 pulse, 250 |
| High | 1 pulse, 500 |

## 4. Field 2: Direction (pulse shapes)
| Direction | Pattern | Total |
|---|---|---|
| Left | SHORT, SHORT, SHORT | 400 |
| Right | LONG | 240 |
| Straight | SHORT, LONG | 400 |
| Turn around | LONG, LONG | 560 |

Left (3 pulses) and Straight (2 pulses) share a total length but differ in pulse count and shape. Right is the only single-pulse direction.

## 5. Field 3: Distance (count of taps; closer means more taps)
| Distance | Pattern | Total |
|---|---|---|
| Far | 1 tick | 60 |
| Mid | 2 ticks | 200 |
| Near | 3 ticks | 340 |

Teach this rule explicitly in training: **"closer = more taps".**

## 6. Field 4: Confirmation (only when action is required)
Two pulses of 120 with GAP between (total 320). Distinct from Near (3 x 60) by pulse count and length, and above the blur floor.

## 7. Worked Example
**Left, High, Near, Action required**

```
500                          urgency (High)
-300-
80 80 80 80 80               direction (Left: 3 short pulses)
-300-
60 80 60 80 60               distance (Near: 3 ticks)
-300-
120 80 120                   confirm
```
Total = 500 + 300 + 400 + 300 + 340 + 300 + 320 = **2,460 ms**.
Longest possible message (High, Turn around, Near, Confirm) = **2,620 ms**. Shortest (Low, Right, Far) = **1,000 ms**.

## 8. Timing Budget (enforced by unit tests)
- Quiet mode, speedScale up to 1.3: every message **at most 3.5 s** (worst case 2,620 x 1.3 = 3,406 ms).
- Any environment mode, one play, speedScale up to 1.3: **at most 4.0 s** (worst case in Walking about 3.76 s).
- FIELD_GAP never exceeds 600 after all adjustments, and REPEAT_GAP is at least 3x FIELD_GAP.

## 9. Rendering Context (what may change, and what may not)
| Factor | May change | Must never change |
|---|---|---|
| Amplitude | calibration, environment | urgency meaning |
| Time scaling (speedScale 0.8 to 1.3) | all durations proportionally | field order, relative ratios |
| Spacing | FIELD_GAP offset, up to 600 | in-field gaps |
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
| 1 | vibrator, no amplitude control | same timings at full strength; pulses never shorter than 60 |
| 2 | amplitude control | calibrated amplitude (Section 9.1) |
| 3 (stretch) | API 30+ and `arePrimitivesSupported` for the primitives used | ticks rendered as `PRIMITIVE_TICK` for a crisper texture; falls back to Tier 2 if any primitive is unsupported, because an unsupported primitive makes the whole composition fail |

**Frequency:** the waveform API exposes only timing and amplitude, so HapticLang does not set frequency directly. Tier 3 is the closest public handle on texture. This is documented as a limitation, not hidden.

### 9.4 Personalisation (learning profile)
Stored: `speedScale`, `fieldGapOffset`, `tickDuration`, `amplitudeScale`, `repeatMessage`.
After each quiz round:
- Any element below 70%: `speedScale` +0.1 (max 1.3), `fieldGapOffset` +50 (max +150), and if tick accuracy is low, `tickDuration` +10 (max 90).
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
1. **Conformance:** `decode(render(encode(m), ctx), ctx) == m` for all 72 messages, across all environment modes, speedScale extremes and capability tiers. (This checks the code is consistent with itself, not that humans can perceive it; only the quiz proves that.)
2. **Distinguishability:** every pair of the 72 rendered patterns differs structurally (a different field signature), checked by a pairwise matrix.
3. **Jitter robustness:** with plus or minus 15% random noise on durations and gaps, the decoder still returns the correct message for all 72.
4. **Timing budget:** Section 8, in Quiet and in every environment mode.
5. **Gap ratios:** FIELD_GAP at least 3.5x GAP, REPEAT_GAP at least 3x FIELD_GAP, FIELD_GAP at most 600.
6. **Codec:** round trip for all 72, and rejection of unknown versions.
7. **Pattern validity:** `timings.size == amplitudes.size`, the first entry is an off period, and there are no zero or negative durations.

## 12. Known Risks
- Weak motors blur short pulses: raise `tickDuration`, and keep SHORT at or above 80.
- Cases and pockets dampen vibration: test both, and use Pocket mode.
- Amplitude feels different on each phone: that is why calibration exists.
- Count-based fields (Left, Distance) are the likeliest confusions: the quiz confusion matrix will show it.
