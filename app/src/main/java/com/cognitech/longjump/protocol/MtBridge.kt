package com.cognitech.longjump.protocol

import android.util.Log
import com.bosch.mtprotocol.MtConnection
import com.bosch.mtprotocol.MtMessage
import com.bosch.mtprotocol.MtProtocol
import com.bosch.mtprotocol.glm100C.MtProtocolBLEImpl
import com.bosch.mtprotocol.glm100C.MtProtocolImpl
import com.bosch.mtprotocol.glm100C.event.MtProtocolFatalErrorEvent
import com.bosch.mtprotocol.glm100C.event.MtProtocolReceiveMessageEvent
import com.bosch.mtprotocol.glm100C.event.MtProtocolRequestTimeoutEvent
import com.bosch.mtprotocol.glm100C.message.edc.EDCInputMessage
import com.bosch.mtprotocol.glm100C.message.edc.EDCOutputMessage
import com.bosch.mtprotocol.glm100C.message.laser.LaserOffMessage
import com.bosch.mtprotocol.glm100C.message.laser.LaserOnMessage
import com.bosch.mtprotocol.glm100C.message.sync.SyncInputMessage
import com.bosch.mtprotocol.glm100C.message.sync.SyncOutputMessage
import com.cognitech.longjump.bt.DeviceType
import com.cognitech.longjump.protocol.models.Measurement
import com.cognitech.longjump.protocol.MeasureMode
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.InputStream
import java.io.OutputStream

/**
 * LJ/Protocol: Thin wrapper over Bosch MT Protocol library
 * Handles Cmd 80 (Sync) for GLM 100 C and Cmd 85 (EDC) for other devices
 */
