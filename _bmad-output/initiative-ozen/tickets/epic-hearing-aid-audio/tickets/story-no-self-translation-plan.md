---
title: 'On the phone speaker, Ozen never translates itself'
ticket: 2
status: built
baseline_revision: 'a2ff29c51481de6d11a9dec1420d3bc9e3c38969'
route: full
risk: medium
review: quick
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** E03-REQ-08, E03-REQ-09; INV-4

Built from the refined story as written; the plan was approved by the user for all stories (2026-12-04).

</frozen-after-approval>

## Implementation Notes

- Built: Mic gate in SessionController: recognizer is cancelled from TTS start to TTS end when output is the phone speaker (or other), including when the output moves to the speaker mid-speech; late events while closed are ignored.
- Automated checks: SessionControllerTest: gate closes and reopens, late echo ignored, mid-speech output change. `./gradlew :app:testDebugUnitTest :app:assembleDebug` passes.
- Still to do on a device or by a person: 10-min Hebrew TV run on the phone speaker with zero self-translated Utterances in the log (device).
- Review: one quick lens over the shared diff since `a2ff29c51481de6d11a9dec1420d3bc9e3c38969` (see story 1.1's Review Triage Log); its findings were fixed in the same pass.
