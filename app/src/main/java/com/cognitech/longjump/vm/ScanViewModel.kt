package com.cognitech.longjump.vm

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cognitech.longjump.bt.BluetoothManager
import com.cognitech.longjump.bt.ConnectionState
import com.cognitech.longjump.bt.DiscoveredDevice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * LJ/VM: Scan ViewModel
 * Manages device scanning and connection initiation
 */
class ScanViewModel(application: Application) : AndroidViewModel(application) {
    
    private val TAG = "LJ/ScanVM"
    
    private val bluetoothManager = BluetoothManager(application)
    
    private val _state = MutableStateFlow<ScanState>(ScanState.Idle)
    val state: StateFlow<ScanState> = _state
    
    init {
        // Observe Bluetooth manager state
        viewModelScope.launch {
            bluetoothManager.allDevices.collect { devices ->
                val currentState = _state.value
                if (currentState is ScanState.Scanning) {
                    _state.value = ScanState.Scanning(devices)
                } else if (currentState is ScanState.Idle && devices.isNotEmpty()) {
                    _state.value = ScanState.Discovered(devices)
                }
            }
        }
        
        viewModelScope.launch {
            bluetoothManager.connectionState.collect { connState ->
                when (connState) {
                    is ConnectionState.Connecting -> {
                        _state.value = ScanState.Connecting(connState.device)
                    }
                    is ConnectionState.Connected -> {
                        _state.value = ScanState.Connected(connState.device)
                    }
                    is ConnectionState.Failed -> {
                        _state.value = ScanState.Failed(connState.error)
                    }
                    else -> {}
                }
            }
        }
    }
    
    fun startScan(context: Context) {
        Log.d(TAG, "Starting scan")
        _state.value = ScanState.Scanning(emptyList())
        bluetoothManager.startScan()
    }
    
    fun stopScan() {
        Log.d(TAG, "Stopping scan")
        bluetoothManager.stopScan()
        val currentState = _state.value
        if (currentState is ScanState.Scanning) {
            _state.value = if (currentState.devices.isEmpty()) {
                ScanState.Idle
            } else {
                ScanState.Discovered(currentState.devices)
            }
        }
    }
    
    fun connectToDevice(device: DiscoveredDevice, context: Context) {
        Log.d(TAG, "Connecting to device: ${device.name}")
        _state.value = ScanState.Connecting(device)
        
        // Connection will be handled by DeviceViewModel
        // This just initiates the connection
        bluetoothManager.connect(device) { data ->
            // Data callback will be handled by DeviceViewModel
            Log.d(TAG, "Data received: ${data.size} bytes")
        }
    }
    
    override fun onCleared() {
        super.onCleared()
        bluetoothManager.stopScan()
    }
    
    sealed class ScanState {
        data object Idle : ScanState()
        data class Scanning(val devices: List<DiscoveredDevice>) : ScanState()
        data class Discovered(val devices: List<DiscoveredDevice>) : ScanState()
        data class Connecting(val device: DiscoveredDevice) : ScanState()
        data class Connected(val device: DiscoveredDevice) : ScanState()
        data class Failed(val message: String) : ScanState()
    }
}
