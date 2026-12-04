package com.ozen.app.setup

import com.ozen.app.asr.RecognizerEngine.EMBEDDED
import com.ozen.app.asr.RecognizerEngine.SYSTEM
import org.junit.Assert.assertEquals
import org.junit.Test

class EngineChoiceTest {
    @Test fun noOfflineHebrewSwitchesToEmbedded() = assertEquals(EMBEDDED, engineAfterCheck(SYSTEM, PackState.FAILED, false)) // E04-REQ-10
    @Test fun offlineHebrewKeepsSystem() = assertEquals(SYSTEM, engineAfterCheck(SYSTEM, PackState.READY, false))
    @Test fun downloadableHebrewKeepsSystem() = assertEquals(SYSTEM, engineAfterCheck(SYSTEM, PackState.MISSING, false))
    @Test fun manualChoiceIsNeverOverridden() = assertEquals(SYSTEM, engineAfterCheck(SYSTEM, PackState.FAILED, true))
    @Test fun embeddedStaysEmbedded() = assertEquals(EMBEDDED, engineAfterCheck(EMBEDDED, PackState.READY, false))
}
