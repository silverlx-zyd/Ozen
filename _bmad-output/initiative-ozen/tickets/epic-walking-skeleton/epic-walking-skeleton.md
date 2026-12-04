---
type: epic
title: "Walking skeleton — hear, translate, speak"
parent: initiative-ozen
covers: [CAP-1, CAP-2, CAP-3, CAP-4, CAP-6]
okrs: [OKR-1, OKR-2]
invariants: [INV-1, INV-2, INV-3, INV-5]
sources: [_bmad-output/initiative-ozen/initiative-ozen.md, _bmad-output/initiative-ozen/prd-ozen/prd-ozen.md]
companions: [_bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md]
after: []
refined: true
risk: high
---

# Walking skeleton — hear, translate, speak

## Description

The first working Ozen: a CI-built APK that prepares its offline models, reports whether the phone's on-device recognizer supports Hebrew offline, and turns one spoken Hebrew phrase into Russian text and Russian speech. See [the initiative](../../initiative-ozen.md) and [Architecture Spine](../../arch-spine-ozen/arch-spine-ozen.md).

## Outcome

The user installs the APK on the father's A56 and learns whether Hebrew works offline, and a spoken Hebrew phrase plays back as Russian speech within 5 s (OKR-1 Passable).

## OKRs

| ID | Measure | Baseline | Passable | Good | Excellent | How Measured | Owning Stories |
| --- | --- | --- | --- | --- | --- | --- | --- |
| OKR-1 | Lag: end of Hebrew phrase → start of Russian speech | n/a | ≤ 5 s | ≤ 3 s | ≤ 1.5 s | Session log | S2 |
| OKR-2 | Meaning kept in a 10-min sample | n/a | 60 % | 80 % | 90 % | Tester score | S2 |

## Invariants

- **INV-1 — Works offline:** After Prepare completes, Ozen shall recognize, translate and speak with no network connection.
- **INV-2 — Stays on the phone:** Ozen shall not send audio or text off the device.
- **INV-3 — No recordings kept:** Ozen shall not save captured audio to storage.
- **INV-5 — Failures are visible:** IF recognition, translation or TTS fails, THEN Ozen shall show the failure in Russian on screen.

## Requirements

- **E01-REQ-01 — CI build:** WHEN a commit is pushed, the CI workflow shall build a debug APK on ubuntu-latest.
- **E01-REQ-02 — CI artifact:** WHEN the CI build succeeds, the CI workflow shall upload the debug APK as an artifact.
- **E01-REQ-03 — Stable signing:** The build shall sign every debug APK with the committed debug keystore.
- **E01-REQ-04 — Prepare:** WHEN the user taps Prepare, Ozen shall download every missing Model pack item for the active Recognizer engine.
- **E01-REQ-05 — Item states:** The check screen shall show each Model pack item's state: missing, downloading, ready or failed.
- **E01-REQ-06 — Hebrew check:** The check screen shall state whether the on-device recognizer supports he-IL offline.
- **E01-REQ-07 — Prepare failure:** IF a Model pack item fails to download, THEN Ozen shall show that item as failed with a Retry action.
- **E01-REQ-08 — Start gate:** WHILE any Model pack item of the active Recognizer engine is not ready, Ozen shall disable Start.
- **E01-REQ-09 — Start:** WHEN the user taps Start, Ozen shall begin a Session in the listening state.
- **E01-REQ-10 — Foreground service:** WHILE a Session is active, Ozen shall run the pipeline in a foreground service with a notification holding Stop.
- **E01-REQ-11 — Recognize:** WHILE a Session is listening, the system recognizer shall turn Hebrew speech from the phone mic into Utterances.
- **E01-REQ-12 — Translate:** WHEN an Utterance becomes final, Ozen shall translate the Utterance into Russian on the device.
- **E01-REQ-13 — Speak:** WHEN a Translation is done, the Speaker shall speak the Russian text on the media audio stream.
- **E01-REQ-14 — Show:** WHEN a Translation is done, the screen shall show the Russian text with its Hebrew original.
- **E01-REQ-15 — Stop:** WHEN the user taps Stop, Ozen shall end the Session and stop speech.
- **E01-REQ-16 — Failure shown:** IF recognition, translation or speech fails, THEN Ozen shall show a Russian failure message on screen.
- **E01-REQ-17 (OKR-1) — Timing log:** WHEN an Utterance completes, the SessionLog shall record speech-end, final, translated, TTS-start and TTS-end times.
- **E01-REQ-18 — Log export:** WHEN the user taps Export log, Ozen shall open the share sheet with the SessionLog file.
- **E01-REQ-19 (OKR-2) — Scoring text:** The SessionLog shall record each Utterance's Hebrew text and its Russian Translation for tester scoring.

## Story Coverage Matrix

| Story | Chunky Vertical Slice | Requirements Covered | Binding Invariants | OKRs Moved |
| --- | --- | --- | --- | --- |
| **S1** | Fresh install: CI APK, Prepare, Hebrew check on the father's phone | E01-REQ-01..08 | INV-2 | — |
| **S2** | One Hebrew phrase → Russian text and speech, offline, logged | E01-REQ-09..19 | INV-1, INV-2, INV-3, INV-5 | OKR-1, OKR-2 |

## Done when

- CI produces a debug APK artifact that installs over the previous build without uninstalling.
- On the father's A56, the check screen states whether he-IL works offline; the user records the answer for OQ-1.
- In airplane mode, a spoken Hebrew phrase plays as Russian speech and shows on screen (INV-1).
- The SessionLog shows lag ≤ 5 s for a 10-phrase test (OKR-1 Passable).

## Boundaries

- Non-goal: continuous 1-hour listening and partial results (epic-lecture-mode).
- Non-goal: output-device display and the mic gate (epic-hearing-aid-audio).
- Non-goal: final UI layout, font sizes, speed control, Clear (epic-easy-ui-readme); this epic uses a plain working screen.
- Touch point: ML Kit Translation, Android TextToSpeech, on-device SpeechRecognizer — consumed; owner: epic-walking-skeleton.

## References

- parent — _bmad-output/initiative-ozen/initiative-ozen.md, section Capabilities
- prd — _bmad-output/initiative-ozen/prd-ozen/prd-ozen.md, section Epic map (E01)
- architecture — _bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md (AD-1, AD-2, AD-3, AD-5, AD-7, AD-9, AD-11, AD-12, AD-13)

## Notes

- Decision: 2026-12-04 — no epic PRD; personal stakes and the parent PRD, saved notes and architecture settle the behavior.
