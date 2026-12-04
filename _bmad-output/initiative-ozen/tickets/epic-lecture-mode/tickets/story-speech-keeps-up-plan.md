---
title: 'Russian speech keeps up with a fast speaker'
ticket: 2
status: built
baseline_revision: 'a2ff29c51481de6d11a9dec1420d3bc9e3c38969'
route: full
risk: medium
review: quick
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** E02-REQ-08..11; OKR-1

Built from the refined story as written; the plan was approved by the user for all stories (2026-12-04).

</frozen-after-approval>

## Implementation Notes

- Built: Backlog policy in SessionController: rate x1.3 when more than one Translation waits, oldest dropped beyond two waiting, all shown on screen, drops logged with queue length.
- Automated checks: SessionControllerTest.backlogSpeedsUpDropsOldestShowsAllAndLogsDrops. `./gradlew :app:testDebugUnitTest :app:assembleDebug` passes.
- Still to do on a device or by a person: None beyond the fake-recognizer test the story names.
- Review: one quick lens over the shared diff since `a2ff29c51481de6d11a9dec1420d3bc9e3c38969` (see story 1.1's Review Triage Log); its findings were fixed in the same pass.
