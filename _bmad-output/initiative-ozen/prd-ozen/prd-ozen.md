---
title: "Ozen — Initiative PRD"
template: prd
label: "Initiative PRD"
version: 1.5.0
status: final
created: "2026-12-04"
updated: "2026-12-04"
sources:
  - "User brief in chat, 2026-12-04 (Ozen: offline Hebrew → Russian live translation into hearing aids)"
---

# Ozen — Initiative PRD

## Table of Contents
- [Problem and users](#problem-and-users)
- [OKRs](#okrs)
- [Scope and non-goals](#scope-and-non-goals)
- [Invariants](#invariants)
- [Shared nouns and seams](#shared-nouns-and-seams)
- [Journeys](#journeys)
- [Capabilities Matrix](#capabilities-matrix)
- [Epic map](#epic-map)
- [Deferred decisions and risks](#deferred-decisions-and-risks)

## Problem and users
Readers: the user (owner/builder), Winston (architecture), Sofia (slicing), and coding agents. Builds on the user's brief of 2026-12-04; no other inputs yet.

**The problem.** The user's father is a Russian speaker who wears Phonak hearing aids and lives in a Hebrew-speaking environment. He cannot follow Hebrew lectures (1+ hours) or doctor visits (short phrases) without help.

**What Ozen is.** A personal Android app (`com.ozen.app`) that listens to Hebrew speech through the phone's microphone, translates it into Russian on the device, and speaks the Russian into his hearing aids. It also shows the Russian text in large type with the Hebrew original smaller, right to left. After a one-time setup with internet, it works fully offline.

**Who it serves.** One user: the father, an older person. He needs a simple UI with few controls. The app is sideloaded as an APK, not published on Play.

**Target hardware.** Samsung Galaxy A56 (SM-A566B/DS, 8 GB RAM, Android 15+). Phonak Audéo Sphere Infinio I90 (possibly Lumity L90), which stream over Bluetooth Classic (A2DP/HFP) and look like a normal Bluetooth headset to the phone.

## OKRs
Who judges: wave 1 — the user, as tester, in real Hebrew-speech situations (TV, public places where people speak Hebrew). Wave 2 — feedback from the father after real use.

**Objective 1 — Father follows Hebrew speech in Russian, offline, through his hearing aids.** Bands agreed with the user 2026-12-04.

| ID | Measure | Today | Passable | Good | Excellent | How measured, when | Epics |
|---|---|---|---|---|---|---|---|
| **OKR-1 — Lag** | Time from end of a Hebrew phrase to start of Russian speech | n/a | ≤ 5 s | ≤ 3 s | ≤ 1.5 s | In-app timing log, read after each wave-1 test session | E01, E02 |
| **OKR-2 — Meaning kept** | Share of translated sentences the tester judges "meaning understood" in a 10-min sample | n/a | 60 % | 80 % | 90 % | Tester scores a 10-min TV sample per test session | E01, E04 |
| **OKR-3 — Hands-free endurance** | Minutes of continuous listening with no touch | n/a | 60 min | 90 min | 3 h | Wave-1 test run; session log | E02 |
| **OKR-4 — Father uses it** | Real events (lecture, doctor) where the father used Ozen and would use it again | 0 | 1 event | Regular use (weekly) | He chooses Ozen over a human interpreter | Wave-2 conversation with the father | all |

Counter-metrics:
- Self-translation: the app translates its own TTS output — target 0 occurrences; keeps OKR-3 honest.
- Battery drain per hour of listening — keeps OKR-3 honest; threshold set later (OQ-2).

## Scope and non-goals
In now (from the brief):
- Continuous Hebrew recognition from the phone mic, with partial results shown.
- On-device Hebrew → Russian translation.
- Offline Russian TTS, played as media audio so it reaches the hearing aids.
- Large Russian text; smaller Hebrew original (right to left).
- Controls: Start/Stop, Clear, speech speed, one-time "Prepare" (model download).
- Shows the current output device (hearing aids or phone speaker).
- Pauses the mic while TTS plays through the phone speaker, so the app does not translate itself.
- Keeps the screen on while running.
- Deliverables: Android Studio project (Gradle Kotlin DSL), GitHub Actions workflow building a debug APK artifact, README in Russian.

Later (with what would bring it in):
- Russian → Hebrew (the father answers the doctor) — brought in if wave-2 feedback shows he needs to reply on his own.

Never:
- Publishing on Google Play; the app is sideloaded for one user.

## Invariants
- **INV-1 — Works offline:** After Prepare completes, Ozen shall recognize, translate and speak with no network connection.
- **INV-2 — Stays on the phone:** Ozen shall not send audio or text off the device.
- **INV-3 — No recordings kept:** Ozen shall not save captured audio to storage.
- **INV-4 — No self-translation:** IF TTS plays through the phone speaker, THEN Ozen shall stop microphone capture until TTS ends.
- **INV-5 — Failures are visible:** IF recognition, translation or TTS fails, THEN Ozen shall show the failure in Russian on screen.

## Shared nouns and seams
| Noun | What it is | Major states | Record held by |
|---|---|---|---|
| **Session** | One run between Start and Stop | idle, listening, speaking, paused, stopped | App memory |
| **Utterance** | One recognized Hebrew phrase | partial, final | App memory |
| **Translation** | Russian text for one final utterance | pending, done, failed | App memory |
| **Model pack** | Everything Prepare downloads (recognizer language, ML Kit he→ru, Russian TTS voice) | missing, downloading, ready, failed | Android / ML Kit / TTS engine; status in app |
| **Recognizer engine** | The Hebrew ASR behind one interface | system (on-device SpeechRecognizer), embedded (whisper.cpp / sherpa-onnx) | App settings |
| **Output device** | Where Russian speech plays | hearing aids (Bluetooth), phone speaker, other | Android audio routing |
| **Speech rate** | TTS speed set by the user | value | App settings |

```mermaid
stateDiagram-v2
  [*] --> idle
  idle --> listening: Start
  listening --> speaking: final utterance translated
  speaking --> listening: TTS done
  listening --> paused: TTS on phone speaker (INV-4)
  paused --> listening: TTS done
  listening --> stopped: Stop
  speaking --> stopped: Stop
  stopped --> idle: Clear
```

Seams:

| Outside system | What crosses | Owner of the other side |
|---|---|---|
| Android on-device SpeechRecognizer (Google / Samsung) | Mic audio in, Hebrew text out; language pack download | Google / Samsung |
| ML Kit on-device Translation | Hebrew text in, Russian text out; one-time model download | Google |
| Android TextToSpeech (offline Russian voice) | Russian text in, audio out as USAGE_MEDIA | TTS engine vendor |
| Android audio routing + Bluetooth Classic (A2DP/HFP) | Media audio to the Phonak hearing aids | Android / Phonak |
| GitHub Actions | Source in, debug APK artifact out | GitHub |

```mermaid
flowchart LR
  Mic[Phone mic] --> ASR[Recognizer engine]
  ASR -->|Hebrew text| MT[ML Kit Translation]
  MT -->|Russian text| TTS[TextToSpeech]
  TTS -->|USAGE_MEDIA| BT[Bluetooth A2DP]
  BT --> HA[Phonak hearing aids]
  TTS -.->|no BT| SPK[Phone speaker]
  ASR --> UI[Screen: Hebrew small, RTL]
  MT --> UI2[Screen: Russian large]
```

## Journeys
- **UJ-1 — First setup (the user, with internet):** installs the APK → taps Prepare; Model pack downloads (E01) → the check screen reports whether Hebrew works offline (E01) → pairs the hearing aids; the app shows them as output (E03).
- **UJ-2 — Lecture (the father):** taps Start once → listens 1+ hours with no touch, screen on (E02) → reads large Russian text and hears Russian in his hearing aids (E01, E03, E05) → taps Stop.
- **UJ-3 — Doctor visit (the father):** taps Start → the doctor speaks short phrases; each comes back as Russian text and speech (E01, E03) → Clear between topics (E05) → Stop.

## Capabilities Matrix
| ID | Capability | Owning Epics | OKRs Moved |
|---|---|---|---|
| CAP-1 | **Hebrew recognition** — offline, continuous, with partials | E01, E02, E04 | OKR-2, OKR-3 |
| CAP-2 | **He→Ru translation** on device | E01 | OKR-2 |
| CAP-3 | **Russian speech to the hearing aids** | E01, E03 | OKR-1 |
| CAP-4 | **Offline readiness** — Prepare and the Hebrew-support check | E01 | OKR-4 |
| CAP-5 | **Easy display and controls** for an older user | E05 | OKR-4 |
| CAP-6 | **Build and docs** — CI-built APK, Russian README | E01, E05 | — |

## Epic map
Agreed with the user 2026-12-04.

### E01: Walking skeleton — hear, translate, speak
Owns CAP-1 (system engine), CAP-2, CAP-3 (basic), CAP-4, CAP-6 (CI). Delivers the project, a CI-built APK, Prepare, a Hebrew-support check screen, and one end-to-end path: Hebrew speech → Russian text → Russian speech. Done when one spoken Hebrew phrase plays back as Russian speech offline, and the check screen states whether the on-device recognizer supports Hebrew offline. Moves OKR-1, OKR-2. Needs nothing.

**First epic.** Its check result on the father's phone decides whether E04 becomes required (OQ-1).

Saved for this epic:
- Kotlin, minSdk 31, Gradle Kotlin DSL; GitHub Actions on ubuntu-latest uploads a debug APK artifact.
- Recognizer: Android on-device SpeechRecognizer (he-IL); checkRecognitionSupport and triggerModelDownload on API 33+; recognizer behind a swappable interface.
- Translation: Google ML Kit on-device translation (HEBREW → RUSSIAN).
- TTS: Android TextToSpeech, offline Russian voice, AudioAttributes USAGE_MEDIA.

### E02: Lecture mode — continuous listening
Owns CAP-1 (continuous). Listens 1+ hours with no touch, shows partial results, keeps the screen on. Done when a 60-min TV run completes with no touch. Moves OKR-3. Needs E01.

### E03: Hearing-aid audio routing
Owns CAP-3. Shows the current Output device; pauses the mic while TTS plays on the phone speaker (INV-4). Done when Russian speech plays in the paired hearing aids and the screen names them. Moves OKR-1. Needs E01.

### E04: Embedded Hebrew recognizer fallback
Owns CAP-1 (embedded engine). Swaps in an embedded ASR model behind the same Recognizer engine interface. Done when UJ-2 and UJ-3 work offline with the embedded engine. Moves OKR-2, OKR-3. Needs E01; required only if OQ-1 says so.

Saved for this epic:
- Candidates: whisper.cpp or sherpa-onnx, e.g. a Hebrew model from ivrit.ai.

### E05: Easy UI for an older user and Russian README
Owns CAP-5, CAP-6 (README). Large Russian text, smaller right-to-left Hebrew, speech-speed control, Clear; README in Russian (build, first-run setup, pairing the hearing aids, limitations). Done when the father can run UJ-3 without help. Moves OKR-4. Needs E01; README also needs E03.

## Deferred decisions and risks
| ID | Decision or question | Settled by | Needed when |
|---|---|---|---|
| **OQ-1 — Is E04 required?** | Does the on-device recognizer support Hebrew offline on the father's A56? | **Answered 2026-12-04 by the user from the check screen: NO. E04 is required.** | End of E01 |
| **OQ-2 — Battery limit** | Max battery drain per hour of listening | The user, after the first 60-min test | During E02 |
| **OQ-3 — Bluetooth profile** | A2DP media vs HFP for the Phonak aids; latency and mic side-effects | Winston (architecture), then E03 | Before E03 |

Risks to the whole:
- ML Kit may translate he→ru through English, losing meaning — watched by OKR-2 from E01 onward.
- Embedded ASR model size (≈100–500 MB) and CPU load may hurt battery and lag — Winston weighs it in the architecture.

Risk noted in the brief: Samsung's built-in recognizer may not support Hebrew offline (see E04).

Research 2026-12-04: no public source confirms he-IL in Android's on-device recognizer language list; one secondary source reports that on Android 15 and earlier the on-device recognizer can fail with ERROR_NETWORK when offline. Hebrew offline support on the A56 stays unconfirmed until tested on the device.
