---
title: 'Phrases are not lost around Ozen’s own speech'
ticket: 2
status: built
baseline_revision: '06284f0b469477f9c38c07007cae3e5718e7bf78'
route: full
risk: high
review: none
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** E06-REQ-08, E06-REQ-09, E06-REQ-10, E06-REQ-11, E06-REQ-12, E06-REQ-13, E06-REQ-14, E06-REQ-15; INV-4, INV-5, OKR-1

Context: _bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md.

Built during real-phone testing at the user's request, then ticketed by REPLAN (2026-12-05).

</frozen-after-approval>

## Implementation Notes

- Built: Mute-based mic gate (recognizer keeps running), listen-while-speaking setting (default on), Whisper-tiny veto only for ru/uk/be/bg/sr/mk (it labels real Hebrew de/el/tl), forced endpoint, soft 5 s / hard 9 s cut, silence setting, mic input indicator, language logged per phrase, partial cleared on drop.
- Automated checks: JVM unit tests pass; CI builds the debug APK.
- Still to do on a device or by a person: A56: Russian-veto efficacy on real Russian speech; echo leakage with TTS on the phone speaker; zero self-translation in a 10-min run (INV-4 as amended); Phonak mic route.
