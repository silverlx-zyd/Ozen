package com.ozen.app.setup

import com.ozen.app.asr.RecognizerEngine

/** E04-REQ-10: no offline Hebrew in the system recognizer makes the embedded engine active, unless the user chose by hand. */
fun engineAfterCheck(current: RecognizerEngine, hebrewCheck: PackState?, chosenManually: Boolean): RecognizerEngine =
    if (!chosenManually && current == RecognizerEngine.SYSTEM && hebrewCheck == PackState.FAILED) RecognizerEngine.EMBEDDED
    else current
