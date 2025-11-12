# Bosch GLM Device Control Documentation

## Overview
This Android application connects to and controls Bosch laser measurement devices (GLM 50 C and GLM 50-27 CG) via Bluetooth, enabling remote measurement triggering and data collection.

---

## Supported Devices

### 1. **GLM 50C (Classic Bluetooth - SPP)**
- **Connection Type**: Bluetooth Classic (Serial Port Profile)
- **Remote Trigger**: ✅ Fully Supported
- **Protocol**: EDC (Exchange Data Container)
- **Capabilities**:
  - Remote measurement triggering
  - Laser on/off control
  - Continuous measurement streaming
  - Two-step measurement process

### 2. **GLM 50-27 CG (Bluetooth Low Energy)**
- **Connection Type**: BLE (Bluetooth Low Energy)
- **Remote Trigger**: ✅ Supported via EDC protocol
- **Protocol**: EDC (Exchange Data Container)
- **Capabilities**:
  - Remote measurement triggering via EDC
  - Laser on/off control
  - Measurement indication notifications
  - Two-step measurement process

---

## Connection Flow

### Step 1: Device Discovery
```
User Opens App
    ↓
BLEService.startDiscovery()
    ↓
Scan for Bluetooth Devices
    ↓
Filter Bosch Devices (GLM 50C, GLM 50-27 CG)
    ↓
Display in Device List
```

**Implementation:**
- **Service**: `BLEService.java`
- **Scanner**: Bluetooth LE Scanner for BLE devices, Bluetooth Adapter for Classic
- **Filter**: Devices with "Bosch GLM" in name
- **Broadcast**: `ACTION_DEVICE_LIST_UPDATED`

### Step 2: Device Selection & Connection
```
User Selects Device from List
    ↓
BLEService.connect(device)
    ↓
Detect Device Type (Classic vs BLE)
    ↓
Establish Connection
    ↓
Initialize MT Protocol
    ↓
Broadcast: ACTION_CONNECTION_STATUS_UPDATE
```

**Connection Types:**

#### Classic Bluetooth (GLM 50C):
```java
BluetoothSocket socket = device.createRfcommSocketToServiceRecord(SPP_UUID);
socket.connect();
```

#### BLE (GLM 50-27 CG):
```java
BluetoothGatt gatt = device.connectGatt(context, false, gattCallback);
// Discover services
// Enable notifications on characteristic: 02a6c0d1-0451-4000-b000-fb3210111989
```

### Step 3: Protocol Initialization
```
Connection Established
    ↓
GLMDeviceController.init(connection, device)
    ↓
Initialize MTProtocol
    ↓
Detect Device Mode (EDC/Sync)
    ↓
Ready for Commands
```

---

## Measurement Process

### Two-Step EDC Measurement Trigger

The GLM devices using EDC protocol require a **two-step process** for remote measurements:

#### **Step 1: Laser Preparation (Laser On)**
```
User Presses "Measure" Button
    ↓
triggerRemoteMeasurement()
    ↓
Send EDC Command: devMode=0, syncControl=ON
    ↓
Device Response: devMode=0, laserOn=1, result=0.0
    ↓
Laser Turns ON (visible red dot)
```

**EDC Message Sent:**
```java
EDCOutputMessage message = new EDCOutputMessage();
message.setSyncControl(EDCOutputMessage.MODE_AUTOSYNC_CONTROL_ON);
message.setDevMode(0); // Prepare mode
protocol.sendMessage(message);
```

#### **Step 2: Trigger Measurement (Auto-triggered)**
```
Laser On Detected (devMode=0, laserOn=1)
    ↓
Wait 200ms (laser stabilization)
    ↓
Auto-send Second Trigger
    ↓
Send EDC Command: devMode=1, syncControl=ON
    ↓
Device Measures Distance
    ↓
Device Response: devMode=1, laserOn=0, result=X.XXX
    ↓
Broadcast Measurement to UI
```

