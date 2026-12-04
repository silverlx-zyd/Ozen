---
type: epic
title: "Lecture mode — continuous listening"
parent: initiative-ozen
covers: [CAP-1]
okrs: [OKR-1, OKR-3]
invariants: [INV-1, INV-5]
sources: [_bmad-output/initiative-ozen/initiative-ozen.md, _bmad-output/initiative-ozen/prd-ozen/prd-ozen.md]
companions: [_bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md]
after: []
refined: true
risk: high
---

# Lecture mode — continuous listening

## Description

Turns the one-phrase pipeline into hands-free listening for 1+ hours: continuous recognition, live partial results, screen on, working with the screen locked, and a speech queue that keeps up when Hebrew arrives faster than Russian speech. See [the initiative](../../initiative-ozen.md) and [Architecture Spine](../../arch-spine-ozen/arch-spine-ozen.md) (AD-2, AD-4, AD-6).

## Outcome

The father listens to a lecture for 60+ minutes with no touch, and Russian speech stays within 5 s of the speaker (OKR-3 and OKR-1 Passable).

## OKRs

| ID | Measure | Baseline | Passable | Good | Excellent | How Measured | Owning Stories |
| --- | --- | --- | --- | --- | --- | --- | --- |
| OKR-3 | Minutes of listening with no touch | n/a | 60 min | 90 min | 3 h | Wave-1 test run; session log | S1 |
| OKR-1 | Lag: end of Hebrew phrase → start of Russian speech | n/a | ≤ 5 s | ≤ 3 s | ≤ 1.5 s | Session log | S2 |

## Invariants

- **INV-1 — Works offline:** After Prepare completes, Ozen shall recognize, translate and speak with no network connection.
- **INV-5 — Failures are visible:** IF recognition, translation or TTS fails, THEN Ozen shall show the failure in Russian on screen.

## Requirements

- **E02-REQ-01 — Continuous:** WHILE a Session is listening, Ozen shall recognize consecutive Utterances without any user action.
- **E02-REQ-02 — Partials:** WHILE an Utterance is partial, the screen shall show its Hebrew text and update the text as recognition continues.
- **E02-REQ-03 — Screen on:** WHILE a Session is active and Ozen is in the foreground, Ozen shall keep the screen on.
- **E02-REQ-04 — Locked screen:** WHILE a Session is active with the screen locked, Ozen shall continue to recognize, translate and speak.
- **E02-REQ-05 — Auto restart:** IF the recognizer ends or reports a recoverable error, THEN Ozen shall restart recognition without user action.
- **E02-REQ-06 — Fatal error:** IF the recognizer reports a non-recoverable error, THEN Ozen shall stop the Session and show the reason in Russian.
- **E02-REQ-07 (OKR-3) — Session log:** WHEN a Session ends, the SessionLog shall record its start, end, touch count and recognizer restart count.
- **E02-REQ-08 — Speed-up:** IF more than 1 Translation waits for speech, THEN the Speaker shall raise the speech rate up to 1.3× the Speech rate.
- **E02-REQ-09 — Drop oldest:** IF more than 2 Translations still wait for speech, THEN Ozen shall drop the oldest unspoken Translations.
- **E02-REQ-10 — Show all:** The screen shall show every Translation, whether spoken or dropped.
- **E02-REQ-11 (OKR-1) — Drop log:** WHEN Ozen drops a Translation, the SessionLog shall record the drop and the queue length.

## Story Coverage Matrix

| Story | Chunky Vertical Slice | Requirements Covered | Binding Invariants | OKRs Moved |
| --- | --- | --- | --- | --- |
| **S1** | A 60-min lecture runs hands-free, screen on or locked | E02-REQ-01..07 | INV-1, INV-5 | OKR-3 |
| **S2** | Russian speech keeps up with a fast speaker | E02-REQ-08..11 | — | OKR-1 |

## Done when

- A 60-min TV run in airplane mode completes with zero touches (OKR-3 Passable), read from the SessionLog.
- During that run, the SessionLog shows lag ≤ 5 s on at least 90 % of Utterances (OKR-1 Passable).
- Locking the screen mid-run does not stop speech.

## Boundaries

- Non-goal: output-device display and the mic gate (epic-hearing-aid-audio).
- Non-goal: the embedded recognizer (epic-embedded-recognizer); this epic uses the system engine.
- Touch point: SessionController and Speaker from epic-walking-skeleton — extended; owner: epic-walking-skeleton.

## References

- parent — _bmad-output/initiative-ozen/initiative-ozen.md, section Capabilities
- prd — _bmad-output/initiative-ozen/prd-ozen/prd-ozen.md, section Epic map (E02)
- architecture — _bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md (AD-2, AD-4, AD-5, AD-6, AD-12)

## Notes

- Decision: 2026-12-04 — no epic PRD; personal stakes and the parent PRD and architecture settle the behavior.
- Open question: Battery drain limit per hour (PRD OQ-2); the user sets it after the first 60-min run.
- Decision: 2026-12-04 — "lag ≤ 5 s on at least 90 % of Utterances" is the starting pass rule for a lecture run; revisit after the first tests.
