---
title: 'A fresh install prepares its models and reports Hebrew support'
type: feature
ticket: '1'
created: '2026-12-04'
status: built
baseline_revision: 'a2ff29c51481de6d11a9dec1420d3bc9e3c38969'
route: full
route_source: auto
risk: high
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context: [_bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md]
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** E01-REQ-01, E01-REQ-02, E01-REQ-03, E01-REQ-04, E01-REQ-05, E01-REQ-06, E01-REQ-07, E01-REQ-08, INV-2

**Problem:** There is no installable app yet. The user cannot learn on the father's A56 whether Hebrew recognition works offline (PRD OQ-1).

**Approach:** Finish the Android project (manifest, Russian resources, Compose shell with a Setup screen), add the CI workflow, and run Prepare through the single `Readiness` registry so the Setup screen shows each item's state and the Hebrew-offline verdict.

## Boundaries & Constraints

**Always:** INV-2 — only `setup` makes network requests (AD-11); package `com.ozen.app`, minSdk 31, Gradle Kotlin DSL; stable committed debug keystore (AD-13); all UI strings Russian.

**Never:** Pipeline Start/translate/speak behaviour (story 2); final layout and font sizes (epic-easy-ui-readme); embedded engine items (epic-embedded-recognizer).

## I/O & Edge-Case Matrix

| ID | Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----|----------|--------------|---------------------------|----------------|
| E01-REQ-04 | Prepare | Items missing, online | Each missing item of the active engine goes missing → downloading → ready | none |
| E01-REQ-05 | State display | Any state | Setup screen lists each item with its state | none |
| E01-REQ-06 | Hebrew check | he-IL installed / only supported / unsupported | "Иврит офлайн: ДА" / "пока нет" / "НЕТ" with reason | none |
| E01-REQ-07 | Download fails | Item throws | Item shows failed with detail; Retry runs Prepare again | failed state, not a crash |
| E01-REQ-08 | Start gate | Any active-engine item not ready | Start disabled | none |
| E01-REQ-03 | Update install | Build N then N+1 | Same signing key | n/a |

</frozen-after-approval>

## Code Map

- `app/src/main/java/com/ozen/app/setup/Readiness.kt` -- registry, `prepare`, `isReady` (written)
- `app/src/main/java/com/ozen/app/setup/PackSources.kt` -- system he-IL, ML Kit, Russian voice sources (written)
- `app/src/main/java/com/ozen/app/OzenApp.kt` -- wiring (written)
- `app/build.gradle.kts`, `debug.keystore` -- signing (written)
- Missing: manifest, `res/`, `MainActivity`, Setup screen, `.github/workflows/build.yml`, Readiness unit test.

## Tasks & Acceptance

**Execution:**
- [ ] `app/src/main/AndroidManifest.xml`, `res/values/strings.xml`, `res/xml/file_paths.xml`, theme -- permissions, service, queries, Russian strings
- [ ] `ui/MainActivity.kt`, `ui/SetupScreen.kt` -- Compose shell; Prepare, item states, verdict, Retry, voice-settings shortcut
- [ ] `.github/workflows/build.yml` -- assembleDebug and upload artifact on push
- [ ] `app/src/test/.../ReadinessTest.kt` -- cover every matrix row against fake sources

**Acceptance Criteria:**
- E01-REQ-01: WHEN a commit is pushed, the CI workflow shall build a debug APK on ubuntu-latest.
- E01-REQ-02: WHEN the CI build succeeds, the CI workflow shall upload the debug APK as an artifact.
- E01-REQ-03: The build shall sign every debug APK with the committed debug keystore.
- E01-REQ-08: WHILE any Model pack item of the active engine is not ready, Ozen shall disable Start.

## Implementation Notes

- compileSdk is 37 although the spine's Stack table says 36: Compose BOM 2026.08.00 requires it. targetSdk stays 36, minSdk 31.
- The native sherpa-onnx runtime is fetched at build time (arm64 only) so the repo holds no binaries.
- Tasks done: manifest/resources, Compose shell and Setup screen, CI workflow, unit tests. Device steps (install, Prepare, Hebrew verdict, OQ-1) remain for the user.

## Plan Change Log

## Review Triage Log

Quick lens, one reviewer, 14 findings, all verified against the code. Verdicts and routes:

| Finding | Verdict | Route | Action |
|---|---|---|---|
| Prepare cancelled with the screen scope, item stuck DOWNLOADING | high | patch | Prepare runs in app scope; cancel resets the item; test added |
| Concurrent Prepare | medium | patch | Mutex (try-lock); test added |
| No Retry; Hebrew verdict missing on some paths | medium | patch | Retry button per failed item; verdict line derived from state |
| System download never fails or times out; destroyed client; no support-check timeout | medium | patch | FAILED after polls, client kept alive, 15 s timeout, API<33 short-circuit |
| Segmented fallback drops results | high | patch | Track whether segment callbacks arrived |
| Stale `lastSpeechEnd` | low | patch | Reset after each segment |
| INV-4: gate decided once; Other not gated | high | patch | Re-evaluated on output change; Other gated; test added |
| Pause mid-speech loses item | medium | patch | Re-queued on cancel; test added |
| Translations leak across Stop/Start | medium | patch | Session id guard; in-flight marked dropped; test added |
| No service onDestroy | medium | patch | Stops the controller |
| Permission denial silent | low | patch | Toast on mic denial (notification denial is the user's choice) |
| isReady unused; readiness not refreshed | low | patch | UI uses isReady; refresh on resume |
| Output flicker pauses session | medium | patch | 1.5 s debounce; tests added |
| TTS can hang; compileSdk deviation | medium / low | patch / note | 60 s timeout; deviation recorded in Implementation Notes |

## Verification

**Commands:**
- `./gradlew :app:testDebugUnitTest :app:assembleDebug` -- expected: BUILD SUCCESSFUL, APK produced

**Manual checks (if no CLI):**
- On the A56: install CI artifact, tap Prepare, read the Hebrew-offline verdict (device step for the user).