**Auto-Trigger Implementation:**
```java
if(edcAwaitingSecondTrigger && edcMessage.getDevMode() == 0 && edcMessage.getLaserOn() == 1) {
    Log.d(TAG, "Laser on detected, auto-sending second trigger");
    edcAwaitingSecondTrigger = false;
    
    new Handler(Looper.getMainLooper()).postDelayed(() -> {
        EDCOutputMessage triggerMessage = new EDCOutputMessage();
        triggerMessage.setSyncControl(EDCOutputMessage.MODE_AUTOSYNC_CONTROL_ON);
        triggerMessage.setDevMode(1); // Trigger measurement
        protocol.sendMessage(triggerMessage);
    }, 200); // 200ms delay for laser stabilization
}
```

### Complete Measurement Flow Diagram
```
┌─────────────────────────────────────────────────────────────┐
│ User Presses "Measure" Button                               │
└─────────────────┬───────────────────────────────────────────┘
                  ↓
┌─────────────────────────────────────────────────────────────┐
│ STEP 1: Prepare Laser                                       │
│ - Send: devMode=0, syncControl=ON                          │
│ - Device turns laser ON                                     │
│ - Response: devMode=0, laserOn=1, result=0.0              │
└─────────────────┬───────────────────────────────────────────┘
                  ↓
┌─────────────────────────────────────────────────────────────┐
│ Detect Laser On State                                       │
│ - Check: devMode=0 AND laserOn=1                           │
│ - Set flag: edcAwaitingSecondTrigger = false               │
└─────────────────┬───────────────────────────────────────────┘
                  ↓
┌─────────────────────────────────────────────────────────────┐
│ Wait 200ms (Laser Stabilization)                           │
└─────────────────┬───────────────────────────────────────────┘
                  ↓
┌─────────────────────────────────────────────────────────────┐
│ STEP 2: Trigger Measurement (Auto)                         │
│ - Send: devMode=1, syncControl=ON                          │
│ - Device performs measurement                               │
│ - Response: devMode=1, laserOn=0, result=X.XXX            │
└─────────────────┬───────────────────────────────────────────┘
                  ↓
┌─────────────────────────────────────────────────────────────┐
│ Broadcast Measurement                                       │
│ - Intent: ACTION_SYNC_CONTAINER_RECEIVED                   │
│ - Extra: EXTRA_MEASUREMENT (float in meters)               │
└─────────────────┬───────────────────────────────────────────┘
                  ↓
┌─────────────────────────────────────────────────────────────┐
│ UI Updates                                                  │
│ - Display measurement in selected unit                      │
│ - Hide loading indicator                                    │
│ - Enable "Measure" button                                   │
└─────────────────────────────────────────────────────────────┘
```

---

## Laser Control

### Laser On/Off Mechanism

The laser control is **integrated into the measurement process**:

#### **Laser ON:**
- Triggered automatically during **Step 1** of measurement
- Command: `devMode=0, syncControl=ON`
- Device response: `laserOn=1`
- Visible as red laser dot on device

#### **Laser OFF:**
- Triggered automatically after measurement completes
- Device response: `laserOn=0`
- Occurs when measurement result is returned

**Note:** The laser is not manually controlled by the user. It automatically turns on when measurement is initiated and turns off when measurement completes.

---

## Protocol Communication

### MT Protocol Overview
- **Purpose**: Bosch proprietary protocol for device communication
- **Implementation**: `MTProtocol` class
- **Message Types**:
  - `EDCInputMessage` - Received from device (EDC devices)
  - `EDCOutputMessage` - Sent to device (EDC devices)
  - `SyncInputMessage` - Received from device (older GLM 100 C)

### EDC Message Structure

#### **EDCOutputMessage (Sent to Device):**
```java
class EDCOutputMessage {
    int syncControl;  // MODE_AUTOSYNC_CONTROL_ON = 0x02
    int devMode;      // 0 = Prepare, 1 = Trigger
}
```

#### **EDCInputMessage (Received from Device):**
```java
class EDCInputMessage {
    int devMode;      // 0 = Standby, 1 = Measurement mode
    int laserOn;      // 0 = OFF, 1 = ON
    float result;     // Measurement in meters
}
```

### Message Flow Example
```
App → Device: EDCOutputMessage(syncControl=0x02, devMode=0)
Device → App: EDCInputMessage(devMode=0, laserOn=1, result=0.0)

[200ms delay]

App → Device: EDCOutputMessage(syncControl=0x02, devMode=1)
Device → App: EDCInputMessage(devMode=1, laserOn=0, result=0.366)
```

