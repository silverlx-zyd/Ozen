---
title: 'The father runs a doctor visit without help'
ticket: 1
status: built
baseline_revision: 'a2ff29c51481de6d11a9dec1420d3bc9e3c38969'
route: full
risk: medium
review: quick
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** E05-REQ-01..11

Built from the refined story as written; the plan was approved by the user for all stories (2026-12-04).

</frozen-after-approval>

## Implementation Notes

- Built: MainScreen: Russian >=28sp newest at bottom with auto-scroll, Hebrew >=18sp RTL below, sp sizes follow system font scale, only Start/Stop, Clear, speed slider 0.5-1.5x (kept in DataStore), output device and one Settings button; all strings Russian; disconnect dialog.
- Automated checks: Not unit-tested (Compose UI); build verified. `./gradlew :app:testDebugUnitTest :app:assembleDebug` passes.
- Still to do on a device or by a person: Father's role-play and the real-event verdict (E05-REQ-11) are human steps.
- Review: one quick lens over the shared diff since `a2ff29c51481de6d11a9dec1420d3bc9e3c38969` (see story 1.1's Review Triage Log); its findings were fixed in the same pass.
