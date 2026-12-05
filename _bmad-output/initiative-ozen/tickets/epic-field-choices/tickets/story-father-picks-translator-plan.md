---
title: 'The translator can be chosen and its state is always visible'
ticket: 1
status: built
baseline_revision: '06284f0b469477f9c38c07007cae3e5718e7bf78'
route: full
risk: high
review: none
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Traces:** E06-REQ-01, E06-REQ-02, E06-REQ-03, E06-REQ-04, E06-REQ-05, E06-REQ-06, E06-REQ-07; INV-1, INV-2, INV-5, OKR-2

Context: _bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md.

Built during real-phone testing at the user's request, then ticketed by REPLAN (2026-12-05).

</frozen-after-approval>

## Implementation Notes

- Built: NLLB-200 600M int8 on ONNX Runtime (AAR renamed libortjava_rt0.so beside sherpa runtime), patched decoder hosted on R2 (tools/fast_nllb_decoder.py, nllb-model.yml), SwitchingTranslator, NllbSource, Settings radios, 45 s timeout, model state lines, log fields translator/error. PC: 0.3-0.5 s/phrase.
- Automated checks: JVM unit tests pass; CI builds the debug APK.
- Still to do on a device or by a person: A56: NLLB load and per-phrase lag, memory pressure, side-by-side ML Kit vs NLLB on the same phrases from the exported log (translator field).