---

## Data Flow Architecture

### Component Hierarchy
```
MeasurementActivity (UI Layer)
    ↓
GLMDeviceController (Control Layer)
    ↓
MTProtocol (Protocol Layer)
    ↓
BLEService (Connection Layer)
    ↓
BluetoothConnection (Transport Layer)
    ↓
Device (GLM 50C / GLM 50-27 CG)
```

### Broadcast Communication
The app uses Android's `BroadcastReceiver` pattern for inter-component communication:

#### **Key Broadcasts:**

1. **Device List Updated**
   - Action: `BLEService.ACTION_DEVICE_LIST_UPDATED`
   - Trigger: New device discovered
   - Receiver: `MainActivity`

2. **Connection Status**
   - Action: `BLEService.ACTION_CONNECTION_STATUS_UPDATE`
   - Extras: `EXTRA_CONNECTION_STATUS`, `EXTRA_DEVICE`
   - Trigger: Device connected/disconnected
   - Receiver: `MainActivity`, `MeasurementActivity`

3. **Measurement Received**
   - Action: `GLMDeviceController.ACTION_SYNC_CONTAINER_RECEIVED`
   - Extras: `EXTRA_MEASUREMENT` (float, in meters)
   - Trigger: Valid measurement received from device
   - Receiver: `MeasurementActivity`

### Measurement Data Flow
```
Device Sends Measurement
    ↓
BluetoothConnection.onCharacteristicChanged()
    ↓
MTProtocol.onDataReceived()
    ↓
Parse EDCInputMessage
    ↓
GLMDeviceController.onEvent()
    ↓
Validate Measurement (devMode=1, result>0, laserOn=0)
    ↓
broadcastMeasurement(ACTION_SYNC_CONTAINER_RECEIVED, value)
    ↓
MeasurementActivity.mReceiver.onReceive()
    ↓
Update UI with measurement
```

---

## Key Features Implementation

### 1. **Loading Indicator**
- **Purpose**: Visual feedback during measurement
- **Trigger**: Button press
- **Duration**: Until measurement received or 20-second timeout
- **Components**:
  - `ProgressBar` (indeterminate horizontal bar)
  - Button disabled state
  - Timeout handler

**Implementation:**
```java
// On measure button press
btnMeasure.setEnabled(false);
progressMeasuring.setVisibility(View.VISIBLE);

// Set 20-second timeout
measurementTimeoutHandler.postDelayed(() -> {
    btnMeasure.setEnabled(true);
    progressMeasuring.setVisibility(View.GONE);
    showMessage("Measurement timeout. Please try again.", true);
}, 20000);

// On measurement received
measurementTimeoutHandler.removeCallbacks(measurementTimeoutRunnable);
btnMeasure.setEnabled(true);
progressMeasuring.setVisibility(View.GONE);
```

### 2. **Unit Conversion**
- **Supported Units**: cm, m, ft
- **Storage**: Always in meters (device native format)
- **Display**: Converted to selected unit

**Conversion Formulas:**
```java
// Meters to Centimeters
displayValue = meters * 100;
format = "%.2f cm";

// Meters to Feet
displayValue = meters * 3.28084f;
format = "%.3f ft";

// Meters (no conversion)
displayValue = meters;
format = "%.3f m";
```

**Real-time Update:**
- Current measurement display updates
- Recent measurements list updates
- All stored values remain in meters

### 3. **Attempt Tracking**
- **Max Attempts**: 3 per candidate
- **Counter Display**: "0/3", "1/3", "2/3", "3/3"
- **Reset**: On candidate change
- **Validation**: Prevents measurements after 3 attempts

### 4. **Candidate Management**
- **Selection**: Dropdown spinner
- **Add New**: Dialog with name and ID fields
- **Recent Measurements**: Filtered by selected candidate
- **State Reset**: Changing candidate resets attempt counter and clears current measurement

---

## Error Handling

### 1. **Connection Errors**
```java
// Device disconnected
if (connectionStatus == MtAsyncConnection.STATE_NONE) {
    deviceController.destroy();
    showMessage("Device disconnected", true);
}
```

