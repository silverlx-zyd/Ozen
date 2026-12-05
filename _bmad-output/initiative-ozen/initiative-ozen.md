---
type: initiative
title: "Ozen — father follows Hebrew speech in Russian, offline, through his hearing aids"
okrs: [OKR-1, OKR-2, OKR-3, OKR-4]
sources: [_bmad-output/initiative-ozen/prd-ozen/prd-ozen.md]
companions: [_bmad-output/initiative-ozen/prd-ozen/prd-ozen.md, _bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md]
after: []
risk: high
---

# Ozen — father follows Hebrew speech in Russian, offline, through his hearing aids

## Description

A personal Android app (`com.ozen.app`) that turns Hebrew speech from the phone mic into Russian text and Russian speech in the father's Phonak hearing aids, fully offline after a one-time Prepare. See the [Initiative PRD](prd-ozen/prd-ozen.md) and [Architecture Spine](arch-spine-ozen/arch-spine-ozen.md).

## Outcome

The father follows Hebrew lectures and doctor visits in Russian, with Russian speech starting within 3 s of each Hebrew phrase (OKR-1 Good).

## OKRs

| ID | Measure | Baseline | Passable | Good | Excellent | How Measured | Owning Children |
| --- | --- | --- | --- | --- | --- | --- | --- |
| OKR-1 | Lag: end of Hebrew phrase → start of Russian speech | n/a | ≤ 5 s | ≤ 3 s | ≤ 1.5 s | In-app session log, read after each wave-1 test | E01, E02 |
| OKR-2 | Meaning kept: share of sentences judged understood in a 10-min sample | n/a | 60 % | 80 % | 90 % | Tester scores a 10-min TV sample per test session | E01, E04 |
| OKR-3 | Hands-free endurance: minutes of listening with no touch | n/a | 60 min | 90 min | 3 h | Wave-1 test run; session log | E02 |
| OKR-4 | Father uses it at real events and would use it again | 0 | 1 event | Weekly use | Prefers it to a human interpreter | Wave-2 conversation with the father | E05 (all) |

## Capabilities

| ID | Capability / Workstream | Owning Children | OKRs Moved |
| --- | --- | --- | --- |
| CAP-1 | Hebrew recognition — offline, continuous, with partials | E01, E02, E04, E06 | OKR-2, OKR-3 |
| CAP-2 | He→Ru translation on device (ML Kit or NLLB) | E01, E06 | OKR-2 |
| CAP-3 | Russian speech to the hearing aids | E01, E03 | OKR-1 |
| CAP-4 | Offline readiness — Prepare and the Hebrew-support check | E01 | OKR-4 |
| CAP-5 | Easy display and controls for an older user | E05 | OKR-4 |
| CAP-6 | Build and docs — CI-built APK, Russian README | E01, E05 | — |
| CAP-7 | Who is speaking — per-session speaker labels (pending PRD) | E06 | — |

## Invariants

- **INV-1 — Works offline:** After Prepare completes, Ozen shall recognize, translate and speak with no network connection.
- **INV-2 — Stays on the phone:** Ozen shall not send audio or text off the device.
- **INV-3 — No recordings kept:** Ozen shall not save captured audio to storage.
- **INV-4 — No self-translation (amended 2026-12-05):** IF TTS plays through the phone speaker, THEN Ozen shall stop microphone capture until TTS ends, unless listen-while-speaking is on with the own engine, whose language check vetoes Russian.
- **INV-5 — Failures are visible:** IF recognition, translation or TTS fails, THEN Ozen shall show the failure in Russian on screen.

## Done when

- A wave-1 test session meets OKR-1, OKR-2 and OKR-3 at Passable or better, read from the session log and tester score.
- With airplane mode on, a full lecture-style run recognizes, translates and speaks (INV-1).
- Russian speech plays in the paired hearing aids and the screen names them as output.
- The father uses Ozen at one real lecture or doctor visit (OKR-4 Passable).
- CI produces a debug APK artifact, and the Russian README covers build, first-run setup, pairing and limitations.

## Boundaries

- Non-goal: Russian → Hebrew translation (later; brought in if wave-2 feedback shows the father needs to reply on his own).
- Non-goal: publishing on Google Play.
- Touch point: Android on-device SpeechRecognizer — recognition engine; owner: E01/E02.
- Touch point: ML Kit on-device Translation — he→ru models; owner: E01.
- Touch point: NLLB-200 distilled 600M (CC-BY-NC 4.0, personal use), ONNX Runtime, WeSpeaker voice-print model — consumed; owner: E06.
- Touch point: Android TextToSpeech, offline Russian voice — speech output; owner: E01/E03.
- Touch point: Bluetooth Classic (A2DP) to Phonak hearing aids — audio route; owner: E03.

## References

- prd — _bmad-output/initiative-ozen/prd-ozen/prd-ozen.md, section Capabilities Matrix
- architecture — _bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md, section Invariants and decisions

## Notes

- Open question: Is E04 required? Does the A56's on-device recognizer support Hebrew offline? Owner: the user, from the E01 check screen (PRD OQ-1).
- Open question: Battery drain limit per hour of listening. Owner: the user, after the first 60-min test (PRD OQ-2).
- Decision: 2026-12-05 — REPLAN (user chose the contained path): features built during real-phone testing (NLLB translator, listen-while-speaking and language veto, silence setting, microphone indicator, phrase cutting, speaker labels, translation timeout/state lines, extra log fields) are ticketed as epic-field-choices (E06, three built stories). INV-4 amended above; CAP-7 added pending the PRD.
- Source conflict: prd-ozen and arch-spine-ozen (AD-3 event shape, AD-8 mic gate, AD-9 readiness filters, AD-10 extra models, AD-12 log fields, no AD for translator engines or the two ONNX runtimes) lag the code. Owners: John (INV-4 wording, CAP-2 choice, CAP-7), Winston (spine updates). Briefs given by Sofia 2026-12-05.
