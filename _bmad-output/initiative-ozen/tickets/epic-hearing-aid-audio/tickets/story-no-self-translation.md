---
id: 2
type: story
title: "On the phone speaker, Ozen never translates itself"
parent: epic-hearing-aid-audio
covers: [E03-REQ-08, E03-REQ-09]
okrs: []
invariants: [INV-4]
context: [_bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md]
after: [1]
refined: false
hitl: false
risk: medium
---

# On the phone speaker, Ozen never translates itself

## Description

Adds the mic gate in `SessionController` (AD-8) so Russian speech from the phone speaker never reaches the recognizer.

## Requirements

- **E03-REQ-08 — Mic gate:** WHILE the Output device is the phone speaker, Ozen shall stop microphone capture from TTS start until TTS end.
- **E03-REQ-09 — Mic resume:** WHEN TTS ends on the phone speaker, Ozen shall resume microphone capture.

## Invariants & Boundaries

- Binding invariants: `INV-4` (No self-translation).
- Must not change: with Bluetooth output, the mic keeps running during speech.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E03-REQ-08 | Output = speaker; TTS starts | State → paused; recognizer stopped | JVM test with fakes |
| E03-REQ-09 | TTS ends | State → listening; recognizer restarted | JVM test |
| Bluetooth | Output = Bluetooth; TTS starts | State → speaking; recognizer running | JVM test |
| INV-4 | 10-min TV run, no Bluetooth | Zero Utterances matching Ozen's own Russian output | Exported log review |

Verify: With no Bluetooth, a 10-min Hebrew TV run logs zero Utterances that are Ozen's own Russian speech.

## References

- parent — _bmad-output/initiative-ozen/tickets/epic-hearing-aid-audio/epic-hearing-aid-audio.md, section Requirements
- architecture — _bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md (AD-5, AD-8)