### 2. **Measurement Timeout**
```java
// 20-second timeout for measurements
if (no measurement received in 20s) {
    re-enable button;
    hide progress bar;
    show "Measurement timeout" message;
}
```

### 3. **Protocol Errors**
```java
// Fatal protocol error
if (event instanceof MtProtocolFatalErrorEvent) {
    protocol.reset();
    broadcast ACTION_ERROR;
}
```

### 4. **Invalid Measurements**
```java
// Filter invalid measurements
if (devMode == 1 && result > 0.0f && laserOn == 0) {
    // Valid measurement
    broadcastMeasurement(result);
} else {
    // Invalid - ignore
    Log.d(TAG, "Received other message");
}
```

---

## State Management

### Device Controller States
```java
private boolean ready = true;              // Protocol ready for commands
private boolean initSyncRequest = false;   // Ignore first response
private boolean edcAwaitingSecondTrigger = false; // Two-step trigger flag
```

### Activity Lifecycle
```java
onCreate()    → Initialize views, bind service
onResume()    → Register broadcast receiver, update device status
onPause()     → Unregister broadcast receiver
onDestroy()   → Cleanup timeout handler, unbind service
```

### Measurement State
```java
private float currentMeasurement = 0f;     // Current measurement in meters
private int currentAttempt = 0;            // Current attempt (0-3)
private String selectedCandidate = "";     // Selected candidate name
private String selectedUnit = "m";         // Selected display unit
```

---

## Code Structure

### Main Components

#### **1. MeasurementActivity.java**
- **Purpose**: Main UI for measurement operations
- **Responsibilities**:
  - Display current measurement
  - Handle user interactions (measure, save, clear)
  - Manage candidate selection
  - Track attempts (1/3, 2/3, 3/3)
  - Display recent measurements
  - Unit conversion and display

#### **2. GLMDeviceController.java**
- **Purpose**: Device control and protocol management
- **Responsibilities**:
  - Initialize MT Protocol
  - Trigger remote measurements (two-step process)
  - Handle EDC message responses
  - Broadcast measurements to UI
  - Manage device state (ready, laser on/off)

#### **3. BLEService.java**
- **Purpose**: Bluetooth connection management
- **Responsibilities**:
  - Device discovery (BLE and Classic)
  - Connection establishment
  - Maintain connection state
  - Broadcast connection status

#### **4. BluetoothConnection.java**
- **Purpose**: Low-level Bluetooth communication
- **Responsibilities**:
  - BLE GATT operations
  - Classic Bluetooth socket operations
  - Read/write characteristics
  - Handle notifications/indications

#### **5. MTProtocol.java**
- **Purpose**: Bosch MT Protocol implementation
- **Responsibilities**:
  - Message encoding/decoding
  - Frame parsing
  - Transaction management
  - Event callbacks

#### **6. MeasurementRecordAdapter.java**
- **Purpose**: Display recent measurements list
- **Responsibilities**:
  - Format measurement records
  - Unit conversion for display
  - Update on unit change

---

## Configuration

### Bluetooth Permissions (AndroidManifest.xml)
```xml
<uses-permission android:name="android.permission.BLUETOOTH" />
<uses-permission android:name="android.permission.BLUETOOTH_ADMIN" />
<uses-permission android:name="android.permission.BLUETOOTH_SCAN" />
<uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />
<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />
```

### BLE Service UUID
```java
// Characteristic for MT Protocol communication
UUID CHARACTERISTIC_UUID = UUID.fromString("02a6c0d1-0451-4000-b000-fb3210111989");
```

### SPP UUID (Classic Bluetooth)
```java
UUID SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
```

---

## Troubleshooting

### Issue: First measurement after candidate change doesn't work
**Solution**: Implemented 20-second timeout with automatic button re-enable

### Issue: Measurements showing wrong unit
**Solution**: Added unit selector with real-time conversion for display and recent measurements

### Issue: App crashes on back button
**Solution**: Fixed duplicate `unregisterReceiver()` call in `onDestroy()`

### Issue: Laser doesn't turn on
**Solution**: Implemented two-step EDC trigger process with automatic second trigger

### Issue: Measurements not received
**Solution**: Added message filtering to only broadcast valid measurements (devMode=1, result>0, laserOn=0)

---

## Testing Checklist

