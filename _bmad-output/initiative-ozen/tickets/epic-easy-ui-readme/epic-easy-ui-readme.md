---
type: epic
title: "Easy UI for an older user and Russian README"
parent: initiative-ozen
covers: [CAP-5, CAP-6]
okrs: [OKR-4]
invariants: [INV-5]
sources: [_bmad-output/initiative-ozen/initiative-ozen.md, _bmad-output/initiative-ozen/prd-ozen/prd-ozen.md]
companions: [_bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md]
after: []
refined: true
risk: medium
---

# Easy UI for an older user and Russian README

## Description

Turns the plain working screen into one the father uses without help: large Russian text, smaller right-to-left Hebrew, few big controls, speech speed and Clear; plus the Russian README. See [the initiative](../../initiative-ozen.md).

## Outcome

The father runs a doctor visit with Ozen without help, and the user can set up a new phone from the README alone (OKR-4 Passable).

## OKRs

| ID | Measure | Baseline | Passable | Good | Excellent | How Measured | Owning Stories |
| --- | --- | --- | --- | --- | --- | --- | --- |
| OKR-4 | Real events where the father used Ozen and would use it again | 0 | 1 event | Weekly use | Prefers it to a human interpreter | Wave-2 conversation with the father | S1 |

## Invariants

- **INV-5 — Failures are visible:** IF recognition, translation or TTS fails, THEN Ozen shall show the failure in Russian on screen.

## Requirements

- **E05-REQ-01 — Russian large:** The main screen shall show each Russian Translation in large text, newest at the bottom.
- **E05-REQ-02 — Hebrew small RTL:** The main screen shall show each Hebrew original below its Russian Translation in smaller right-to-left text.
- **E05-REQ-03 — Font scale:** The main screen shall scale both text sizes with the Android font-size setting.
- **E05-REQ-04 — Auto scroll:** WHEN a new Translation appears, the main screen shall scroll to show the new Translation.
- **E05-REQ-05 — Few controls:** The main screen shall show only Start/Stop, Clear, the speech-speed control and the Output device.
- **E05-REQ-06 — Speed control:** WHEN the user changes the speech-speed control, the Speaker shall use the new Speech rate for the next Translation.
- **E05-REQ-07 — Speed kept:** Ozen shall keep the Speech rate between app launches.
- **E05-REQ-08 — Clear:** WHEN the user taps Clear, Ozen shall remove all shown Translations from the main screen.
- **E05-REQ-09 — Russian UI:** Ozen shall show every label, button and message in Russian.
- **E05-REQ-10 — Setup screen:** The main screen shall reach Prepare, the check screen and Export log through one Settings button.
- **E05-REQ-11 (OKR-4) — Father test:** WHEN the father uses Ozen at a real event, the user shall record the event and the father's verdict.
- **E05-REQ-12 — README:** The repository shall hold a README in Russian covering build, first-run setup, pairing the hearing aids, and limitations.

## Story Coverage Matrix

| Story | Chunky Vertical Slice | Requirements Covered | Binding Invariants | OKRs Moved |
| --- | --- | --- | --- | --- |
| **S1** | The father runs a doctor visit without help | E05-REQ-01..11 | INV-5 | OKR-4 |
| **S2** | A Russian README gets a new phone ready | E05-REQ-12 | — | — |

## Done when

- The father completes a doctor-visit role-play (Start, listen, Clear, Stop) without help.
- The father uses Ozen at one real event and the user records his verdict (OKR-4 Passable).
- Following only the README, the user installs, prepares and pairs a phone.

## Boundaries

- Non-goal: themes, history, saving transcripts.
- Non-goal: Russian → Hebrew (initiative non-goal).
- Touch point: Output device from epic-hearing-aid-audio — displayed; owner: epic-hearing-aid-audio.

## References

- parent — _bmad-output/initiative-ozen/initiative-ozen.md, section Capabilities
- prd — _bmad-output/initiative-ozen/prd-ozen/prd-ozen.md, section Epic map (E05)
- architecture — _bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md, section Consistency conventions

## Notes

- Decision: 2026-12-04 — no epic PRD or UX document; personal stakes, one simple screen.
- Assumption: Russian text at least 28 sp and Hebrew at least 18 sp at default font scale; confirm with the user.
- Assumption: Start/Stop is one large toggle button; Clear and Settings are secondary buttons; confirm with the user.
- Assumption: speech-speed control is a slider from 0.5× to 1.5× (default 1.0×); confirm with the user.
