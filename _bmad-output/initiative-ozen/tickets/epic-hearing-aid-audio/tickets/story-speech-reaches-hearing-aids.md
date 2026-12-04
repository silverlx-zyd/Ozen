---
id: 1
type: story
title: "Russian speech reaches the hearing aids and the screen names them"
parent: epic-hearing-aid-audio
covers: [E03-REQ-01, E03-REQ-02, E03-REQ-03, E03-REQ-04, E03-REQ-05, E03-REQ-06, E03-REQ-07, E03-REQ-10, E03-REQ-11, E03-REQ-12]
okrs: [OKR-1]
invariants: []
context: [_bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md]
after: [epic-walking-skeleton]
refined: false
hitl: true
risk: high
---

# Russian speech reaches the hearing aids and the screen names them

## Description

Adds `OutputMonitor` and confirms the media-only audio rule on the real Phonak hearing aids. The user pairs the hearing aids and runs the test.

## Requirements

- **E03-REQ-01 — Media stream:** The Speaker shall play Russian speech on the media audio stream.
- **E03-REQ-02 — No call mode:** Ozen shall not switch a Bluetooth audio device into call (HFP/SCO) mode.
- **E03-REQ-03 — Phone mic:** Ozen shall capture speech from the phone's built-in microphone.
- **E03-REQ-04 — Output shown:** The screen shall show the current Output device: the Bluetooth device name, or "phone speaker".
- **E03-REQ-05 — Output change:** WHEN the Output device changes during a Session, the screen shall show the new Output device.
- **E03-REQ-06 — Disconnect pause:** IF the hearing aids disconnect during a Session, THEN Ozen shall pause listening and speech.
- **E03-REQ-10 — Disconnect alert:** WHEN Ozen pauses for a hearing-aid disconnect, Ozen shall show a Russian alert asking to continue on the phone speaker or stop.
- **E03-REQ-11 — Continue on speaker:** WHEN the user chooses to continue, Ozen shall resume the Session on the phone speaker.
- **E03-REQ-12 — Reconnect:** IF the hearing aids reconnect while the alert shows, THEN Ozen shall close the alert and resume the Session on the hearing aids.
- **E03-REQ-07 (OKR-1) — Device in log:** WHEN an Utterance completes, the SessionLog shall record the Output device used.

## Invariants & Boundaries

- Must not change: Speaker attributes from epic-walking-skeleton (AD-7); this story verifies them on the hearing aids.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E03-REQ-01/02 | Hearing aids paired; 10 phrases | Russian in hearing aids; no call-mode tone; Android shows media, not call | Manual with Phonak |
| E03-REQ-03 | Hearing aids paired | Recognition uses phone mic (speak near phone, not aids) | Manual |
| E03-REQ-04 | Hearing aids paired / not | Screen shows their name / "phone speaker" | Manual |
| E03-REQ-05/06/10 | Turn Bluetooth off mid-Session | Listening and speech pause; Russian alert asks continue or stop | Manual |
| E03-REQ-11 | Choose continue | Session resumes; screen shows phone speaker | Manual |
| E03-REQ-12 | Bluetooth back on while alert shows | Alert closes; Session resumes on hearing aids | Manual |
| E03-REQ-07 (OKR-1) | 10 phrases via hearing aids | Log has device + lag ≤ 5 s | Exported log |
| OutputMonitor | Fake device callbacks | Correct OutputDevice values | JVM test |

Verify: With the hearing aids paired, Russian plays in them and the screen shows their name; switching Bluetooth off pauses the Session and shows the continue-or-stop alert.

## References

- parent — _bmad-output/initiative-ozen/tickets/epic-hearing-aid-audio/epic-hearing-aid-audio.md, section Requirements
- architecture — _bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md (AD-7, AD-8, AD-12)

## Notes

- High risk: Phonak firmware may still switch profile. Extra check: watch the hearing aids' own audio indicator and Android's Bluetooth panel during a 10-min run.