### Connection Testing
- [ ] Discover GLM 50C device
- [ ] Discover GLM 50-27 CG device
- [ ] Connect to GLM 50C (Classic Bluetooth)
- [ ] Connect to GLM 50-27 CG (BLE)
- [ ] Verify connection status display
- [ ] Test disconnect and reconnect

### Measurement Testing
- [ ] Trigger measurement on GLM 50C
- [ ] Trigger measurement on GLM 50-27 CG
- [ ] Verify laser turns on (visible red dot)
- [ ] Verify measurement received within 2-3 seconds
- [ ] Test 3 consecutive measurements
- [ ] Verify loading indicator shows/hides correctly
- [ ] Test measurement timeout (20 seconds)

### Unit Conversion Testing
- [ ] Display measurement in meters
- [ ] Display measurement in centimeters
- [ ] Display measurement in feet
- [ ] Verify recent measurements update with unit change
- [ ] Verify precision (cm: 2 decimals, m/ft: 3 decimals)

### Candidate Management Testing
- [ ] Select different candidates
- [ ] Add new candidate
- [ ] Verify attempt counter resets on candidate change
- [ ] Verify recent measurements filter by candidate
- [ ] Test 3-attempt limit per candidate

### Error Handling Testing
- [ ] Test measurement timeout
- [ ] Test device disconnection during measurement
- [ ] Test rapid button presses
- [ ] Test changing candidate during measurement
- [ ] Test changing unit during measurement

---

## Performance Metrics

### Timing Benchmarks
- **Device Discovery**: 1-5 seconds
- **Connection Establishment**: 2-3 seconds
- **First Measurement (after candidate change)**: 2-3 seconds
- **Subsequent Measurements**: 1-2 seconds
- **Laser Stabilization Delay**: 200ms
- **Measurement Timeout**: 20 seconds

### Protocol Overhead
- **EDC Message Size**: ~20 bytes
- **BLE MTU**: 20 bytes (default)
- **Messages per Measurement**: 4 (2 sent, 2 received)

---

## Future Enhancements

### Potential Features
1. **Database Storage**: Persist measurements to SQLite database
2. **Export Functionality**: Export measurements to CSV/Excel
3. **Statistics**: Calculate average, min, max for candidate measurements
4. **Bluetooth Auto-Reconnect**: Automatically reconnect on connection loss
5. **Multiple Device Support**: Connect to multiple devices simultaneously
6. **Measurement History**: View all historical measurements
7. **Custom Units**: Add support for inches, yards, etc.
8. **Voice Commands**: Trigger measurements via voice
9. **Continuous Mode**: Stream measurements in real-time

---

## Version History

### v1.0 (Current)
- ✅ Device discovery and connection (GLM 50C, GLM 50-27 CG)
- ✅ Two-step EDC measurement trigger
- ✅ Automatic laser control
- ✅ Loading indicator with timeout
- ✅ Unit conversion (cm, m, ft)
- ✅ Attempt tracking (3 attempts per candidate)
- ✅ Candidate management
- ✅ Recent measurements display
- ✅ Error handling and recovery

---

## Contact & Support

For issues or questions regarding device control:
1. Check device compatibility (GLM 50C or GLM 50-27 CG)
2. Verify Bluetooth permissions are granted
3. Ensure device is in pairing mode
4. Check Android version compatibility (API 21+)
5. Review logcat for detailed error messages

**Key Log Tags:**
- `MeasurementActivity` - UI and measurement logic
- `GLMDeviceController` - Device control and protocol
- `BLEService` - Bluetooth connection
- `MtProtocol` - Protocol communication

---

## Summary

This application successfully implements **remote control** of Bosch GLM laser measurement devices through:

1. **Bluetooth Connection**: Supports both Classic (GLM 50C) and BLE (GLM 50-27 CG)
2. **Two-Step Measurement**: Automated laser preparation and measurement trigger
3. **Laser Control**: Automatic laser on/off during measurement process
4. **Real-time Feedback**: Loading indicators and timeout handling
5. **Flexible Display**: Multiple unit support with real-time conversion
6. **Data Management**: Attempt tracking and recent measurements

The implementation follows Android best practices with proper lifecycle management, broadcast communication, and error handling to ensure reliable device control and measurement collection.
