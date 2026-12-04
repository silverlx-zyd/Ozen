---
id: 1
type: story
title: "A 60-minute lecture runs hands-free"
parent: epic-lecture-mode
covers: [E02-REQ-01, E02-REQ-02, E02-REQ-03, E02-REQ-04, E02-REQ-05, E02-REQ-06, E02-REQ-07]
okrs: [OKR-3]
invariants: [INV-1, INV-5]
context: [_bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md]
after: [epic-walking-skeleton]
refined: false
hitl: true
risk: high
---

# A 60-minute lecture runs hands-free

## Description

Makes the system recognizer run continuously (segmented session where supported, else instant restart), shows Hebrew partials live, and keeps the Session alive with the screen on or locked. The user runs the 60-min TV test.

## Requirements

- **E02-REQ-01 — Continuous:** WHILE a Session is listening, Ozen shall recognize consecutive Utterances without any user action.
- **E02-REQ-02 — Partials:** WHILE an Utterance is partial, the screen shall show its Hebrew text and update the text as recognition continues.
- **E02-REQ-03 — Screen on:** WHILE a Session is active and Ozen is in the foreground, Ozen shall keep the screen on.
- **E02-REQ-04 — Locked screen:** WHILE a Session is active with the screen locked, Ozen shall continue to recognize, translate and speak.
- **E02-REQ-05 — Auto restart:** IF the recognizer ends or reports a recoverable error, THEN Ozen shall restart recognition without user action.
- **E02-REQ-06 — Fatal error:** IF the recognizer reports a non-recoverable error, THEN Ozen shall stop the Session and show the reason in Russian.
- **E02-REQ-07 (OKR-3) — Session log:** WHEN a Session ends, the SessionLog shall record its start, end, touch count and recognizer restart count.

## Invariants & Boundaries

- Binding invariants: `INV-1` (Works offline), `INV-5` (Failures are visible).
- Must not change: the `HebrewRecognizer` interface (AD-3) and `SessionState` set (AD-5).

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E02-REQ-01/02 | 5 min of Hebrew TV | Partials update live; finals keep coming | Manual |
| E02-REQ-03 | 10 min, no touch, app open | Screen stays on | Manual |
| E02-REQ-04 | Lock screen mid-run | Russian speech continues | Manual |
| E02-REQ-05 | Fake recognizer ends / recoverable error | Recognition restarts; state stays listening | JVM test |
| E02-REQ-06 | Fake non-recoverable error | Session stopped; Russian reason shown | JVM test |
| E02-REQ-07 (OKR-3) | 60-min run, airplane mode | Log: duration ≥ 60 min, touches 0, restart count | Exported log |

Verify: A 60-min TV run in airplane mode finishes with zero touches; the SessionLog shows the run and the restart count.

## References

- parent — _bmad-output/initiative-ozen/tickets/epic-lecture-mode/epic-lecture-mode.md, section Requirements
- architecture — _bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md (AD-2, AD-4, AD-5, AD-12)

## Notes

- High risk: segmented-session support depends on the recognizer service. Extra check: log which mode ran (segmented or restart loop) on the A56.
- The user records battery drain from this run to settle PRD OQ-2.
