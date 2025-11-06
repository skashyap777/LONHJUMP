package com.cognitech.longjump.protocol

import android.util.Log
import com.cognitech.longjump.bt.DeviceType
import com.cognitech.longjump.protocol.models.Measurement
import com.cognitech.longjump.protocol.MeasureMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * LJ/Fake: Fake MT Protocol Bridge for testing without physical devices
 * Generates realistic fake measurements
 */
class FakeMtBridge(
    private val deviceType: DeviceType
) {
    
    private val TAG = "LJ/FakeProtocol"
    
    private var isInitialized = false
    private var isRunning = false
    
    private val _measurements = MutableSharedFlow<Measurement>(replay = 0)
    val measurements: SharedFlow<Measurement> = _measurements
    
    private val _isLaserOn = MutableStateFlow(false)
    val isLaserOn: StateFlow<Boolean> = _isLaserOn
    
    private val _error = MutableSharedFlow<String>(replay = 0)
    val error: SharedFlow<String> = _error
    
    private var currentDistance = 2.5f
    private var battery = 85
    
    fun initialize() {
        if (isInitialized) {
            Log.w(TAG, "Already initialized")
            return
        }
        
        Log.d(TAG, "Initializing Fake MT Protocol for device type: $deviceType")
        isInitialized = true
        isRunning = true
        
        // Start generating fake measurements
        startFakeMeasurements()
    }
    
    private fun startFakeMeasurements() {
        CoroutineScope(Dispatchers.IO).launch {
            while (isRunning) {
                delay(3000) // Generate measurement every 3 seconds
                
                // Simulate realistic distance changes
                currentDistance += Random.nextFloat() * 0.4f - 0.2f // ±0.2m variation
                currentDistance = currentDistance.coerceIn(0.5f, 50.0f)
                
                // Slowly drain battery
                if (Random.nextInt(10) == 0) {
                    battery = (battery - 1).coerceAtLeast(10)
                }
                
                val measurement = Measurement(
                    distance = String.format("%.2f", currentDistance).toFloat(),
                    unit = "m",
                    battery = battery
                )
                
                _measurements.emit(measurement)
                Log.d(TAG, "Generated fake measurement: ${measurement.distance} ${measurement.unit}")
            }
        }
    }
    
    suspend fun startMeasurement() {
        Log.d(TAG, "Fake: Triggering measurement")
        
        // Generate immediate measurement
        currentDistance = Random.nextFloat() * 10f + 1f
        val measurement = Measurement(
            distance = String.format("%.2f", currentDistance).toFloat(),
            unit = "m",
            battery = battery
        )
        _measurements.emit(measurement)
    }
    
    suspend fun laserOn(on: Boolean) {
        Log.d(TAG, "Fake: Laser ${if (on) "ON" else "OFF"}")
        _isLaserOn.value = on
        
        // Simulate faster battery drain when laser is on
        if (on) {
            CoroutineScope(Dispatchers.IO).launch {
                while (_isLaserOn.value && isRunning) {
                    delay(5000)
                    battery = (battery - 1).coerceAtLeast(5)
                }
            }
        }
    }
    
    suspend fun changeMode(mode: MeasureMode) {
        Log.d(TAG, "Fake: Changing mode to: $mode")
        
        // Simulate mode-specific behavior
        when (mode) {
            MeasureMode.SINGLE -> {
                // Single measurement mode
            }
            MeasureMode.CONTINUOUS -> {
                // Faster measurements
                CoroutineScope(Dispatchers.IO).launch {
                    repeat(5) {
                        delay(500)
                        startMeasurement()
                    }
                }
            }
            MeasureMode.MIN_MAX -> {
                // Track min/max
            }
            MeasureMode.AREA -> {
                // Area calculation mode
            }
            MeasureMode.VOLUME -> {
                // Volume calculation mode
            }
        }
    }
    
    suspend fun disconnect() {
        Log.d(TAG, "Fake: Disconnecting MT Protocol")
        isRunning = false
        isInitialized = false
    }
}
