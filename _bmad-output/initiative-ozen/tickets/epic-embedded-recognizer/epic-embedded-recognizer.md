---
type: epic
title: "Embedded Hebrew recognizer fallback"
parent: initiative-ozen
covers: [CAP-1]
okrs: [OKR-1, OKR-2, OKR-3]
invariants: [INV-1, INV-2]
sources: [_bmad-output/initiative-ozen/initiative-ozen.md, _bmad-output/initiative-ozen/prd-ozen/prd-ozen.md]
companions: [_bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md]
after: []
refined: true
risk: high
---

# Embedded Hebrew recognizer fallback

## Description

Adds an embedded Hebrew ASR engine (sherpa-onnx) behind the same `HebrewRecognizer` interface, for the case where the A56's on-device recognizer cannot do Hebrew offline. Required only if PRD OQ-1 (answered by epic-walking-skeleton story 1) says so. See [Architecture Spine](../../arch-spine-ozen/arch-spine-ozen.md) (AD-3, AD-9, AD-10).

## Outcome

The father's lectures and doctor visits work offline on the embedded engine, with meaning kept ≥ 60 % and lag ≤ 5 s (OKR-2, OKR-1 Passable).

## OKRs

| ID | Measure | Baseline | Passable | Good | Excellent | How Measured | Owning Stories |
| --- | --- | --- | --- | --- | --- | --- | --- |
| OKR-1 | Lag: end of Hebrew phrase → start of Russian speech | n/a | ≤ 5 s | ≤ 3 s | ≤ 1.5 s | Session log | S1, S2 |
| OKR-2 | Meaning kept in a 10-min sample | n/a | 60 % | 80 % | 90 % | Tester score | S1, S2 |
| OKR-3 | Minutes of listening with no touch | n/a | 60 min | 90 min | 3 h | Session log | S2 |

## Invariants

- **INV-1 — Works offline:** After Prepare completes, Ozen shall recognize, translate and speak with no network connection.
- **INV-2 — Stays on the phone:** Ozen shall not send audio or text off the device.

## Requirements

- **E04-REQ-01 (OKR-1) — Bake-off lag:** The engine pick shall record each candidate model's lag on the same 10-min Hebrew sample.
- **E04-REQ-02 (OKR-2) — Bake-off meaning:** The engine pick shall record each candidate model's tester meaning score on the same 10-min Hebrew sample.
- **E04-REQ-03 — Pick recorded:** The engine pick shall record the chosen model, its size and its download source in the architecture spine.
- **E04-REQ-04 — Same interface:** WHERE the embedded engine is active, Ozen shall recognize Hebrew through the `HebrewRecognizer` interface.
- **E04-REQ-05 — Model download:** WHEN the user taps Prepare with the embedded engine active, Ozen shall download the embedded model to app-private storage.
- **E04-REQ-06 — No bundling:** The APK shall not contain embedded model files.
- **E04-REQ-07 — Model check:** The check screen shall show the embedded model as a Model pack item with its state.
- **E04-REQ-08 — Corrupt model:** IF the embedded model fails to load, THEN Ozen shall mark the item failed and offer Retry.
- **E04-REQ-09 (OKR-3) — Endurance:** WHILE the embedded engine is active, Ozen shall run a 60-min Session with no touch.
- **E04-REQ-10 — Auto engine:** IF the check screen reports no offline he-IL support, THEN Ozen shall make the embedded engine active.
- **E04-REQ-11 — Manual engine:** The Settings screen shall let the user switch the Recognizer engine between system and embedded.

## Story Coverage Matrix

| Story | Chunky Vertical Slice | Requirements Covered | Binding Invariants | OKRs Moved |
| --- | --- | --- | --- | --- |
| **S1** | Spike: pick the embedded Hebrew model by measurement | E04-REQ-01..03 | INV-1 | OKR-1, OKR-2 |
| **S2** | Lectures and doctor visits run on the embedded engine | E04-REQ-04..11 | INV-1, INV-2 | OKR-1, OKR-2, OKR-3 |

## Done when

- The spike records lag and meaning scores for each candidate, and the chosen model is in the spine.
- In airplane mode, on the embedded engine, a 60-min TV run passes OKR-3 Passable.
- On the embedded engine, the 10-min sample scores ≥ 60 % meaning and ≤ 5 s lag.
- The APK size does not grow by the model size.

## Boundaries

- Non-goal: training or fine-tuning a model; only published models are used.
- Non-goal: bundling a model in the APK.
- Touch point: Hugging Face (ivrit.ai models) — one-time download in Prepare; owner: epic-embedded-recognizer.

## References

- parent — _bmad-output/initiative-ozen/initiative-ozen.md, section Notes (OQ-1)
- prd — _bmad-output/initiative-ozen/prd-ozen/prd-ozen.md, section Epic map (E04)
- architecture — _bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md (AD-3, AD-9, AD-10)

## Notes

- Decision: 2026-12-04 — no epic PRD; personal stakes and the parent PRD and architecture settle the behavior.
- Waits on epic-walking-skeleton because: its story 1 answers PRD OQ-1. If Hebrew works offline on the A56, this epic is dropped or parked.
- Decision: 2026-12-04 — the user chose both: Ozen switches to the embedded engine automatically when the Hebrew check fails, and Settings offers a manual switch.
