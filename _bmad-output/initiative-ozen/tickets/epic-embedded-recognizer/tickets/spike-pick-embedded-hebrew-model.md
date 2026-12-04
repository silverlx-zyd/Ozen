---
id: 1
type: spike
title: "Which embedded Hebrew model meets the lag and meaning targets on the A56?"
parent: epic-embedded-recognizer
covers: [E04-REQ-01, E04-REQ-02, E04-REQ-03]
context: [_bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md]
after: [epic-walking-skeleton]
refined: false
hitl: true
risk: high
---

# Which embedded Hebrew model meets the lag and meaning targets on the A56?

## Description

If the A56 cannot recognize Hebrew offline (PRD OQ-1), Ozen needs an embedded model. Story 2 of this epic waits on the pick.

## Approach

1. Build a debug-only test screen that runs a sherpa-onnx engine on a 10-min Hebrew TV recording.
2. Candidate A: streaming Zipformer Hebrew (ivrit.ai `zipformer2-66m-streaming-he`, or its sherpa-onnx export).
3. Candidate B: a small ivrit.ai Whisper model with VAD on sherpa-onnx.
4. Measure lag, CPU, RAM and model size on the A56 for each candidate.
5. The user scores meaning on the Russian output of each candidate.
6. Time box: 2 working sessions. Exit: one candidate reaches OKR-1 and OKR-2 Passable, or neither does.

## Acceptance Criteria

1. **Candidate comparison:** Compare candidates by lag, meaning score, model size, CPU and RAM.
   Verify: table in this spike's Notes.
2. **Working prototype:** The chosen candidate transcribes the 10-min sample offline on the A56.
   Verify: debug test screen run with airplane mode on.
3. **Recorded decision:** Write the chosen model, size and download source into the architecture spine (AD-10).
   Verify: `_bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md`, AD-10.
4. **Owner sign-off:** The user accepts the pick.
   Verify: dated `Decision:` line in this spike's Notes.

## References

- parent — _bmad-output/initiative-ozen/tickets/epic-embedded-recognizer/epic-embedded-recognizer.md, section Requirements
- architecture — _bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md (AD-10)
- model — https://huggingface.co/ivrit-ai

## Notes

- The test recording is used only on the developer's device for measurement; Ozen itself stores no audio (INV-3).
- If neither candidate reaches Passable, the user decides between a larger model and accepting a lower band.
