package com.cognitech.longjump.bt

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * LJ/Fake: Fake Bluetooth Manager for testing without physical devices
 * Simulates device discovery and connection
 */
class FakeBluetoothManager(private val context: Context) {
    
    private val TAG = "LJ/FakeBT"
    
    private val _allDevices = MutableStateFlow<List<DiscoveredDevice>>(emptyList())
    val allDevices: StateFlow<List<DiscoveredDevice>> = _allDevices
    
    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Idle)
    val connectionState: StateFlow<ConnectionState> = _connectionState
    
    private val fakeDevices = listOf(
        DiscoveredDevice("Bosch GLM 50 C", "00:11:22:33:44:55", DeviceType.SPP),
        DiscoveredDevice("Bosch GLM 50-27 CG", "AA:BB:CC:DD:EE:FF", DeviceType.BLE),
        DiscoveredDevice("Bosch GLM 100 C", "11:22:33:44:55:66", DeviceType.SPP),
        DiscoveredDevice("Bosch PLR 50 C", "FF:EE:DD:CC:BB:AA", DeviceType.SPP)
    )
    
    private var dataCallback: ((ByteArray) -> Unit)? = null
    private var isScanning = false
    
    fun startScan() {
        if (isScanning) return
        
        Log.d(TAG, "Starting fake scan")
        isScanning = true
        _connectionState.value = ConnectionState.Scanning
        _allDevices.value = emptyList()
        
        // Simulate gradual device discovery
        CoroutineScope(Dispatchers.Main).launch {
            fakeDevices.forEachIndexed { index, device ->
                delay(500L * (index + 1)) // Stagger discovery
                if (isScanning) {
                    val currentList = _allDevices.value.toMutableList()
                    currentList.add(device)
                    _allDevices.value = currentList
                    Log.d(TAG, "Discovered fake device: ${device.name}")
                }
            }
            delay(500)
            if (_connectionState.value is ConnectionState.Scanning) {
                _connectionState.value = ConnectionState.Idle
            }
            isScanning = false
        }
    }
    
    fun stopScan() {
        Log.d(TAG, "Stopping fake scan")
        isScanning = false
        if (_connectionState.value is ConnectionState.Scanning) {
            _connectionState.value = ConnectionState.Idle
        }
    }
    
    fun connect(device: DiscoveredDevice, onData: (ByteArray) -> Unit) {
        stopScan()
        dataCallback = onData
        
        Log.d(TAG, "Connecting to fake device: ${device.name}")
        _connectionState.value = ConnectionState.Connecting(device)
        
        // Simulate connection delay
        CoroutineScope(Dispatchers.Main).launch {
            delay(2000) // 2 second connection time
            _connectionState.value = ConnectionState.Connected(device)
            Log.d(TAG, "Connected to fake device: ${device.name}")
            
            // Start sending fake measurements
            startFakeMeasurements()
        }
    }
    
    private fun startFakeMeasurements() {
        CoroutineScope(Dispatchers.IO).launch {
            var distance = 1.5f
            while (_connectionState.value is ConnectionState.Connected) {
                delay(3000) // Send measurement every 3 seconds
                
                // Simulate measurement data (simplified)
                distance += 0.1f
                if (distance > 10.0f) distance = 1.0f
                
                val fakeData = "MEASUREMENT:$distance".toByteArray()
                dataCallback?.invoke(fakeData)
                
                Log.d(TAG, "Sent fake measurement: $distance m")
            }
        }
    }
    
    fun write(data: ByteArray): Boolean {
        Log.d(TAG, "Fake write: ${data.size} bytes")
        return true
    }
    
    fun disconnect() {
        Log.d(TAG, "Disconnecting fake device")
        _connectionState.value = ConnectionState.Disconnected
        dataCallback = null
    }
    
    fun isBluetoothEnabled(): Boolean = true
    
    fun getCurrentState(): ConnectionState = _connectionState.value
}
