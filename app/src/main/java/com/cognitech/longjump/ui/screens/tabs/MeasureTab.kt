package com.cognitech.longjump.ui.screens.tabs

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cognitech.longjump.protocol.MeasureMode
import com.cognitech.longjump.vm.DeviceViewModel

@Composable
fun MeasureTab(viewModel: DeviceViewModel = viewModel()) {
    val state by viewModel.state.collectAsState()
    val lastMeasurement by viewModel.lastMeasurement.collectAsState()
    val isLaserOn by viewModel.isLaserOn.collectAsState()
    
    val isConnected = state is DeviceViewModel.DeviceState.Connected
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Measurement",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary
        )
        
        Spacer(Modifier.height(32.dp))
        
        // Live Measurement Display
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (lastMeasurement != null) {
                        Text(
                            text = "${lastMeasurement!!.distance}",
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = lastMeasurement!!.unit,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Battery: ${lastMeasurement!!.battery}%",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        Text(
                            text = "-- --",
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "No measurement",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
        
        Spacer(Modifier.height(32.dp))
        
        // Control Buttons
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Trigger Measurement Button
            Button(
                onClick = { viewModel.triggerMeasurement() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                enabled = isConnected
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Trigger Measurement")
            }
            
            // Laser On/Off Button
            Button(
                onClick = { viewModel.toggleLaser() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                enabled = isConnected,
                colors = if (isLaserOn) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                } else {
                    ButtonDefaults.buttonColors()
                }
            ) {
                Icon(Icons.Default.FlashlightOn, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (isLaserOn) "Laser OFF" else "Laser ON")
            }
            
            // Change Mode Button
            Button(
                onClick = { viewModel.changeMode(MeasureMode.SINGLE) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                enabled = isConnected
            ) {
                Icon(Icons.Default.SwapHoriz, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Change Mode")
            }
        }
        
        if (!isConnected) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Device not connected",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}
