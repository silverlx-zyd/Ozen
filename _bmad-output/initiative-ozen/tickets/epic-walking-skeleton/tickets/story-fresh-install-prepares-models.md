---
id: 1
type: story
title: "A fresh install prepares its models and reports Hebrew support"
parent: epic-walking-skeleton
covers: [E01-REQ-01, E01-REQ-02, E01-REQ-03, E01-REQ-04, E01-REQ-05, E01-REQ-06, E01-REQ-07, E01-REQ-08]
okrs: []
invariants: [INV-2]
context: [_bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md]
after: []
refined: false
hitl: true
risk: high
---

# A fresh install prepares its models and reports Hebrew support

## Description

Creates the Android project and CI, then the Prepare flow and check screen, so the first install on the father's A56 answers whether Hebrew works offline (PRD OQ-1). The user installs the APK and reads the check on the phone.

## Requirements

- **E01-REQ-01 — CI build:** WHEN a commit is pushed, the CI workflow shall build a debug APK on ubuntu-latest.
- **E01-REQ-02 — CI artifact:** WHEN the CI build succeeds, the CI workflow shall upload the debug APK as an artifact.
- **E01-REQ-03 — Stable signing:** The build shall sign every debug APK with the committed debug keystore.
- **E01-REQ-04 — Prepare:** WHEN the user taps Prepare, Ozen shall download every missing Model pack item for the active Recognizer engine.
- **E01-REQ-05 — Item states:** The check screen shall show each Model pack item's state: missing, downloading, ready or failed.
- **E01-REQ-06 — Hebrew check:** The check screen shall state whether the on-device recognizer supports he-IL offline.
- **E01-REQ-07 — Prepare failure:** IF a Model pack item fails to download, THEN Ozen shall show that item as failed with a Retry action.
- **E01-REQ-08 — Start gate:** WHILE any Model pack item of the active Recognizer engine is not ready, Ozen shall disable Start.

## Invariants & Boundaries

- Binding invariants: `INV-2` (Stays on the phone) — Prepare is the only network user (AD-11).
- Must not change: package `com.ozen.app`, minSdk 31, Gradle Kotlin DSL.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| E01-REQ-01/02 | Push to the branch | Workflow green; `app-debug.apk` artifact present | GitHub Actions run |
| E01-REQ-03 | Install build N, then build N+1 | N+1 installs as an update; downloaded models remain | Manual on device |
| E01-REQ-04/05 | Fresh install, Wi-Fi on, tap Prepare | Items go missing → downloading → ready | Manual on device |
| E01-REQ-06 | Check screen after Prepare | Shows "Hebrew offline: yes" or "no" with the recognizer's reason | Manual on A56 |
| E01-REQ-07 | Wi-Fi off during Prepare | Item shows failed + Retry; Retry with Wi-Fi succeeds | Manual on device |
| E01-REQ-08 | Any item not ready | Start disabled | Manual / UI test |

Verify: On the father's A56 the user installs the CI artifact, taps Prepare, sees every item ready, and records the Hebrew-offline answer in the initiative's OQ-1.

## References

- parent — _bmad-output/initiative-ozen/tickets/epic-walking-skeleton/epic-walking-skeleton.md, section Requirements
- architecture — _bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md (AD-1, AD-9, AD-11, AD-13; Stack)

## Notes

- Model pack items here: system recognizer he-IL (checkRecognitionSupport / triggerModelDownload on API 33+), ML Kit he→ru, Russian TTS voice.
- High risk: the Hebrew answer decides whether epic-embedded-recognizer is required. Extra check: repeat the Hebrew check with airplane mode on.
