package com.ozen.app.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Watches output devices through AudioDeviceCallback (AD-8). Read-only: never routes audio. */
class AndroidOutputMonitor(context: Context) : OutputMonitor {
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val _device = MutableStateFlow(current())
    override val device: StateFlow<OutputDevice> = _device.asStateFlow()

    init {
        audio.registerAudioDeviceCallback(object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) { _device.value = current() }
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) { _device.value = current() }
        }, Handler(Looper.getMainLooper()))
    }

    private fun current(): OutputDevice = classify(audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map {
        Triple(it.type, it.productName?.toString().orEmpty(), it.isSink)
    })

    companion object {
        private val BLUETOOTH = setOf(
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER, AudioDeviceInfo.TYPE_HEARING_AID,
        )
        private val WIRED = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_USB_HEADSET,
        )

        /** Pure so it can be tested: (type, product name, isSink) per device. */
        fun classify(devices: List<Triple<Int, String, Boolean>>): OutputDevice {
            val sinks = devices.filter { it.third }
            sinks.firstOrNull { it.first in BLUETOOTH }?.let {
                return OutputDevice.Bluetooth(it.second.ifBlank { "Bluetooth" })
            }
            if (sinks.any { it.first in WIRED }) return OutputDevice.Wired
            if (sinks.any { it.first == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }) return OutputDevice.Speaker
            return OutputDevice.Other
        }
    }
}
