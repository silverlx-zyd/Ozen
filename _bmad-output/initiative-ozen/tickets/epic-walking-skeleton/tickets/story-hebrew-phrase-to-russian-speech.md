---
id: 2
type: story
title: "A spoken Hebrew phrase comes back as Russian text and speech"
parent: epic-walking-skeleton
covers: [E01-REQ-09, E01-REQ-10, E01-REQ-11, E01-REQ-12, E01-REQ-13, E01-REQ-14, E01-REQ-15, E01-REQ-16, E01-REQ-17, E01-REQ-18, E01-REQ-19]
okrs: [OKR-1, OKR-2]
invariants: [INV-1, INV-2, INV-3, INV-5]
context: [_bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md]
after: [1]
refined: false
hitl: false
risk: high
---

# A spoken Hebrew phrase comes back as Russian text and speech

## Description

Builds the whole pipeline thin: Session, system recognizer, on-device translation, Speaker and SessionLog, so one Hebrew phrase becomes Russian text and speech offline.

## Requirements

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

## Invariants & Boundaries

- Binding invariants: `INV-1` (Works offline), `INV-2` (Stays on the phone), `INV-3` (No recordings kept), `INV-5` (Failures are visible).
- Must not change: Model pack and check screen from story 1.
- Contracts fixed by the spine: `HebrewRecognizer` / `RecognitionEvent` (AD-3), `SessionState` (AD-5), SessionLog line (AD-12).

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E01-REQ-09..14 | Airplane mode on; say "שלום, מה שלומך?" | Russian text shows; Russian speech plays | Manual on device |
| E01-REQ-15 | Tap Stop mid-speech | Speech stops; notification gone | Manual |
| E01-REQ-16 | Fake translator throws | Russian error message on screen; Session continues | JVM test with fake engines |
| E01-REQ-17 (OKR-1) | 10 phrases | Log has 5 times per Utterance; lag ≤ 5 s | Exported log |
| E01-REQ-19 (OKR-2) | 10-min TV sample | Log holds Hebrew + Russian per Utterance; tester scores ≥ 60 % | Exported log, tester score |
| INV-3 | After a Session | No audio files in app storage | `adb shell run-as` listing |
| SessionController | Fake recognizer events | States follow the PRD state diagram | JVM unit tests |

Verify: In airplane mode, the user says a Hebrew phrase; Russian text shows and Russian speech plays within 5 s, and the exported log shows the times.

## References

- parent — _bmad-output/initiative-ozen/tickets/epic-walking-skeleton/epic-walking-skeleton.md, section Requirements
- architecture — _bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md (AD-2, AD-3, AD-5, AD-7, AD-11, AD-12; Consistency conventions)
- prd — _bmad-output/initiative-ozen/prd-ozen/prd-ozen.md, section Shared nouns and seams

## Notes

- High risk: ML Kit may pivot he→ru through English. Extra check: the user scores a 10-min TV sample for OKR-2 after this story.