class MtBridge(
    private val deviceType: DeviceType,
    private val inputStream: InputStream,
    private val outputStream: OutputStream
) : MtProtocol.MTProtocolEventObserver {
    
    private val TAG = "LJ/Protocol"
    
    private var protocol: MtProtocol? = null
    private var isInitialized = false
    private var initSyncRequest = true
    
    private val _measurements = MutableSharedFlow<Measurement>(replay = 0)
    val measurements: SharedFlow<Measurement> = _measurements
    
    private val _isLaserOn = MutableStateFlow(false)
    val isLaserOn: StateFlow<Boolean> = _isLaserOn
    
    private val _error = MutableSharedFlow<String>(replay = 0)
    val error: SharedFlow<String> = _error
    
    /**
     * Initialize the MT Protocol
     */
    fun initialize() {
        if (isInitialized) {
            Log.w(TAG, "Already initialized")
            return
        }
        
        Log.d(TAG, "Initializing MT Protocol for device type: $deviceType")
        
        // Create appropriate protocol implementation
        protocol = when (deviceType) {
            DeviceType.BLE -> MtProtocolBLEImpl()
            DeviceType.SPP -> MtProtocolImpl()
        }
        
        protocol?.let { proto ->
            proto.addObserver(this)
            proto.setTimeout(5000)
            
            // Create MT Connection wrapper
            val mtConnection = object : MtConnection {
                override fun openConnection() {
                    Log.d(TAG, "Opening MT Protocol connection")
                    // Nothing to do here; streams already open
                }
                
                override fun closeConnection() {
                    Log.d(TAG, "Closing MT Protocol connection")
                    // Managed externally
                }
                
                override fun write(data: ByteArray?) {
                    Log.d(TAG, "Writing to device: ${data?.contentToString()}")
                    if (data != null) {
                        outputStream.write(data)
                        outputStream.flush()
                    }
                }
                
                override fun read(buffer: ByteArray): Int {
                    val bytesRead = inputStream.read(buffer)
                    Log.d(TAG, "Reading from device: $bytesRead bytes")
                    return bytesRead
                }
                
                override fun isOpen(): Boolean = true
            }
            
            proto.initialize(mtConnection)
            isInitialized = true
            
            // Start auto-sync mode
            initSyncRequest = true
            turnAutoSyncOn()
            
            Log.d(TAG, "MT Protocol initialized successfully")
        }
    }
    
    /**
     * Handle MT Protocol events
     */
    override fun onEvent(event: MtProtocol.MTProtocolEvent?) {
        when (event) {
            is MtProtocolFatalErrorEvent -> {
                Log.e(TAG, "Fatal error in MT Protocol")
                kotlinx.coroutines.GlobalScope.launch {
                    _error.emit("Protocol fatal error")
                }
            }
            
            is MtProtocolReceiveMessageEvent -> {
                handleMessage(event.message)
            }
            
            is MtProtocolRequestTimeoutEvent -> {
                Log.e(TAG, "Protocol request timeout")
                kotlinx.coroutines.GlobalScope.launch {
                    _error.emit("Protocol timeout")
                }
            }
            
            else -> {
                Log.d(TAG, "Unknown protocol event: $event")
            }
        }
    }
    
    /**
     * Handle received MT messages
     */
    private fun handleMessage(message: MtMessage?) {
        when (message) {
            is SyncInputMessage -> {
                // GLM 100 C uses Sync messages (Cmd 80)
                if (initSyncRequest) {
                    initSyncRequest = false
                    return
                }
                
                Log.d(TAG, "SyncInputMessage received: $message")
                
                if (message.mode == SyncInputMessage.MEAS_MODE_SINGLE && message.laserOn == 0) {
                    val measurement = Measurement(
                        distance = message.result,
                        unit = "m",
                        battery = 100 // SyncInputMessage doesn't provide battery
                    )
                    
                    kotlinx.coroutines.GlobalScope.launch {
                        _measurements.emit(measurement)
                    }
                }
            }
            
            is EDCInputMessage -> {
                // Other GLM devices use EDC messages (Cmd 85)
                if (initSyncRequest) {
                    initSyncRequest = false
                    return
                }
                
                Log.d(TAG, "EDCInputMessage received: $message")
                
                if (message.devMode == EDCInputMessage.MODE_SINGLE_DISTANCE ||
                    message.devMode == EDCInputMessage.MODE_CONTINUOUS_DISTANCE) {
                    
                    val measurement = Measurement(
                        distance = message.result,
                        unit = "m",
                        battery = 100 // EDC doesn't always provide battery
                    )
                    
                    kotlinx.coroutines.GlobalScope.launch {
                        _measurements.emit(measurement)
                    }
                }
            }
            
            else -> {
                Log.d(TAG, "Other message type received: ${message?.javaClass?.simpleName}")
            }
        }
    }
    
    /**
     * Turn on auto-sync mode (device sends measurements automatically)
     */
    private fun turnAutoSyncOn() {
        protocol?.let { proto ->
            when (deviceType) {
                DeviceType.SPP -> {
                    // GLM 100 C - use Sync protocol
                    val syncMsg = SyncOutputMessage()
                    syncMsg.syncControl = SyncOutputMessage.MODE_AUTOSYNC_CONTROL_ON
                    proto.sendMessage(syncMsg)
                    Log.d(TAG, "Auto-sync started (Sync protocol)")
                }
                
                DeviceType.BLE -> {
                    // GLM 50-27 CG and similar - use EDC protocol
                    val edcMsg = EDCOutputMessage()
                    edcMsg.syncControl = EDCOutputMessage.MODE_AUTOSYNC_CONTROL_ON
                    edcMsg.devMode = EDCOutputMessage.READ_ONLY_MODE
                    proto.sendMessage(edcMsg)
                    Log.d(TAG, "Auto-sync started (EDC protocol)")
                }
            }
        }
    }
    
    /**
     * Trigger a single measurement
     */
    suspend fun startMeasurement() {
        protocol?.let { proto ->
            // Send trigger command (implementation depends on device)
            Log.d(TAG, "Triggering measurement")
            // Note: Actual trigger command varies by device model
            // This is a simplified implementation
        }
    }
    
    /**
     * Turn laser on or off
     */
    suspend fun laserOn(on: Boolean) {
        protocol?.let { proto ->
            val message = if (on) LaserOnMessage() else LaserOffMessage()
            proto.sendMessage(message)
            _isLaserOn.value = on
            Log.d(TAG, "Laser ${if (on) "ON" else "OFF"}")
        }
    }
    
    /**
     * Change measurement mode
     */
    suspend fun changeMode(mode: MeasureMode) {
        protocol?.let { proto ->
            Log.d(TAG, "Changing mode to: $mode")
            // Mode change implementation depends on device
            // This is a simplified implementation
            when (deviceType) {
                DeviceType.SPP -> {
                    // Use Sync protocol for mode change
                }
                DeviceType.BLE -> {
                    // Use EDC protocol for mode change
                }
            }
        }
    }
    
    /**
     * Disconnect and cleanup
     */
    suspend fun disconnect() {
        Log.d(TAG, "Disconnecting MT Protocol")
        protocol?.let { proto ->
            proto.removeObserver(this)
            proto.destroy()
        }
        protocol = null
        isInitialized = false
    }
}
