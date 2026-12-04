---
title: "Ozen — Initiative PRD"
template: prd
label: "Initiative PRD"
version: 1.5.0
status: draft
created: "2026-12-04"
updated: "2026-12-04"
sources:
  - "User brief in chat, 2026-12-04 (Ozen: offline Hebrew → Russian live translation into hearing aids)"
---

# Ozen — Initiative PRD

## Table of Contents

## Problem and users
<!-- open -->
Readers: the user (owner/builder), Winston (architecture), Sofia (slicing), and coding agents. Builds on the user's brief of 2026-12-04; no other inputs yet.

**The problem.** The user's father is a Russian speaker who wears Phonak hearing aids and lives in a Hebrew-speaking environment. He cannot follow Hebrew lectures (1+ hours) or doctor visits (short phrases) without help.

**What Ozen is.** A personal Android app (`com.ozen.app`) that listens to Hebrew speech through the phone's microphone, translates it into Russian on the device, and speaks the Russian into his hearing aids. It also shows the Russian text in large type with the Hebrew original smaller, right to left. After a one-time setup with internet, it works fully offline.

**Who it serves.** One user: the father, an older person. He needs a simple UI with few controls. The app is sideloaded as an APK, not published on Play.

**Target hardware.** Samsung Galaxy A56 (SM-A566B/DS, 8 GB RAM, Android 15+). Phonak Audéo Sphere Infinio I90 (possibly Lumity L90), which stream over Bluetooth Classic (A2DP/HFP) and look like a normal Bluetooth headset to the phone.

## OKRs
<!-- open -->

## Scope and non-goals
<!-- open -->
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

## Invariants
<!-- open -->

## Shared nouns and seams
<!-- open -->

## Journeys
<!-- open -->

## Capabilities Matrix
<!-- open -->

## Epic map
<!-- open -->
Provisional, to confirm with the user:

### E01: Walking skeleton — hear, translate, speak
Project, CI-built APK, "Prepare" download, and one end-to-end path: Hebrew speech → Russian text on screen → Russian speech.

Saved for this epic:
- Kotlin, minSdk 31, Gradle Kotlin DSL; GitHub Actions on ubuntu-latest uploads a debug APK artifact.
- Recognizer: Android on-device SpeechRecognizer (he-IL); checkRecognitionSupport and triggerModelDownload on API 33+; recognizer behind a swappable interface.
- Translation: Google ML Kit on-device translation (HEBREW → RUSSIAN).
- TTS: Android TextToSpeech, offline Russian voice, AudioAttributes USAGE_MEDIA.

### E02: Lecture mode — continuous listening
Listens for 1+ hours with no button presses, shows partial results, and keeps the screen on.

### E03: Hearing-aid audio routing
Shows which device the audio goes to. Pauses the mic while TTS plays on the phone speaker.

### E04: Embedded Hebrew recognizer fallback
Swaps in an embedded ASR model if Samsung's recognizer cannot do Hebrew offline.

Saved for this epic:
- Candidates: whisper.cpp or sherpa-onnx, e.g. a Hebrew model from ivrit.ai.

### E05: Easy UI for an older user and Russian README
Large Russian text, smaller right-to-left Hebrew, speech-speed control, Clear; README in Russian (build, first-run setup, pairing the hearing aids, limitations).

## Deferred decisions and risks
<!-- open -->
Risk noted in the brief: Samsung's built-in recognizer may not support Hebrew offline (see E04).
