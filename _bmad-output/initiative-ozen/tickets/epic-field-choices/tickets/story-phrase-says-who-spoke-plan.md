---
title: 'Each phrase says who spoke'
ticket: 3
status: built
baseline_revision: '06284f0b469477f9c38c07007cae3e5718e7bf78'
route: full
risk: medium
review: none
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** E06-REQ-16, E06-REQ-17, E06-REQ-18; INV-1, INV-2, INV-3

Context: _bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md.

Built during real-phone testing at the user's request, then ticketed by REPLAN (2026-12-05).

</frozen-after-approval>

## Implementation Notes

- Built: WeSpeaker ResNet34 voice-print model (≈27 MB, Prepare), SpeakerTracker cosine clustering (threshold 0.5, max 6 voices, memory only), label and colour on the screen, speaker in the log, SpeakerTrackerTest.
- Automated checks: JVM unit tests pass; CI builds the debug APK.
- Still to do on a device or by a person: Threshold 0.5 is unverified on real voices: check merged or split speakers with two or more people; phrases under 1 s get no label.
