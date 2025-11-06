# LongJump - Bosch GLM Device Manager

Modern Android application for connecting to and controlling Bosch GLM (Laser Measurement) devices via Bluetooth.

## 📱 Features

- **Dual Bluetooth Support**: Auto-detects and connects to both BLE and Classic Bluetooth devices
- **Device Support**: GLM 50 C, GLM 50-27 CG, GLM 100 C, and other Bosch measuring devices
- **Live Measurements**: Real-time distance measurements with battery status
- **Device Control**: Trigger measurements, laser on/off, mode changes
- **Modern UI**: Jetpack Compose with Material 3 design
- **Dark Theme**: Professional dark green theme (#006400)

## 🏗️ Architecture

- **MVVM Pattern**: Clean separation with ViewModels and StateFlow
- **Single Activity**: Navigation Compose for all screens
- **Bluetooth Layer**: Abstracted BLE and SPP clients with unified manager
- **MT Protocol**: Integration with Bosch MT Protocol library

## 📋 Prerequisites

- **Android Studio**: Hedgehog (2023.1.1) or later
- **Android SDK**: API 34
- **Gradle**: 8.2
- **Kotlin**: 1.9.0
- **Physical Device**: BLE not reliable on emulators

## 🚀 Build Instructions

### 1. Clone & Setup

```bash
git clone <repository-url>
cd longjump
```

### 2. Add Splash Screen Image

Place your splash screen logo at:
```
app/src/main/res/drawable/logo.png
```

**Recommended specs:**
- Format: PNG with transparency
- Size: 512x512px (or similar square)

### 3. Sync Gradle

Open in Android Studio and sync Gradle files. The project will download:
- Compose BOM 2024.02.02
- Navigation Compose 2.7.7
- Accompanist Permissions 0.32.0
- All AndroidX dependencies

### 4. Build & Run

```bash
# Debug build
./gradlew assembleDebug

# Install on connected device
./gradlew installDebug

# Or use Android Studio's Run button
```

## 📱 Permissions

The app requires the following permissions (requested at runtime):

**Android 12+ (API 31+):**
- `BLUETOOTH_SCAN`
- `BLUETOOTH_CONNECT`
- `ACCESS_FINE_LOCATION`

**Android 11 and below:**
- `BLUETOOTH`
- `BLUETOOTH_ADMIN`
- `ACCESS_FINE_LOCATION`
- `ACCESS_COARSE_LOCATION`

## 🧪 Testing

### With Real Device

1. Enable Bluetooth on your Android device
2. Turn on your Bosch GLM device
3. Launch the app
4. Grant all permissions when prompted
5. Login with any credentials (IP, User ID, Password)
6. Tap "Connect" on dashboard
7. Select your device from the scan list
8. Once connected, use the Measure tab to control the device

### Mock Mode (Without Device)

Mock implementations are available for UI testing without physical devices. Toggle `BuildConfig.DEBUG` to enable fake data.

## 📂 Project Structure

```
com.cognitech.longjump/
├── ui/
│   ├── theme/              # Colors, Typography, Theme
│   └── screens/            # All Compose screens
│       ├── tabs/           # Home, Measure, Settings tabs
│       └── ...
├── nav/                    # Navigation graph
├── bt/                     # Bluetooth layer
│   ├── BleClient.kt        # BLE scanning & connection
│   ├── SppClient.kt        # Classic Bluetooth (SPP)
│   └── BluetoothManager.kt # Orchestrator
├── protocol/               # MT Protocol integration
│   ├── MtBridge.kt         # Protocol wrapper
│   └── models/             # Measurement models
├── vm/                     # ViewModels
│   ├── LoginViewModel.kt
│   ├── ScanViewModel.kt
│   ├── DeviceViewModel.kt
│   └── SettingsViewModel.kt
└── MainActivity.kt         # Single activity entry point
```

## 🔍 Logging

All logs use the `LJ/` prefix for easy filtering:

```bash
# Filter LongJump logs
adb logcat | grep "LJ/"

# Specific components
adb logcat | grep "LJ/BT"      # Bluetooth
adb logcat | grep "LJ/Protocol" # MT Protocol
adb logcat | grep "LJ/VM"       # ViewModels
```

**Log Tags:**
- `LJ/BT` - Bluetooth Manager
- `LJ/BLE` - BLE Client
- `LJ/SPP` - Classic Bluetooth
- `LJ/Protocol` - MT Protocol Bridge
- `LJ/LoginVM` - Login ViewModel
- `LJ/ScanVM` - Scan ViewModel
- `LJ/DeviceVM` - Device ViewModel
- `LJ/SettingsVM` - Settings ViewModel

## 🎨 UI Flow

```
Splash (1.5s)
    ↓
Login (IP, User ID, Password)
    ↓
Dashboard (Background + Connect button)
    ↓
Scan (Animated BT icon + Device list)
    ↓
Connected (Success screen)
    ↓
Tabs (Home | Measure | Settings)
```

## 🔧 Configuration

### Change Theme Colors

Edit `ui/theme/Color.kt`:
```kotlin
val LongJumpGreen = Color(0xFF006400) // Change this
```

### Adjust Scan Duration

Edit `bt/BleClient.kt` or `bt/SppClient.kt`:
```kotlin
// Default is continuous until stopped
// Add timeout if needed
```

### Modify Protocol Timeout

Edit `protocol/MtBridge.kt`:
```kotlin
protocol?.setTimeout(5000) // milliseconds
```

## 🐛 Troubleshooting

### Bluetooth Not Working
- Ensure Bluetooth is enabled on device
- Grant all permissions
- Check device is in pairing mode
- Try restarting Bluetooth

### Device Not Found
- Ensure device name contains "Bosch", "GLM", or "PLR"
- Check device is powered on
- Move closer to device
- Try Classic scan if BLE fails

### Connection Fails
- Check device is not connected to another app
- Restart device
- Clear app data and retry
- Check Logcat for errors

### Build Errors
- Sync Gradle files
- Clean project: `./gradlew clean`
- Invalidate caches in Android Studio
- Ensure Java 8+ is configured

## 📦 Dependencies

```gradle
// Compose
androidx.compose:compose-bom:2024.02.02

// Navigation
androidx.navigation:navigation-compose:2.7.7

// ViewModel
androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0

// Permissions
com.google.accompanist:accompanist-permissions:0.32.0

// Bosch MT Protocol (local module)
project(':bosch-mtprotocol')
```

## 🔐 Security Notes

- Credentials are stored in SharedPreferences (unencrypted)
- For production, use EncryptedSharedPreferences
- Bluetooth connections are not encrypted by default
- Consider adding certificate pinning for production

## 📄 License

[Add your license here]

## 👥 Contributors

[Add contributors here]

## 📞 Support

For issues or questions:
- Check Logcat logs with `LJ/` filter
- Review troubleshooting section
- Contact development team

---

**Version:** 1.0.0  
**Min SDK:** 26 (Android 8.0)  
**Target SDK:** 34 (Android 14)  
**Package:** com.cognitech.longjump
