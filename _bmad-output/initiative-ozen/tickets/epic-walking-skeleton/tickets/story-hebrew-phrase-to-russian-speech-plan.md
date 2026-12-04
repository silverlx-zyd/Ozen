---
title: 'A spoken Hebrew phrase comes back as Russian text and speech'
ticket: 2
status: built
baseline_revision: 'a2ff29c51481de6d11a9dec1420d3bc9e3c38969'
route: full
risk: medium
review: quick
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** E01-REQ-09..19; INV-1, INV-2, INV-3, INV-5; OKR-1, OKR-2

Built from the refined story as written; the plan was approved by the user for all stories (2026-12-04).

</frozen-after-approval>

## Implementation Notes

- Built: SessionController (state machine, mic gate, queue), SystemRecognizer, MlKitTranslator, TtsSpeaker, FileSessionLog, ListeningService (foreground, microphone type, Stop action), log export in SetupScreen.
- Automated checks: SessionControllerTest: pipeline, failures (E01-REQ-16), stop, timing log fields (REQ-17/19). `./gradlew :app:testDebugUnitTest :app:assembleDebug` passes.
- Still to do on a device or by a person: Airplane-mode phrase on the A56; 10-phrase lag from the exported log (OKR-1); 10-min TV sample scored by the tester (OKR-2); `adb shell run-as` check for no audio files (INV-3).
- Review: one quick lens over the shared diff since `a2ff29c51481de6d11a9dec1420d3bc9e3c38969` (see story 1.1's Review Triage Log); its findings were fixed in the same pass.
