---
id: 2
type: story
title: "A Russian README gets a new phone ready"
parent: epic-easy-ui-readme
covers: [E05-REQ-12]
okrs: []
invariants: []
context: [_bmad-output/initiative-ozen/arch-spine-ozen/arch-spine-ozen.md]
after: [1, "3.1"]
refined: false
hitl: true
risk: low
---

# A Russian README gets a new phone ready

## Description

Writes `README.md` in Russian. The user follows it on a phone to check it.

## Requirements

- **E05-REQ-12 — README:** The repository shall hold a README in Russian covering build, first-run setup, pairing the hearing aids, and limitations.

## Invariants & Boundaries

- Must not change: build steps must match the CI workflow from epic-walking-skeleton.

## Verification

| Case / ID | Input / Condition | Expected Observable Output | Check Method |
| --- | --- | --- | --- |
| Build | README build section | Local build and CI-artifact download both described and working | User follows it |
| First run | README setup section | Install APK (unknown sources), Prepare on Wi-Fi, check screen explained | User follows it |
| Pairing | README pairing section | Phonak pairing in Android Bluetooth settings; media audio on; how to confirm output in Ozen | User follows it |
| Limitations | README limitations section | Names: Hebrew offline depends on the phone's recognizer; he→ru quality; one direction only; battery | Review |

Verify: Following only the README, the user installs, prepares and pairs a phone, and the limitations section names offline Hebrew support and he→ru quality.

## References

- parent — _bmad-output/initiative-ozen/tickets/epic-easy-ui-readme/epic-easy-ui-readme.md, section Requirements
- prd — _bmad-output/initiative-ozen/prd-ozen/prd-ozen.md, section Scope and non-goals
