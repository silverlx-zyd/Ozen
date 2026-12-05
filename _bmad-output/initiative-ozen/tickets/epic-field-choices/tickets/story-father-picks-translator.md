---
id: 1
type: story
title: "The translator can be chosen and its state is always visible"
parent: epic-field-choices
covers: [E06-REQ-01, E06-REQ-02, E06-REQ-03, E06-REQ-04, E06-REQ-05, E06-REQ-06, E06-REQ-07]
okrs: [OKR-2]
invariants: [INV-1, INV-2, INV-5]
context: [_bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md]
after: []
refined: true
hitl: false
risk: high
---

# The translator can be chosen and its state is always visible

## Description

Settings offers ML Kit or the direct NLLB translator; loading, failure, timeout and a pending marker are always shown, and the log names the engine.

## Requirements

- **E06-REQ-01 — Translator choice:** The Settings screen shall let the user choose the Translator engine between ML Kit and NLLB.
- **E06-REQ-02 — Direct translation:** WHERE NLLB is the Translator engine, Ozen shall translate Hebrew to Russian on the device without an English pivot.
- **E06-REQ-03 — NLLB download:** WHEN the user taps Prepare with NLLB chosen, Ozen shall download the NLLB files to app-private storage.
- **E06-REQ-04 — Model state visible (INV-5):** WHILE the NLLB model loads, the screen shall show a loading line; IF loading fails, THEN the screen shall show the reason in Russian.
- **E06-REQ-05 — Translation timeout (INV-5):** IF a translation takes longer than 45 s, THEN Ozen shall mark the phrase failed and show a Russian failure note.
- **E06-REQ-06 — Pending marker:** WHILE a phrase awaits its translation, the screen shall show a «перевод…» marker for it.
- **E06-REQ-07 (OKR-2) — Engine in log:** WHEN an Utterance completes, the SessionLog shall record the Translator engine and any translation error.

## Invariants & Boundaries

- Binding invariants: `INV-1`, `INV-2`, `INV-5`.
- Must not change: audio and text stay on the phone; no audio is stored.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E06-REQ-01/02 | Choose NLLB in Settings | Next phrase translated by NLLB, log translator=nllb | JVM test SwitchingTranslatorTest |
| E06-REQ-04 | Model missing or link error | Red Russian reason on screen | Device check |
| E06-REQ-05 | Translation never returns | Phrase FAILED after 45 s with Russian note | JVM test SessionControllerTest |
| E06-REQ-06 | Phrase in flight | «перевод…» shown | Device check |

Verify: With NLLB chosen and Prepare done, a Hebrew phrase shows «перевод…» then Russian; with the model missing the screen shows a Russian failure, never silence.

## References

- parent — _bmad-output/initiative-ozen/tickets/epic-field-choices/epic-field-choices.md, section Requirements
- decisions — _bmad-output/initiative-ozen/.memlog.md
