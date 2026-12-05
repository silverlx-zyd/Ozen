---
id: 3
type: story
title: "Each phrase says who spoke"
parent: epic-field-choices
covers: [E06-REQ-16, E06-REQ-17, E06-REQ-18]
okrs: []
invariants: [INV-1, INV-2, INV-3]
context: [_bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md]
after: [2]
refined: true
hitl: true
risk: medium
---

# Each phrase says who spoke

## Description

On-device voice prints give each phrase a per-session speaker number and colour, so the father can tell voices apart in a conversation.

## Requirements

- **E06-REQ-16 — Speaker label:** WHERE the speaker model is ready, Ozen shall label each phrase of 1 s or more with a speaker number and colour.
- **E06-REQ-17 — Voice prints not kept (INV-3):** Ozen shall keep voice prints in memory for the Session only and shall not save them to storage.
- **E06-REQ-18 — Speaker in log:** WHEN an Utterance completes, the SessionLog shall record its speaker number.

## Invariants & Boundaries

- Binding invariants: `INV-1`, `INV-2`, `INV-3`.
- Must not change: audio and text stay on the phone; no audio is stored.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E06-REQ-16 | Two alternating speakers | Different numbers; same person keeps number | Device check |
| E06-REQ-17 | Session ends | No voice print on disk | Code review, SpeakerTrackerTest |
| E06-REQ-18 | Phrase completes | Log line has speaker | Exported log |

Verify: Two people alternate in Hebrew; their phrases show different speaker labels and the same person keeps the same label.

## References

- parent — _bmad-output/initiative-ozen/tickets/epic-field-choices/epic-field-choices.md, section Requirements
- decisions — _bmad-output/initiative-ozen/.memlog.md
