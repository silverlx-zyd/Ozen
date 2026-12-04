---
title: 'Lectures and doctor visits run on the embedded engine'
ticket: 2
status: built
baseline_revision: 'a2ff29c51481de6d11a9dec1420d3bc9e3c38969'
route: full
risk: medium
review: quick
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** E04-REQ-04..11; OKR-3

Built from the refined story as written; the plan was approved by the user for all stories (2026-12-04).

</frozen-after-approval>

## Implementation Notes

- Built: EmbeddedRecognizer (sherpa-onnx streaming Zipformer ivrit.ai, AudioRecord 16 kHz -> Partial/Final) behind HebrewRecognizer; EmbeddedModelSource downloads 4 files (~72 MB) to app-private storage, validates sizes, loads to verify (corrupt -> failed + Retry); native runtime fetched at build time (arm64); auto switch when the Hebrew check fails, manual switch in Settings.
- Automated checks: EngineChoiceTest; APK contains no .onnx files (checked with unzip -l). `./gradlew :app:testDebugUnitTest :app:assembleDebug` passes.
- Still to do on a device or by a person: Not run on a device: model download, load, recognition quality, 60-min run, lag and meaning scores. The first candidate of AD-10 was used without the bake-off in spike 4.1.
- Review: one quick lens over the shared diff since `a2ff29c51481de6d11a9dec1420d3bc9e3c38969` (see story 1.1's Review Triage Log); its findings were fixed in the same pass.
