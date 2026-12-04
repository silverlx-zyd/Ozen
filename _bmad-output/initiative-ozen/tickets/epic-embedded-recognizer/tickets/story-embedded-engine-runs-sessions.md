---
id: 2
type: story
title: "Lectures and doctor visits run on the embedded engine"
parent: epic-embedded-recognizer
covers: [E04-REQ-04, E04-REQ-05, E04-REQ-06, E04-REQ-07, E04-REQ-08, E04-REQ-09, E04-REQ-10, E04-REQ-11]
okrs: [OKR-1, OKR-2, OKR-3]
invariants: [INV-1, INV-2]
context: [_bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md]
after: [1, epic-lecture-mode]
refined: false
hitl: true
risk: high
---

# Lectures and doctor visits run on the embedded engine

## Description

Ships the model picked in the spike as `EmbeddedRecognizer`, downloaded in Prepare. The user runs the 60-min test on the A56.

## Requirements

- **E04-REQ-04 — Same interface:** WHERE the embedded engine is active, Ozen shall recognize Hebrew through the `HebrewRecognizer` interface.
- **E04-REQ-05 — Model download:** WHEN the user taps Prepare with the embedded engine active, Ozen shall download the embedded model to app-private storage.
- **E04-REQ-06 — No bundling:** The APK shall not contain embedded model files.
- **E04-REQ-07 — Model check:** The check screen shall show the embedded model as a Model pack item with its state.
- **E04-REQ-08 — Corrupt model:** IF the embedded model fails to load, THEN Ozen shall mark the item failed and offer Retry.
- **E04-REQ-09 (OKR-3) — Endurance:** WHILE the embedded engine is active, Ozen shall run a 60-min Session with no touch.
- **E04-REQ-10 — Auto engine:** IF the check screen reports no offline he-IL support, THEN Ozen shall make the embedded engine active.
- **E04-REQ-11 — Manual engine:** The Settings screen shall let the user switch the Recognizer engine between system and embedded.

## Invariants & Boundaries

- Binding invariants: `INV-1` (Works offline), `INV-2` (Stays on the phone).
- Must not change: `HebrewRecognizer` / `RecognitionEvent` (AD-3); the system engine keeps working.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E04-REQ-04 | Embedded engine active; 10 phrases | Russian text and speech as on the system engine | Manual on A56 |
| E04-REQ-05/07 | Fresh install, Prepare | Embedded model item goes to ready | Manual |
| E04-REQ-06 | Build APK | APK size grows by less than 10 MB vs. previous build | CI artifact size |
| E04-REQ-08 | Truncate the model file | Item failed + Retry; Retry fixes it | Manual |
| E04-REQ-10 | Check reports no offline he-IL | Embedded engine active after Prepare | Manual / JVM test |
| E04-REQ-11 | Switch engine in Settings | Next Session uses the chosen engine | Manual |
| E04-REQ-09 (OKR-3) | 60-min TV run, airplane mode | Zero touches; meaning ≥ 60 %; lag ≤ 5 s | Exported log + tester score |

Verify: In airplane mode on the embedded engine, a 60-min TV run passes with no touch, meaning ≥ 60 % and lag ≤ 5 s.

## References

- parent — _bmad-output/initiative-ozen/tickets/epic-embedded-recognizer/epic-embedded-recognizer.md, section Requirements
- architecture — _bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md (AD-3, AD-9, AD-10)

## Notes

- Decision: 2026-12-04 — engine choice is both automatic (from the Hebrew check) and manual (Settings).
- High risk: CPU heat and battery over 60 min. Extra check: record battery drain and compare with the PRD OQ-2 limit.
