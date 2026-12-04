---
title: 'Russian speech reaches the hearing aids and the screen names them'
ticket: 1
status: built
baseline_revision: 'a2ff29c51481de6d11a9dec1420d3bc9e3c38969'
route: full
risk: medium
review: quick
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** E03-REQ-01..07, 10..12; OKR-1

Built from the refined story as written; the plan was approved by the user for all stories (2026-12-04).

</frozen-after-approval>

## Implementation Notes

- Built: TtsSpeaker uses USAGE_MEDIA/CONTENT_TYPE_SPEECH, no SCO, phone mic only; AndroidOutputMonitor names the Bluetooth device; disconnect (debounced 1.5 s) pauses and raises the Russian continue-or-stop alert; reconnect closes it; device written to the log.
- Automated checks: SessionControllerTest: output change, disconnect alert, continue, reconnect, stop, flicker debounce; classification of devices is a pure function. `./gradlew :app:testDebugUnitTest :app:assembleDebug` passes.
- Still to do on a device or by a person: Pair the Phonak aids and listen; switch Bluetooth off mid-Session (device).
- Review: one quick lens over the shared diff since `a2ff29c51481de6d11a9dec1420d3bc9e3c38969` (see story 1.1's Review Triage Log); its findings were fixed in the same pass.
