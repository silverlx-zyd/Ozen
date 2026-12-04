---
id: 1
type: story
title: "The father runs a doctor visit without help"
parent: epic-easy-ui-readme
covers: [E05-REQ-01, E05-REQ-02, E05-REQ-03, E05-REQ-04, E05-REQ-05, E05-REQ-06, E05-REQ-07, E05-REQ-08, E05-REQ-09, E05-REQ-10, E05-REQ-11]
okrs: [OKR-4]
invariants: [INV-5]
context: [_bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md]
after: [epic-walking-skeleton, "3.1"]
refined: false
hitl: true
risk: medium
---

# The father runs a doctor visit without help

## Description

Reworks the main screen for an older user and adds the speed control and Clear. The father tries it in a role-play, then at a real event.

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

## Invariants & Boundaries

- Binding invariants: `INV-5` (Failures are visible) — error messages stay visible in the new layout.
- Must not change: Session behavior and the Output device logic.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E05-REQ-01/02 | 3 Translations | Russian large; Hebrew smaller, right-aligned RTL | Screenshot review |
| E05-REQ-03 | Android font size at max | Text grows; nothing clipped | Manual |
| E05-REQ-04 | 20 Translations | Newest visible without scrolling by hand | Manual |
| E05-REQ-05/09/10 | Main screen | Only the 4 items + Settings; all Russian | Screenshot review |
| E05-REQ-06/07 | Set 0.8×, restart app | Speech slower; slider still 0.8× | Manual |
| E05-REQ-08 | Tap Clear | Screen empty; Session state unchanged | Manual / UI test |
| E05-REQ-11 (OKR-4) | Real event | Dated note with event and verdict in the epic's Notes | User |

Verify: In a doctor-visit role-play the father starts, listens, clears and stops with no help; after a real event the user records his verdict.

## References

- parent — _bmad-output/initiative-ozen/tickets/epic-easy-ui-readme/epic-easy-ui-readme.md, section Requirements
- architecture — _bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md, section Consistency conventions

## Notes

- Decision: 2026-12-04 — layout defaults confirmed by the user: Russian ≥ 28 sp, Hebrew ≥ 18 sp; one large Start/Stop toggle, Clear and Settings secondary; speed slider 0.5×–1.5×, default 1.0×.
