---
id: 2
type: story
title: "Phrases are not lost around Ozen’s own speech"
parent: epic-field-choices
covers: [E06-REQ-08, E06-REQ-09, E06-REQ-10, E06-REQ-11, E06-REQ-12, E06-REQ-13, E06-REQ-14, E06-REQ-15]
okrs: [OKR-1]
invariants: [INV-4, INV-5]
context: [_bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md]
after: [epic-hearing-aid-audio]
refined: true
hitl: true
risk: high
---

# Phrases are not lost around Ozen’s own speech

## Description

The microphone stays open while Russian plays (own engine), Russian-like speech is vetoed, and phrases end by silence, forced end or a cut of continuous speech.

## Requirements

- **E06-REQ-08 — Mic open while speaking (amends INV-4):** WHERE the embedded engine and its language model are ready and listen-while-speaking is on, Ozen shall keep the microphone open during TTS.
- **E06-REQ-09 — Listen-while-speaking setting:** The Settings screen shall let the user turn listen-while-speaking on or off, on by default.
- **E06-REQ-10 — Russian veto:** IF the language check labels a phrase as Russian-like speech, THEN Ozen shall not translate it and shall log the language and reason.
- **E06-REQ-11 — Gate otherwise (INV-4):** IF the system engine is active, the language model is missing or listen-while-speaking is off, THEN Ozen shall stop microphone input during TTS on the phone speaker.
- **E06-REQ-12 — Silence setting:** The Settings screen shall let the user set the silence that ends a phrase from 0.4 to 1.6 s, 0.8 s by default.
- **E06-REQ-13 — Forced phrase end:** IF the recognized text stays unchanged for the longer of 2 s and twice the silence setting, THEN Ozen shall end the phrase.
- **E06-REQ-14 (OKR-1) — Continuous speech cut:** IF speech runs 9 s without a break, or a 0.3 s gap follows 5 s of speech, THEN Ozen shall end the phrase.
- **E06-REQ-15 — Input shown:** The screen shall show the active microphone input: built-in, or the Bluetooth device name.

## Invariants & Boundaries

- Binding invariants: `INV-4`, `INV-5`.
- Must not change: audio and text stay on the phone; no audio is stored.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E06-REQ-08/11 | Own engine vs system engine, TTS on speaker | Mic open vs gated | JVM test SessionControllerTest |
| E06-REQ-10 | Language ru during playback | Ignored, logged echo:ru | JVM test LanguageVetoTest |
| E06-REQ-14 | 25 s unbroken speech | Phrases end at 5-9 s | Device check, video |
| E06-REQ-12/13 | Silence slider, stalled text | Phrase ends accordingly | JVM test SilenceSettingTest |

Verify: On the phone speaker, counting aloud in Hebrew for 25 s with no pause yields every number translated; Russian speech nearby is not translated.

## References

- parent — _bmad-output/initiative-ozen/tickets/epic-field-choices/epic-field-choices.md, section Requirements
- decisions — _bmad-output/initiative-ozen/.memlog.md
