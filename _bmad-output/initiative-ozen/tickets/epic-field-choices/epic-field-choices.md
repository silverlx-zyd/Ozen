---
type: epic
title: "Choices and fixes from real-phone testing"
parent: initiative-ozen
covers: [CAP-1, CAP-2]
okrs: [OKR-1, OKR-2]
invariants: [INV-1, INV-2, INV-3, INV-4, INV-5]
sources: [_bmad-output/initiative-ozen/initiative-ozen.md, _bmad-output/initiative-ozen/.memlog.md]
companions: [_bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md]
after: [epic-walking-skeleton, epic-hearing-aid-audio, epic-embedded-recognizer]
refined: true
risk: high
---

# Choices and fixes from real-phone testing

## Description

Adopts what real-phone testing added after the first five epics were built: a second translator (NLLB), a microphone that stays open while Russian plays, phrase endings for continuous speech, and speaker labels. Built before it was ticketed; this epic records it and what is still unproven on the A56. Source: the dated decisions in the initiative memlog.

## Outcome

The father loses fewer phrases, can pick the better translator, and can tell speakers apart (OKR-2, OKR-1).

## OKRs

| ID | Measure | Baseline | Passable | Good | Excellent | How Measured | Owning Stories |
| --- | --- | --- | --- | --- | --- | --- | --- |
| OKR-1 | Lag: end of Hebrew phrase → start of Russian speech | n/a | ≤ 5 s | ≤ 3 s | ≤ 1.5 s | Session log | S2 |
| OKR-2 | Meaning kept in a 10-min sample | n/a | 60 % | 80 % | 90 % | Tester score, ML Kit vs NLLB on one sample | S1 |

## Invariants

- **INV-1 — Works offline:** After Prepare completes, Ozen shall recognize, translate and speak with no network connection.
- **INV-2 — Stays on the phone:** Ozen shall not send audio or text off the device.
- **INV-3 — No recordings kept:** Ozen shall not save captured audio to storage.
- **INV-4 — No self-translation (amended 2026-12-05):** IF TTS plays through the phone speaker, THEN Ozen shall stop microphone capture until TTS ends, unless listen-while-speaking is on with the own engine and its language check, which vetoes Russian.
- **INV-5 — Failures are visible:** IF recognition, translation or TTS fails, THEN Ozen shall show the failure in Russian on screen.

## Requirements

- **E06-REQ-01 — Translator choice:** The Settings screen shall let the user choose the Translator engine between ML Kit and NLLB.
- **E06-REQ-02 — Direct translation:** WHERE NLLB is the Translator engine, Ozen shall translate Hebrew to Russian on the device without an English pivot.
- **E06-REQ-03 — NLLB download:** WHEN the user taps Prepare with NLLB chosen, Ozen shall download the NLLB files to app-private storage.
- **E06-REQ-04 — Model state visible (INV-5):** WHILE the NLLB model loads, the screen shall show a loading line; IF loading fails, THEN the screen shall show the reason in Russian.
- **E06-REQ-05 — Translation timeout (INV-5):** IF a translation takes longer than 45 s, THEN Ozen shall mark the phrase failed and show a Russian failure note.
- **E06-REQ-06 — Pending marker:** WHILE a phrase awaits its translation, the screen shall show a «перевод…» marker for it.
- **E06-REQ-07 (OKR-2) — Engine in log:** WHEN an Utterance completes, the SessionLog shall record the Translator engine and any translation error.
- **E06-REQ-08 — Mic open while speaking (amends INV-4):** WHERE the embedded engine and its language model are ready and listen-while-speaking is on, Ozen shall keep the microphone open during TTS.
- **E06-REQ-09 — Listen-while-speaking setting:** The Settings screen shall let the user turn listen-while-speaking on or off, on by default.
- **E06-REQ-10 — Russian veto:** IF the language check labels a phrase as Russian-like speech, THEN Ozen shall not translate it and shall log the language and reason.
- **E06-REQ-11 — Gate otherwise (INV-4):** IF the system engine is active, the language model is missing or listen-while-speaking is off, THEN Ozen shall stop microphone input during TTS on the phone speaker.
- **E06-REQ-12 — Silence setting:** The Settings screen shall let the user set the silence that ends a phrase from 0.4 to 1.6 s, 0.8 s by default.
- **E06-REQ-13 — Forced phrase end:** IF the recognized text stays unchanged for the longer of 2 s and twice the silence setting, THEN Ozen shall end the phrase.
- **E06-REQ-14 (OKR-1) — Continuous speech cut:** IF speech runs 9 s without a break, or a 0.3 s gap follows 5 s of speech, THEN Ozen shall end the phrase.
- **E06-REQ-15 — Input shown:** The screen shall show the active microphone input: built-in, or the Bluetooth device name.
- **E06-REQ-16 — Speaker label:** WHERE the speaker model is ready, Ozen shall label each phrase of 1 s or more with a speaker number and colour.
- **E06-REQ-17 — Voice prints not kept (INV-3):** Ozen shall keep voice prints in memory for the Session only and shall not save them to storage.
- **E06-REQ-18 — Speaker in log:** WHEN an Utterance completes, the SessionLog shall record its speaker number.

