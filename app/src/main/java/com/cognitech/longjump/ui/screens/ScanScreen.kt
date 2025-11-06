package com.cognitech.longjump.ui.screens

import android.Manifest
import android.os.Build
import androidx.compose.animation.core.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cognitech.longjump.vm.ScanViewModel
import com.cognitech.longjump.bt.DiscoveredDevice
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.rememberMultiplePermissionsState

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun ScanScreen(
    onConnected: () -> Unit,
    onBack: () -> Unit,
    viewModel: ScanViewModel = viewModel()
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsState()
    
    // Request permissions
    val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        listOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.ACCESS_FINE_LOCATION
        )
    } else {
        listOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    }
    
    val permissionsState = rememberMultiplePermissionsState(permissions)
    
    LaunchedEffect(Unit) {
        if (!permissionsState.allPermissionsGranted) {
            permissionsState.launchMultiplePermissionRequest()
        } else {
            viewModel.startScan(context)
        }
    }
    
    LaunchedEffect(permissionsState.allPermissionsGranted) {
        if (permissionsState.allPermissionsGranted) {
            viewModel.startScan(context)
        }
    }
    
    // Navigate on connection success
    LaunchedEffect(state) {
        if (state is ScanViewModel.ScanState.Connected) {
            onConnected()
        }
    }
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Header with animated Bluetooth icon
        ScanHeader(
            isScanning = state is ScanViewModel.ScanState.Scanning,
            onToggleScan = {
                if (state is ScanViewModel.ScanState.Scanning) {
                    viewModel.stopScan()
                } else {
                    viewModel.startScan(context)
                }
            }
        )
        
        Spacer(Modifier.height(16.dp))
        
        when (val currentState = state) {
            is ScanViewModel.ScanState.Idle -> {
                EmptyState("Tap 'Scan' to discover devices")
            }
            is ScanViewModel.ScanState.Scanning -> {
                if (currentState.devices.isEmpty()) {
                    EmptyState("Searching for devices...")
                } else {
                    DeviceList(
                        devices = currentState.devices,
                        onDeviceClick = { device ->
                            viewModel.connectToDevice(device, context)
                        }
                    )
                }
            }
            is ScanViewModel.ScanState.Discovered -> {
                DeviceList(
                    devices = currentState.devices,
                    onDeviceClick = { device ->
                        viewModel.connectToDevice(device, context)
                    }
                )
            }
            is ScanViewModel.ScanState.Connecting -> {
                ConnectingState(currentState.device.name ?: "Unknown Device")
            }
            is ScanViewModel.ScanState.Connected -> {
                // Will navigate away
            }
            is ScanViewModel.ScanState.Failed -> {
                ErrorState(currentState.message) {
                    viewModel.startScan(context)
                }
            }
        }
    }
}

@Composable
private fun ScanHeader(isScanning: Boolean, onToggleScan: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AnimatedBluetoothIcon(isScanning)
            Spacer(Modifier.width(12.dp))
            Text(
                text = if (isScanning) "Scanning..." else "Tap a device to connect",
                style = MaterialTheme.typography.titleMedium
            )
        }
        TextButton(onClick = onToggleScan) {
            Text(if (isScanning) "Stop" else "Scan")
        }
    }
}

@Composable
private fun AnimatedBluetoothIcon(isAnimating: Boolean) {
    val infiniteTransition = rememberInfiniteTransition(label = "bluetooth")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = if (isAnimating) 360f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )
    
    Icon(
        imageVector = Icons.Default.Bluetooth,
        contentDescription = "Bluetooth",
        modifier = Modifier
            .size(32.dp)
            .rotate(if (isAnimating) rotation else 0f),
        tint = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun DeviceList(devices: List<DiscoveredDevice>, onDeviceClick: (DiscoveredDevice) -> Unit) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(devices) { device ->
            DeviceCard(device, onDeviceClick)
        }
    }
}

@Composable
private fun DeviceCard(device: DiscoveredDevice, onClick: (DiscoveredDevice) -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick(device) }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = device.name ?: "Unknown Device",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${device.address} • ${device.type.name}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EmptyState(message: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ConnectingState(deviceName: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(Modifier.height(16.dp))
            Text("Connecting to $deviceName...")
        }
    }
}

@Composable
private fun ErrorState(message: String, onRetry: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Error: $message",
                color = MaterialTheme.colorScheme.error
            )
            Spacer(Modifier.height(16.dp))
            Button(onClick = onRetry) {
                Text("Retry")
            }
        }
    }
}
