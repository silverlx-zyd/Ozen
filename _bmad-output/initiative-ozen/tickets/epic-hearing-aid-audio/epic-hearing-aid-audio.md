---
type: epic
title: "Hearing-aid audio routing"
parent: initiative-ozen
covers: [CAP-3]
okrs: [OKR-1]
invariants: [INV-4]
sources: [_bmad-output/initiative-ozen/initiative-ozen.md, _bmad-output/initiative-ozen/prd-ozen/prd-ozen.md]
companions: [_bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md]
after: []
refined: true
risk: high
---

# Hearing-aid audio routing

## Description

Makes Russian speech reach the Phonak hearing aids as media audio over Bluetooth, shows where audio goes, and stops the app from translating its own voice on the phone speaker. See [the initiative](../../initiative-ozen.md) and [Architecture Spine](../../arch-spine-ozen/arch-spine-ozen.md) (AD-7, AD-8).

## Outcome

The father hears Russian in his hearing aids and sees their name on screen, and on the phone speaker Ozen never translates itself (INV-4).

## OKRs

| ID | Measure | Baseline | Passable | Good | Excellent | How Measured | Owning Stories |
| --- | --- | --- | --- | --- | --- | --- | --- |
| OKR-1 | Lag: end of Hebrew phrase → start of Russian speech | n/a | ≤ 5 s | ≤ 3 s | ≤ 1.5 s | Session log, run with hearing aids | S1 |

## Invariants

- **INV-4 — No self-translation:** IF TTS plays through the phone speaker, THEN Ozen shall stop microphone capture until TTS ends.

## Requirements

- **E03-REQ-01 — Media stream:** The Speaker shall play Russian speech on the media audio stream.
- **E03-REQ-02 — No call mode:** Ozen shall not switch a Bluetooth audio device into call (HFP/SCO) mode.
- **E03-REQ-03 — Phone mic:** Ozen shall capture speech from the phone's built-in microphone.
- **E03-REQ-04 — Output shown:** The screen shall show the current Output device: the Bluetooth device name, or "phone speaker".
- **E03-REQ-05 — Output change:** WHEN the Output device changes during a Session, the screen shall show the new Output device.
- **E03-REQ-06 — Disconnect pause:** IF the hearing aids disconnect during a Session, THEN Ozen shall pause listening and speech.
- **E03-REQ-10 — Disconnect alert:** WHEN Ozen pauses for a hearing-aid disconnect, Ozen shall show a Russian alert asking to continue on the phone speaker or stop.
- **E03-REQ-11 — Continue on speaker:** WHEN the user chooses to continue, Ozen shall resume the Session on the phone speaker.
- **E03-REQ-12 — Reconnect:** IF the hearing aids reconnect while the alert shows, THEN Ozen shall close the alert and resume the Session on the hearing aids.
- **E03-REQ-07 (OKR-1) — Device in log:** WHEN an Utterance completes, the SessionLog shall record the Output device used.
- **E03-REQ-08 — Mic gate (amended 2026-12-05, see E06-REQ-08/11):** WHILE the Output device is the phone speaker, Ozen shall stop microphone capture from TTS start until TTS end, unless listen-while-speaking applies.
- **E03-REQ-09 — Mic resume:** WHEN TTS ends on the phone speaker, Ozen shall resume microphone capture.

## Story Coverage Matrix

| Story | Chunky Vertical Slice | Requirements Covered | Binding Invariants | OKRs Moved |
| --- | --- | --- | --- | --- |
| **S1** | Russian speech reaches the paired hearing aids and the screen names them | E03-REQ-01..07, E03-REQ-10..12 | — | OKR-1 |
| **S2** | On the phone speaker, Ozen never translates itself | E03-REQ-08..09 | INV-4 | — |

## Done when

- With the Phonak hearing aids paired, Russian speech plays in them and the screen shows their name.
- The hearing aids stay in media mode for a whole Session (no call-mode switch heard or shown).
- On the phone speaker, a 10-min run logs zero self-translated Utterances (INV-4).

## Boundaries

- Non-goal: ASHA or LE Audio support; the hearing aids use Bluetooth Classic.
- Non-goal: pairing inside the app; pairing stays in Android Bluetooth settings (documented in the README, epic-easy-ui-readme).
- Touch point: Android audio routing and Bluetooth A2DP — consumed; owner: epic-hearing-aid-audio.

## References

- parent — _bmad-output/initiative-ozen/initiative-ozen.md, section Capabilities
- prd — _bmad-output/initiative-ozen/prd-ozen/prd-ozen.md, section Epic map (E03)
- architecture — _bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md (AD-7, AD-8, AD-12)

## Notes

- Decision: 2026-12-04 — no epic PRD; personal stakes and the parent PRD and architecture settle the behavior.
- Decision: 2026-12-04 — when the hearing aids disconnect, Ozen pauses, alerts, and waits for the user's answer (continue on the phone speaker or stop).
- Decision: 2026-12-05 — REPLAN: E03-REQ-08 relaxed for the own engine by epic-field-choices story 2 (E06-REQ-08/11). Built story 3.2 stays as built; its plan is not rewritten. Its 10-min zero-self-translation check now runs with the setting on and off.