## Story Coverage Matrix

| Story | Chunky Vertical Slice | Requirements Covered | Binding Invariants | OKRs Moved |
| --- | --- | --- | --- | --- |
| **S1** | The translator can be chosen and its state is always visible | E06-REQ-01, E06-REQ-02, E06-REQ-03, E06-REQ-04, E06-REQ-05, E06-REQ-06, E06-REQ-07 | INV-1, INV-2, INV-5 | OKR-2 |
| **S2** | Phrases are not lost around Ozen’s own speech | E06-REQ-08, E06-REQ-09, E06-REQ-10, E06-REQ-11, E06-REQ-12, E06-REQ-13, E06-REQ-14, E06-REQ-15 | INV-4, INV-5 | OKR-1 |
| **S3** | Each phrase says who spoke | E06-REQ-16, E06-REQ-17, E06-REQ-18 | INV-1, INV-2, INV-3 | — |

## Done when

- On the A56, ML Kit and NLLB are compared on one 10-min Hebrew sample (OKR-2) and NLLB lag stays ≤ 5 s on most phrases.
- A 10-min run on the phone speaker with listen-while-speaking on logs zero self-translated Utterances (INV-4 as amended).
- 25 s of unbroken Hebrew speech is fully translated in phrases.
- Two speakers get distinct labels in a real conversation.

## Boundaries

- Non-goal: naming or remembering people across sessions (labels are per session).
- Non-goal: translating Russian to Hebrew.
- Touch point: NLLB-200 distilled 600M (CC-BY-NC 4.0, personal use) and ONNX Runtime — consumed; owner: epic-field-choices.
- Touch point: WeSpeaker ResNet34 voice-print model via GitHub releases — one-time download in Prepare; owner: epic-field-choices.

## References

- parent — _bmad-output/initiative-ozen/initiative-ozen.md, section Capabilities
- decisions — _bmad-output/initiative-ozen/.memlog.md (2026-12-04 to 2026-12-05)
- architecture — _bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md (AD-3, AD-8, AD-9, AD-10, AD-12: to be updated by Winston)

## Notes

- Decision: 2026-12-05 — REPLAN, contained path chosen by the user: record the post-build features as one epic of already-built stories; amend INV-4 here and in the initiative; PRD and spine updates go to John and Winston later.
- Source conflict: the PRD and spine (AD-8) still state INV-4 as absolute; code relaxes it for the own engine (E06-REQ-08/11). Owner: John (PRD), Winston (AD-8).
- Open question: Is a per-session speaker label wanted beyond a trial (needs CAP-7 in the PRD)? Owner: the user, after testing with real conversations.
