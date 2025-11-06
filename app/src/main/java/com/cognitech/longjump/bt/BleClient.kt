package com.cognitech.longjump.bt

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.*

/**
 * LJ/BLE: BLE scanning and connection wrapper
 */
class BleClient(private val context: Context) {
    
    private val TAG = "LJ/BLE"
    
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as android.bluetooth.BluetoothManager
    private val bluetoothAdapter = bluetoothManager.adapter
    
    private var bluetoothGatt: BluetoothGatt? = null
    private var onDataReceived: ((ByteArray) -> Unit)? = null
    
    private val _discoveredDevices = MutableStateFlow<List<DiscoveredDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<DiscoveredDevice>> = _discoveredDevices
    
    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Idle)
    val connectionState: StateFlow<ConnectionState> = _connectionState
    
    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult?) {
            result?.let { handleScanResult(it) }
        }
        
        override fun onBatchScanResults(results: MutableList<ScanResult>?) {
            results?.forEach { handleScanResult(it) }
        }
        
        override fun onScanFailed(errorCode: Int) {
            Log.e(TAG, "BLE scan failed with error: $errorCode")
            _connectionState.value = ConnectionState.Failed("Scan failed: $errorCode")
        }
    }
    
    @SuppressLint("MissingPermission")
    private fun handleScanResult(result: ScanResult) {
        val device = result.device
        val deviceName = device.name
        
        // Filter for Bosch GLM devices
        if (deviceName != null && isBoschDevice(deviceName)) {
            val discoveredDevice = DiscoveredDevice(
                name = deviceName,
                address = device.address,
                type = DeviceType.BLE
            )
            
            val currentList = _discoveredDevices.value.toMutableList()
            if (currentList.none { it.address == discoveredDevice.address }) {
                currentList.add(discoveredDevice)
                _discoveredDevices.value = currentList
                Log.d(TAG, "Found BLE device: $deviceName (${device.address})")
            }
        }
    }
    
    private fun isBoschDevice(name: String): Boolean {
        val lowerName = name.lowercase()
        return lowerName.contains("bosch") ||
                lowerName.contains("glm") ||
                lowerName.contains("plr")
    }
    
    @SuppressLint("MissingPermission")
    fun startScan() {
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled) {
            Log.e(TAG, "Bluetooth not available or not enabled")
            _connectionState.value = ConnectionState.Failed("Bluetooth not enabled")
            return
        }
        
        _discoveredDevices.value = emptyList()
        _connectionState.value = ConnectionState.Scanning
        
        val scanner = bluetoothAdapter.bluetoothLeScanner
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        
        scanner?.startScan(null, settings, scanCallback)
        Log.d(TAG, "BLE scan started")
    }
    
    @SuppressLint("MissingPermission")
    fun stopScan() {
        bluetoothAdapter?.bluetoothLeScanner?.stopScan(scanCallback)
        if (_connectionState.value is ConnectionState.Scanning) {
            _connectionState.value = ConnectionState.Idle
        }
        Log.d(TAG, "BLE scan stopped")
    }
    
    @SuppressLint("MissingPermission")
    fun connect(device: DiscoveredDevice, onData: (ByteArray) -> Unit) {
        stopScan()
        onDataReceived = onData
        _connectionState.value = ConnectionState.Connecting(device)
        
        val bluetoothDevice = bluetoothAdapter?.getRemoteDevice(device.address)
        if (bluetoothDevice == null) {
            _connectionState.value = ConnectionState.Failed("Device not found")
            return
        }
        
        Log.d(TAG, "Connecting to BLE device: ${device.name}")
        bluetoothGatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            bluetoothDevice.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } else {
            bluetoothDevice.connectGatt(context, false, gattCallback)
        }
    }
    
    @SuppressLint("MissingPermission")
    fun disconnect() {
        bluetoothGatt?.disconnect()
        bluetoothGatt?.close()
        bluetoothGatt = null
        _connectionState.value = ConnectionState.Disconnected
        Log.d(TAG, "BLE disconnected")
    }
    
    @SuppressLint("MissingPermission")
    fun write(data: ByteArray): Boolean {
        val gatt = bluetoothGatt ?: return false
        
        // Find the write characteristic (from Bosch MT protocol)
        val service = gatt.services?.firstOrNull { service ->
            service.characteristics.any { it.properties and BluetoothGattCharacteristic.PROPERTY_WRITE != 0 }
        }
        
        val characteristic = service?.characteristics?.firstOrNull {
            it.properties and BluetoothGattCharacteristic.PROPERTY_WRITE != 0
        }
        
        if (characteristic == null) {
            Log.e(TAG, "Write characteristic not found")
            return false
        }
        
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeCharacteristic(characteristic, data, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
            true
        } else {
            @Suppress("DEPRECATION")
            characteristic.value = data
            @Suppress("DEPRECATION")
            gatt.writeCharacteristic(characteristic)
        }
    }
    
    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt?, status: Int, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    Log.d(TAG, "BLE connected, discovering services...")
                    gatt?.discoverServices()
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    Log.d(TAG, "BLE disconnected")
                    _connectionState.value = ConnectionState.Disconnected
                }
            }
        }
        
        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt?, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                Log.d(TAG, "Services discovered")
                
                // Enable notifications on the notify characteristic
                gatt?.services?.forEach { service ->
                    service.characteristics.forEach { characteristic ->
                        if (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0) {
                            gatt.setCharacteristicNotification(characteristic, true)
                            
                            val descriptor = characteristic.getDescriptor(
                                UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
                            )
                            if (descriptor != null) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    gatt.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                                } else {
                                    @Suppress("DEPRECATION")
                                    descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                                    @Suppress("DEPRECATION")
                                    gatt.writeDescriptor(descriptor)
                                }
                            }
                        }
                    }
                }
                
                val currentState = _connectionState.value
                if (currentState is ConnectionState.Connecting) {
                    _connectionState.value = ConnectionState.Connected(currentState.device)
                    Log.d(TAG, "BLE fully connected and ready")
                }
            }
        }
        
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            Log.d(TAG, "BLE data received: ${value.size} bytes")
            onDataReceived?.invoke(value)
        }
        
        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt?,
            characteristic: BluetoothGattCharacteristic?
        ) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                @Suppress("DEPRECATION")
                characteristic?.value?.let { value ->
                    Log.d(TAG, "BLE data received: ${value.size} bytes")
                    onDataReceived?.invoke(value)
                }
            }
        }
    }
}
