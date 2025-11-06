package com.cognitech.longjump.bt

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.*

/**
 * LJ/SPP: Classic Bluetooth (Serial Port Profile) wrapper
 */
class SppClient(private val context: Context) {
    
    private val TAG = "LJ/SPP"
    
    // SPP UUID for serial communication
    private val SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805f9b34fb")
    
    private val bluetoothAdapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()
    
    private var bluetoothSocket: BluetoothSocket? = null
    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null
    private var readJob: Job? = null
    
    private val _discoveredDevices = MutableStateFlow<List<DiscoveredDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<DiscoveredDevice>> = _discoveredDevices
    
    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Idle)
    val connectionState: StateFlow<ConnectionState> = _connectionState
    
    private var onDataReceived: ((ByteArray) -> Unit)? = null
    
    private val discoveryReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothDevice.ACTION_FOUND -> {
                    val device: BluetoothDevice? = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    device?.let { handleDeviceFound(it) }
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    Log.d(TAG, "Classic Bluetooth discovery finished")
                    if (_connectionState.value is ConnectionState.Scanning) {
                        _connectionState.value = ConnectionState.Idle
                    }
                }
            }
        }
    }
    
    @SuppressLint("MissingPermission")
    private fun handleDeviceFound(device: BluetoothDevice) {
        val deviceName = device.name
        
        // Filter for Bosch devices
        if (deviceName != null && isBoschDevice(deviceName)) {
            val discoveredDevice = DiscoveredDevice(
                name = deviceName,
                address = device.address,
                type = DeviceType.SPP
            )
            
            val currentList = _discoveredDevices.value.toMutableList()
            if (currentList.none { it.address == discoveredDevice.address }) {
                currentList.add(discoveredDevice)
                _discoveredDevices.value = currentList
                Log.d(TAG, "Found Classic BT device: $deviceName (${device.address})")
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
        
        // Register receiver
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        context.registerReceiver(discoveryReceiver, filter)
        
        // Cancel any ongoing discovery
        if (bluetoothAdapter.isDiscovering) {
            bluetoothAdapter.cancelDiscovery()
        }
        
        // Start discovery
        bluetoothAdapter.startDiscovery()
        Log.d(TAG, "Classic Bluetooth discovery started")
    }
    
    @SuppressLint("MissingPermission")
    fun stopScan() {
        try {
            context.unregisterReceiver(discoveryReceiver)
        } catch (e: Exception) {
            // Receiver not registered
        }
        bluetoothAdapter?.cancelDiscovery()
        if (_connectionState.value is ConnectionState.Scanning) {
            _connectionState.value = ConnectionState.Idle
        }
        Log.d(TAG, "Classic Bluetooth discovery stopped")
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
        
        // Connect in background
        CoroutineScope(Dispatchers.IO).launch {
            try {
                Log.d(TAG, "Connecting to Classic BT device: ${device.name}")
                
                // Create RFCOMM socket
                bluetoothSocket = bluetoothDevice.createRfcommSocketToServiceRecord(SPP_UUID)
                
                // Cancel discovery to speed up connection
                bluetoothAdapter?.cancelDiscovery()
                
                // Connect
                bluetoothSocket?.connect()
                
                // Get streams
                inputStream = bluetoothSocket?.inputStream
                outputStream = bluetoothSocket?.outputStream
                
                withContext(Dispatchers.Main) {
                    _connectionState.value = ConnectionState.Connected(device)
                    Log.d(TAG, "Classic BT connected successfully")
                }
                
                // Start reading data
                startReading()
                
            } catch (e: IOException) {
                Log.e(TAG, "Connection failed", e)
                withContext(Dispatchers.Main) {
                    _connectionState.value = ConnectionState.Failed("Connection failed: ${e.message}")
                }
                disconnect()
            }
        }
    }
    
    private fun startReading() {
        readJob = CoroutineScope(Dispatchers.IO).launch {
            val buffer = ByteArray(1024)
            
            try {
                while (isActive && inputStream != null) {
                    val bytesRead = inputStream?.read(buffer) ?: -1
                    if (bytesRead > 0) {
                        val data = buffer.copyOf(bytesRead)
                        Log.d(TAG, "SPP data received: $bytesRead bytes")
                        withContext(Dispatchers.Main) {
                            onDataReceived?.invoke(data)
                        }
                    } else if (bytesRead == -1) {
                        // Connection closed
                        break
                    }
                }
            } catch (e: IOException) {
                Log.e(TAG, "Error reading data", e)
            } finally {
                withContext(Dispatchers.Main) {
                    if (_connectionState.value is ConnectionState.Connected) {
                        _connectionState.value = ConnectionState.Disconnected
                    }
                }
            }
        }
    }
    
    fun write(data: ByteArray): Boolean {
        return try {
            outputStream?.write(data)
            outputStream?.flush()
            Log.d(TAG, "SPP data written: ${data.size} bytes")
            true
        } catch (e: IOException) {
            Log.e(TAG, "Error writing data", e)
            false
        }
    }
    
    fun disconnect() {
        readJob?.cancel()
        readJob = null
        
        try {
            inputStream?.close()
            outputStream?.close()
            bluetoothSocket?.close()
        } catch (e: IOException) {
            Log.e(TAG, "Error closing socket", e)
        }
        
        inputStream = null
        outputStream = null
        bluetoothSocket = null
        
        _connectionState.value = ConnectionState.Disconnected
        Log.d(TAG, "Classic BT disconnected")
    }
}
