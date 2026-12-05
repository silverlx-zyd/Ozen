package com.ozen.app.audio

import android.media.AudioDeviceInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class InputClassifyTest {
    @Test fun `input device types map to the kinds the screen shows`() {
        assertEquals(InputKind.BUILTIN, classifyInput(AudioDeviceInfo.TYPE_BUILTIN_MIC, "Galaxy").kind)
        assertEquals(InputKind.WIRED, classifyInput(AudioDeviceInfo.TYPE_WIRED_HEADSET, "").kind)
        assertEquals(InputKind.USB, classifyInput(AudioDeviceInfo.TYPE_USB_HEADSET, "").kind)
        assertEquals(InputKind.BLUETOOTH, classifyInput(AudioDeviceInfo.TYPE_BLUETOOTH_SCO, "Phonak").kind)
        assertEquals(InputKind.BLUETOOTH, classifyInput(AudioDeviceInfo.TYPE_BLE_HEADSET, "Phonak").kind)
        assertEquals(InputKind.OTHER, classifyInput(AudioDeviceInfo.TYPE_REMOTE_SUBMIX, "x").kind)
    }
}
