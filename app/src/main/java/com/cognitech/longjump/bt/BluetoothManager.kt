package com.cognitech.longjump.bt

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/**
 * LJ/BT: Orchestrates BLE and Classic Bluetooth scanning/connection
 * Auto-detects device type and uses appropriate client
 */
class BluetoothManager(private val context: Context) {
    
    private val TAG = "LJ/BT"
    
    private val bleClient = BleClient(context)
    private val sppClient = SppClient(context)
    
    private val bluetoothAdapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()
    
    private val _allDevices = MutableStateFlow<List<DiscoveredDevice>>(emptyList())
    val allDevices: StateFlow<List<DiscoveredDevice>> = _allDevices
    
    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Idle)
    val connectionState: StateFlow<ConnectionState> = _connectionState
    
    private var currentClient: Any? = null // BleClient or SppClient
    private var onDataCallback: ((ByteArray) -> Unit)? = null
    
    init {
        // Combine devices from both clients
        CoroutineScope(Dispatchers.Main).launch {
            combine(
                bleClient.discoveredDevices,
                sppClient.discoveredDevices
            ) { bleDevices, sppDevices ->
                bleDevices + sppDevices
            }.collect { devices ->
                _allDevices.value = devices
                Log.d(TAG, "Total devices found: ${devices.size}")
            }
        }
        
        // Monitor connection states from both clients
        CoroutineScope(Dispatchers.Main).launch {
            bleClient.connectionState.collect { state ->
                if (currentClient == bleClient) {
                    _connectionState.value = state
                }
            }
        }
        
        CoroutineScope(Dispatchers.Main).launch {
            sppClient.connectionState.collect { state ->
                if (currentClient == sppClient) {
                    _connectionState.value = state
                }
            }
        }
    }
    
    /**
     * Start scanning for both BLE and Classic Bluetooth devices
     */
    fun startScan() {
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled) {
            Log.e(TAG, "Bluetooth not available or not enabled")
            _connectionState.value = ConnectionState.Failed("Bluetooth not enabled")
            return
        }
        
        Log.d(TAG, "Starting dual-mode scan (BLE + Classic)")
        _connectionState.value = ConnectionState.Scanning
        
        bleClient.startScan()
        sppClient.startScan()
    }
    
    /**
     * Stop scanning
     */
    fun stopScan() {
        Log.d(TAG, "Stopping scan")
        bleClient.stopScan()
        sppClient.stopScan()
        
        if (_connectionState.value is ConnectionState.Scanning) {
            _connectionState.value = ConnectionState.Idle
        }
    }
    
    /**
     * Connect to a device - auto-detects BLE vs Classic
     */
    fun connect(device: DiscoveredDevice, onData: (ByteArray) -> Unit) {
        stopScan()
        onDataCallback = onData
        
        Log.d(TAG, "Connecting to ${device.name} (${device.type})")
        _connectionState.value = ConnectionState.Connecting(device)
        
        when (device.type) {
            DeviceType.BLE -> {
                currentClient = bleClient
                bleClient.connect(device, onData)
            }
            DeviceType.SPP -> {
                currentClient = sppClient
                sppClient.connect(device, onData)
            }
        }
    }
    
    /**
     * Auto-detect device type based on BluetoothDevice
     */
    @SuppressLint("MissingPermission")
    fun detectDeviceType(bluetoothDevice: BluetoothDevice): DeviceType {
        return when (bluetoothDevice.type) {
            BluetoothDevice.DEVICE_TYPE_LE -> DeviceType.BLE
            BluetoothDevice.DEVICE_TYPE_CLASSIC -> DeviceType.SPP
            BluetoothDevice.DEVICE_TYPE_DUAL -> {
                // For dual-mode devices, check name to determine best connection type
                val name = bluetoothDevice.name?.lowercase() ?: ""
                if (name.contains("glm 50-27") || name.contains("glm50-27")) {
                    DeviceType.BLE // GLM 50-27 CG family prefers BLE
                } else {
                    DeviceType.SPP // Default to Classic for dual-mode
                }
            }
            else -> DeviceType.SPP // Default
        }
    }
    
    /**
     * Write data to connected device
     */
    fun write(data: ByteArray): Boolean {
        return when (currentClient) {
            is BleClient -> (currentClient as BleClient).write(data)
            is SppClient -> (currentClient as SppClient).write(data)
            else -> {
                Log.e(TAG, "No active client to write to")
                false
            }
        }
    }
    
    /**
     * Disconnect from current device
     */
    fun disconnect() {
        Log.d(TAG, "Disconnecting")
        when (currentClient) {
            is BleClient -> (currentClient as BleClient).disconnect()
            is SppClient -> (currentClient as SppClient).disconnect()
        }
        currentClient = null
        _connectionState.value = ConnectionState.Disconnected
    }
    
    /**
     * Check if Bluetooth is enabled
     */
    fun isBluetoothEnabled(): Boolean {
        return bluetoothAdapter?.isEnabled == true
    }
    
    /**
     * Get current connection state
     */
    fun getCurrentState(): ConnectionState {
        return _connectionState.value
    }
}
