package com.cognitech.longjump.vm

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cognitech.longjump.bt.BluetoothManager
import com.cognitech.longjump.bt.ConnectionState
import com.cognitech.longjump.bt.DeviceType
import com.cognitech.longjump.bt.DiscoveredDevice
import com.cognitech.longjump.protocol.MtBridge
import com.cognitech.longjump.protocol.models.Measurement
import com.cognitech.longjump.protocol.MeasureMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.PipedInputStream
import java.io.PipedOutputStream

/**
 * LJ/VM: Device ViewModel
 * Manages device connection, MT Protocol, and measurements
 */
class DeviceViewModel(application: Application) : AndroidViewModel(application) {
    
    private val TAG = "LJ/DeviceVM"
    
    private val bluetoothManager = BluetoothManager(application)
    private var mtBridge: MtBridge? = null
    
    private val _state = MutableStateFlow<DeviceState>(DeviceState.Idle)
    val state: StateFlow<DeviceState> = _state
    
    private val _lastMeasurement = MutableStateFlow<Measurement?>(null)
    val lastMeasurement: StateFlow<Measurement?> = _lastMeasurement
    
    private val _isLaserOn = MutableStateFlow(false)
    val isLaserOn: StateFlow<Boolean> = _isLaserOn
    
    // Piped streams for MT Protocol
    private var pipedInputStream: PipedInputStream? = null
    private var pipedOutputStream: PipedOutputStream? = null
    
    init {
        // Observe Bluetooth connection state
        viewModelScope.launch {
            bluetoothManager.connectionState.collect { connState ->
                when (connState) {
                    is ConnectionState.Idle -> {
                        _state.value = DeviceState.Idle
                    }
                    is ConnectionState.Scanning -> {
                        _state.value = DeviceState.Scanning
                    }
                    is ConnectionState.Connecting -> {
                        _state.value = DeviceState.Connecting(connState.device)
                    }
                    is ConnectionState.Connected -> {
                        _state.value = DeviceState.Connected(connState.device)
                        initializeMtProtocol(connState.device)
                    }
                    is ConnectionState.Failed -> {
                        _state.value = DeviceState.Failed(connState.error)
                    }
                    is ConnectionState.Disconnected -> {
                        _state.value = DeviceState.Disconnected
                        cleanupMtProtocol()
                    }
                }
            }
        }
    }
    
    private fun initializeMtProtocol(device: DiscoveredDevice) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                Log.d(TAG, "Initializing MT Protocol for ${device.name}")
                
                // Create piped streams for MT Protocol
                pipedInputStream = PipedInputStream()
                pipedOutputStream = PipedOutputStream(pipedInputStream)
                
                // Create MT Bridge
                mtBridge = MtBridge(
                    deviceType = device.type,
                    inputStream = pipedInputStream!!,
                    outputStream = pipedOutputStream!!
                )
                
                // Initialize protocol
                mtBridge?.initialize()
                
                // Collect measurements
                launch {
                    mtBridge?.measurements?.collect { measurement ->
                        Log.d(TAG, "Measurement received: ${measurement.distance} ${measurement.unit}")
                        _lastMeasurement.value = measurement
                    }
                }
                
                // Collect laser state
                launch {
                    mtBridge?.isLaserOn?.collect { isOn ->
                        _isLaserOn.value = isOn
                    }
                }
                
                // Collect errors
                launch {
                    mtBridge?.error?.collect { error ->
                        Log.e(TAG, "MT Protocol error: $error")
                    }
                }
                
                Log.d(TAG, "MT Protocol initialized successfully")
                
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize MT Protocol", e)
                _state.value = DeviceState.Failed("Protocol initialization failed: ${e.message}")
            }
        }
    }
    
    private fun cleanupMtProtocol() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                mtBridge?.disconnect()
                mtBridge = null
                
                pipedInputStream?.close()
                pipedOutputStream?.close()
                pipedInputStream = null
                pipedOutputStream = null
                
                Log.d(TAG, "MT Protocol cleaned up")
            } catch (e: Exception) {
                Log.e(TAG, "Error cleaning up MT Protocol", e)
            }
        }
    }
    
    fun triggerMeasurement() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                mtBridge?.startMeasurement()
                Log.d(TAG, "Measurement triggered")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to trigger measurement", e)
            }
        }
    }
    
    fun toggleLaser() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val newState = !_isLaserOn.value
                mtBridge?.laserOn(newState)
                Log.d(TAG, "Laser toggled to: $newState")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to toggle laser", e)
            }
        }
    }
    
    fun changeMode(mode: MeasureMode) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                mtBridge?.changeMode(mode)
                Log.d(TAG, "Mode changed to: $mode")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to change mode", e)
            }
        }
    }
    
    fun disconnect() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                bluetoothManager.disconnect()
                cleanupMtProtocol()
                Log.d(TAG, "Disconnected from device")
            } catch (e: Exception) {
                Log.e(TAG, "Error during disconnect", e)
            }
        }
    }
    
    override fun onCleared() {
        super.onCleared()
        disconnect()
    }
    
    sealed interface DeviceState {
        data object Idle : DeviceState
        data object Scanning : DeviceState
        data class Discovered(val items: List<DiscoveredDevice>) : DeviceState
        data class Connecting(val device: DiscoveredDevice) : DeviceState
        data class Connected(val device: DiscoveredDevice) : DeviceState
        data class Failed(val message: String) : DeviceState
        data object Disconnected : DeviceState
    }
}
