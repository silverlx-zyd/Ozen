---
id: 2
type: story
title: "Russian speech keeps up with a fast speaker"
parent: epic-lecture-mode
covers: [E02-REQ-08, E02-REQ-09, E02-REQ-10, E02-REQ-11]
okrs: [OKR-1]
invariants: []
context: [_bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md]
after: [1]
refined: false
hitl: false
risk: medium
---

# Russian speech keeps up with a fast speaker

## Description

Adds the speech backlog policy chosen by the user (AD-6) so lag stays bounded in lectures.

## Requirements

- **E02-REQ-08 — Speed-up:** IF more than 1 Translation waits for speech, THEN the Speaker shall raise the speech rate up to 1.3× the Speech rate.
- **E02-REQ-09 — Drop oldest:** IF more than 2 Translations still wait for speech, THEN Ozen shall drop the oldest unspoken Translations.
- **E02-REQ-10 — Show all:** The screen shall show every Translation, whether spoken or dropped.
- **E02-REQ-11 (OKR-1) — Drop log:** WHEN Ozen drops a Translation, the SessionLog shall record the drop and the queue length.

## Invariants & Boundaries

- Must not change: the user's Speech rate setting; speed-up is temporary and returns to the Speech rate when the queue empties.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E02-REQ-08 | Queue = 2 | Rate above Speech rate, at most 1.3× | JVM test with fake Speaker |
| E02-REQ-09 | Queue = 4 | Oldest 2 dropped; newest spoken | JVM test |
| E02-REQ-10 | 10 Translations in 5 s | All 10 on screen | JVM / UI test |
| E02-REQ-11 (OKR-1) | Any drop | Log line with drop + queue length | JVM test |
| Rate restore | Queue empties | Rate back to Speech rate | JVM test |

Verify: With a fake recognizer feeding 10 Translations in 5 s, speech speeds up, the oldest are dropped, all 10 show, and drops are logged.

## References

- parent — _bmad-output/initiative-ozen/tickets/epic-lecture-mode/epic-lecture-mode.md, section Requirements
- architecture — _bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md (AD-6)
