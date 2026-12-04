package com.ozen.app.audio

import kotlinx.coroutines.flow.StateFlow

sealed interface OutputDevice {
    data class Bluetooth(val name: String) : OutputDevice
    data object Speaker : OutputDevice
    data object Wired : OutputDevice
    data object Other : OutputDevice
}

interface OutputMonitor {
    val device: StateFlow<OutputDevice>
}
