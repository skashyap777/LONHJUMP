package com.cognitech.longjump.bt

/**
 * LJ/BT: Bluetooth models and types
 */

enum class DeviceType {
    BLE,
    SPP  // Classic Bluetooth (Serial Port Profile)
}

data class DiscoveredDevice(
    val name: String?,
    val address: String,
    val type: DeviceType
)

sealed class ConnectionState {
    data object Idle : ConnectionState()
    data object Scanning : ConnectionState()
    data class Connecting(val device: DiscoveredDevice) : ConnectionState()
    data class Connected(val device: DiscoveredDevice) : ConnectionState()
    data class Failed(val error: String) : ConnectionState()
    data object Disconnected : ConnectionState()
}
