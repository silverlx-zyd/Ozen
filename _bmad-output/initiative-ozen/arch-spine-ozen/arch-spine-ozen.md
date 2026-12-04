---
title: "Ozen — Architecture Spine"
template: arch-spine
label: "Architecture Spine"
version: 1.0.0
status: final
created: "2026-12-04"
updated: "2026-12-04"
sources:
  - "../prd-ozen/prd-ozen.md"
  - "Web checks 2026-12-04: AGP, Kotlin, Compose BOM, ML Kit release notes; SpeechRecognizer segmented session; Hebrew ASR models (ivrit.ai)"
---

# Ozen — Architecture Spine

## Table of Contents
- [Context and inherited invariants](#context-and-inherited-invariants)
- [Coupling radar](#coupling-radar)
- [Design paradigm and boundaries](#design-paradigm-and-boundaries)
- [AI and probabilistic boundaries](#ai-and-probabilistic-boundaries)
- [Invariants and decisions](#invariants-and-decisions)
- [Consistency conventions](#consistency-conventions)
- [Stack](#stack)
- [Structural seed and operations](#structural-seed-and-operations)
- [Contract index](#contract-index)
- [Capability map](#capability-map)
- [Explicitly deferred decisions](#explicitly-deferred-decisions)
- [Open questions](#open-questions)

## Context and inherited invariants
Greenfield. Builds on the [Initiative PRD](../prd-ozen/prd-ozen.md).

- OKRs: **Lag (OKR-1)** Passable ≤ 5 s / Good ≤ 3 s; **Meaning kept (OKR-2)** 60 % / 80 %; **Hands-free endurance (OKR-3)** 60 / 90 min; **Father uses it (OKR-4)**.
- Invariants: **Works offline (INV-1)**, **Stays on the phone (INV-2)**, **No recordings kept (INV-3)**, **No self-translation (INV-4)**, **Failures are visible (INV-5)**.
- Shared nouns: Session, Utterance, Translation, Model pack, Recognizer engine, Output device, Speech rate.
- Personal app, one user, one phone (Galaxy A56, Android 15+, 8 GB RAM). Sideloaded debug APK.

## Coupling radar
Cross-cutting signals from the PRD's saved notes:
- **Recognizer engine swap** (E01 system, E04 embedded) → one interface, one event stream (AD-3).
- **Session state** moved by E01 (pipeline), E02 (continuous), E03 (mic gate) → one state machine owner (AD-5).
- **Model pack readiness** touched by E01 (recognizer, ML Kit, TTS) and E04 (embedded model) → one readiness registry (AD-9).
- **Audio routing** touched by E01 (TTS attributes) and E03 (device display, mic gate) → one audio rule (AD-7, AD-8).
- **Timing log** needed by OKR-1 and OKR-3 across E01/E02 → one local log format (AD-12).

## Design paradigm and boundaries
Single-module Android app, single Activity, Jetpack Compose UI, unidirectional data flow. A foreground service owns the speech pipeline; the UI only observes state and sends commands.

```mermaid
flowchart TD
  UI[ui: Compose screen + ViewModel] -->|commands| SVC[session: ListeningService + SessionController]
  SVC -->|StateFlow SessionState| UI
  SVC --> ASR[asr: HebrewRecognizer]
  SVC --> MT[translate: Translator]
  SVC --> TTS[speech: Speaker]
  SVC --> AUD[audio: OutputMonitor]
  SVC --> LOG[log: SessionLog]
  SETUP[setup: Readiness / Prepare] --> ASR
  SETUP --> MT
  SETUP --> TTS
  UI --> SETUP
  ASR -.impl.-> SYS[SystemRecognizer]
  ASR -.impl.-> EMB[EmbeddedRecognizer]
```

Dependencies point inward to `session`; `asr`, `translate`, `speech`, `audio` know nothing of each other or of the UI. No auth, no tenancy, no backend.

## AI and probabilistic boundaries
ASR and MT are probabilistic. Deterministic code (SessionController) owns all state changes, the mic gate (INV-4), and error display (INV-5).
- Low-confidence or empty ASR results are dropped, not translated.
- IF translation fails, THEN the UI shows the Hebrew text with a Russian failure note (INV-5); the session continues.
- Quality gate: OKR-2 is scored by the tester on a 10-min TV sample per test session; E04 engine choice uses the same sample.
- No LLM, no cloud model, no spend.

## Invariants and decisions

### AD-1 — Single module, package-per-boundary
- **Binds:** all
- **Prevents:** premature multi-module Gradle setup; circular dependencies between pipeline parts.
- **Rule:** One `:app` module, packages `ui`, `session`, `asr`, `translate`, `speech`, `audio`, `setup`, `log`. Only `session` and `setup` depend on the engine packages.

### AD-2 — Pipeline lives in a foreground service
- **Binds:** E01, E02, E03
- **Prevents:** mic capture stopping when the screen turns off or the app leaves the foreground (Android 14+ background mic limits), breaking OKR-3.
- **Rule:** `ListeningService` is a foreground service with type `microphone` and an ongoing notification with a Stop action. The Activity keeps the screen on (`FLAG_KEEP_SCREEN_ON`) while a Session is active. Listening continues with the screen locked or the app in the background (user decision 2026-12-04).

### AD-3 — One recognizer interface
- **Binds:** E01, E02, E04
- **Prevents:** E04 rewriting the pipeline to add an embedded engine.
- **Rule:** `interface HebrewRecognizer { fun start(): Flow<RecognitionEvent>; fun stop() }` with `RecognitionEvent = Partial(text) | Final(text, endedAtMs) | Error(code, recoverable)`. The engine is chosen by `RecognizerEngine` in settings.

### AD-4 — Continuous listening on the system engine
- **Binds:** E01, E02
- **Prevents:** word loss and battery churn from naive stop/restart loops.
- **Rule:** `SystemRecognizer` uses `SpeechRecognizer.createOnDeviceSpeechRecognizer` with `he-IL`. WHERE `EXTRA_SEGMENTED_SESSION` is supported (API 33+), it uses one segmented session and maps `onSegmentResults` to `Final`. Otherwise it restarts immediately on end-of-speech and on recoverable errors.
- **Why:** segmented sessions avoid gaps between utterances; support depends on the recognizer service, so E02 verifies it on the A56.

### AD-5 — One state machine owns the Session
- **Binds:** all
- **Prevents:** E02 and E03 changing Session state in conflicting ways.
- **Rule:** `SessionController` alone changes `SessionState` (idle, listening, speaking, paused, stopped), following the PRD state diagram. Engines report events; they never change state.

### AD-6 — Speech backlog policy
- **Binds:** E01, E02
- **Prevents:** lag growing without bound in lectures, breaking OKR-1.
- **Rule:** `SessionController` keeps a Speech queue of untranslated-to-audio Translations. IF the queue holds more than 1 waiting item, THEN `Speaker` raises the TTS rate up to 1.3× the user's Speech rate. IF the queue still holds more than 2 waiting items, THEN `SessionController` drops the oldest unspoken items and speaks the newest. The screen shows every Translation, spoken or not.
- **Why:** chosen by the user 2026-12-04 over "always newest" and "speak everything"; keeps OKR-1 within bounds in lectures.

### AD-7 — Media audio out, phone mic in
- **Binds:** E01, E03
- **Prevents:** Android switching the hearing aids to call mode (HFP/SCO), which lowers audio quality and moves the mic to the hearing aids.
- **Rule:** `Speaker` uses `TextToSpeech` with `AudioAttributes` `USAGE_MEDIA` + `CONTENT_TYPE_SPEECH`. Ozen never starts Bluetooth SCO and never calls `setCommunicationDevice`. Input stays on the phone's built-in mic.
- **Why:** settles the PRD's Bluetooth profile question (OQ-3) as A2DP; E03 confirms on the real hearing aids.

### AD-8 — Output detection and mic gate
- **Binds:** E03
- **Prevents:** the app translating its own voice (INV-4).
- **Rule:** `OutputMonitor` watches `AudioManager` output devices through `AudioDeviceCallback` and exposes `OutputDevice` (bluetooth with device name, speaker, wired, other). WHILE `OutputDevice` is speaker, `SessionController` stops the recognizer from TTS start until TTS end.

### AD-9 — One readiness registry for Prepare
- **Binds:** E01, E04
- **Prevents:** each epic inventing its own download and "ready" checks.
- **Rule:** `Readiness` holds one `ModelPackItem` per dependency: system recognizer he-IL (`checkRecognitionSupport` / `triggerModelDownload`, API 33+), ML Kit he→ru models, Russian TTS voice (offline), and later the embedded model. Prepare runs all items; the check screen shows each item's state. Start is enabled only when the active engine's items are ready.

### AD-10 — Embedded engine candidates
- **Binds:** E04
- **Prevents:** bloating the APK; picking an engine without measurement.
- **Rule:** The embedded engine runs on sherpa-onnx. First candidate: a streaming Zipformer Hebrew model (ivrit.ai `zipformer2-66m-streaming-he`). Second: a small ivrit.ai Whisper model with VAD. Prepare downloads model files to app-private storage; the APK does not bundle them. E04 picks by the OKR-1 and OKR-2 sample.

### AD-11 — Network only in Prepare
- **Binds:** all
- **Prevents:** silent cloud fallback that breaks INV-1 and INV-2.
- **Rule:** Only `setup` makes network requests. The system recognizer is always created with `createOnDeviceSpeechRecognizer`, never the default (cloud-capable) recognizer. Ozen writes no audio to storage (INV-3).

### AD-12 — Local session log
- **Binds:** E01, E02, E03
- **Prevents:** OKR-1 and OKR-3 having no measurement.
- **Rule:** `SessionLog` appends one JSON line per Utterance to an app-private file: speech end, final, translated, TTS start, TTS end, output device. Logs keep text, never audio. The user exports the log manually (share sheet).

### AD-13 — Stable debug signing in CI
- **Binds:** E01
- **Prevents:** each CI build having a different debug key, forcing uninstall (and losing downloaded models) before every update.
- **Rule:** A dedicated debug keystore is committed to the repo and used for the `debug` build type locally and in CI.
- **Why:** it is a debug key for a personal sideloaded app; it protects nothing secret.

## Consistency conventions
| Concern | Convention |
|---|---|
| Package | `com.ozen.app.<boundary>` per AD-1 |
| Async | Kotlin coroutines; engine outputs are `Flow`; UI state is one `StateFlow<SessionState>` |
| Errors | Engines emit `Error(code, recoverable)`; only `SessionController` decides retry vs. stop; UI shows Russian text (INV-5) |
| UI strings | Russian, in `res/values/strings.xml`; Hebrew text rendered with RTL direction |
| Settings | Jetpack DataStore (Speech rate, Recognizer engine) |
| Logging | `SessionLog` for metrics; Logcat tags `Ozen/<boundary>` for debugging; no audio or Hebrew text in Logcat in release builds |
| Tests | JVM unit tests for `SessionController` with fake engines; device checks recorded in the story |

## Stack
| Name | Version |
|---|---|
| Kotlin | 2.4.x (latest 2.4 patch; 2.5.0 shipped 2026-12-02, too new) |
| Android Gradle Plugin | 9.2.x (Gradle 9.4.1+; built-in Kotlin support) |
| JDK (build) | 17 |
| compileSdk / targetSdk | 36 / 36 |
| minSdk | 31 |
| Jetpack Compose BOM | 2026.08.00 |
| ML Kit Translation (`com.google.mlkit:translate`) | 17.0.3 |
| sherpa-onnx (E04 only) | latest Android AAR at E04 start |
| CI | GitHub Actions, `ubuntu-latest`, `assembleDebug`, artifact upload |

Exact patch versions are pinned in `gradle/libs.versions.toml` during E01 after a build passes.

## Structural seed and operations
- **Environments:** one — the father's phone. Builds: debug only, from CI artifact or local Android Studio.
- **Operational envelope:** offline after Prepare; storage ≈ ML Kit models (~30 MB/language) + system language pack + optional embedded model (~100–500 MB).
- **Pre-ship gates:** E01 check screen on the A56; 60-min TV run for OKR-3; tester scoring for OKR-2.
- **Cost:** none (no metered services).

```text
app/src/main/java/com/ozen/app/
  ui/  session/  asr/  translate/  speech/  audio/  setup/  log/
.github/workflows/build.yml
gradle/libs.versions.toml
README.md   (Russian)
```

```mermaid
erDiagram
  SESSION ||--o{ UTTERANCE : contains
  UTTERANCE ||--o| TRANSLATION : produces
  SESSION }o--|| OUTPUT_DEVICE : "plays to"
  SESSION }o--|| RECOGNIZER_ENGINE : uses
  MODEL_PACK ||--o{ RECOGNIZER_ENGINE : enables
```

## Contract index
| Contract | Status | Owning epic | Canonical path |
|---|---|---|---|
| `HebrewRecognizer` + `RecognitionEvent` | Fixed here (AD-3) | E01 | `app/.../asr/HebrewRecognizer.kt` |
| `SessionState` | Fixed here (AD-5) | E01 | `app/.../session/SessionState.kt` |
| `ModelPackItem` / `Readiness` | Fixed here (AD-9) | E01 | `app/.../setup/Readiness.kt` |
| `OutputDevice` | Fixed here (AD-8) | E03 | `app/.../audio/OutputMonitor.kt` |
| Session log line | Fixed here (AD-12) | E01 | `app/.../log/SessionLog.kt` |

## Capability map
| Epic | Location | Governing decisions |
|---|---|---|
| E01 Walking skeleton | all packages (thin), CI workflow | AD-1, AD-2, AD-3, AD-5, AD-7, AD-9, AD-11, AD-12, AD-13 |
| E02 Lecture mode | `asr`, `session` | AD-2, AD-4, AD-5, AD-6 |
| E03 Hearing-aid audio | `audio`, `speech`, `session` | AD-7, AD-8 |
| E04 Embedded recognizer | `asr/embedded`, `setup` | AD-3, AD-9, AD-10 |
| E05 Easy UI + README | `ui`, `README.md` | conventions |

## Explicitly deferred decisions
| Deferred | Owner | Revisit when |
|---|---|---|
| Exact screen layout, font sizes, controls | E05 | E05 inception |
| Embedded model final pick and export path | E04 | E01 check says Hebrew offline is missing |
| Restart/backoff timings for the recognizer | E02 | after first 60-min run |
| Battery threshold (PRD OQ-2) | user, E02 | after first 60-min run |
| Whether ML Kit he→ru quality is enough, or an alternative offline MT is needed | user via OKR-2, after E01 | OKR-2 below Passable |

## Open questions
None at spine level; see Explicitly deferred decisions.
