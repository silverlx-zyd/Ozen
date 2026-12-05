package com.ozen.app.audio

import android.media.AudioDeviceInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class InputKind { BUILTIN, WIRED, USB, BLUETOOTH, OTHER }

/** The microphone the recorder is actually using, as Android reports it after recording starts. */
data class ActiveInput(val kind: InputKind, val name: String)

fun classifyInput(type: Int, name: String): ActiveInput = ActiveInput(
    when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_MIC -> InputKind.BUILTIN
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> InputKind.WIRED
        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY -> InputKind.USB
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_HEARING_AID -> InputKind.BLUETOOTH
        else -> InputKind.OTHER
    },
    name,
)

/** Written by the recognizer that owns the recorder, read by the screen. Null while nothing records. */
class InputRoute {
    private val _device = MutableStateFlow<ActiveInput?>(null)
    val device: StateFlow<ActiveInput?> = _device.asStateFlow()
    fun set(input: ActiveInput?) { _device.value = input }
}
