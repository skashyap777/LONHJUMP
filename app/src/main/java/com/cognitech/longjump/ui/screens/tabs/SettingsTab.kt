package com.cognitech.longjump.ui.screens.tabs

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cognitech.longjump.vm.DeviceViewModel
import com.cognitech.longjump.vm.SettingsViewModel

@Composable
fun SettingsTab(
    deviceViewModel: DeviceViewModel = viewModel(),
    settingsViewModel: SettingsViewModel = viewModel()
) {
    val credentials by settingsViewModel.credentials.collectAsState()
    val deviceState by deviceViewModel.state.collectAsState()
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary
        )
        
        Spacer(Modifier.height(24.dp))
        
        // Saved Credentials Card
        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Icon(Icons.Default.Person, contentDescription = null)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "Saved Credentials",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                
                Spacer(Modifier.height(16.dp))
                Divider()
                Spacer(Modifier.height(16.dp))
                
                if (credentials != null) {
                    InfoRow("IP Address", credentials!!.ip)
                    InfoRow("User ID", credentials!!.userId)
                    InfoRow("Password", "••••••••")
                } else {
                    Text(
                        text = "No saved credentials",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        
        Spacer(Modifier.height(16.dp))
        
        // Device Actions
        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Device Actions",
                    style = MaterialTheme.typography.titleMedium
                )
                
                Spacer(Modifier.height(16.dp))
                
                // Disconnect Button
                Button(
                    onClick = { deviceViewModel.disconnect() },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = deviceState is DeviceViewModel.DeviceState.Connected,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Icon(Icons.Default.Logout, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Disconnect Device")
                }
                
                Spacer(Modifier.height(12.dp))
                
                // Forget Login Button
                OutlinedButton(
                    onClick = { settingsViewModel.clearCredentials() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Forget Login")
                }
            }
        }
        
        Spacer(Modifier.height(24.dp))
        
        // App Info
        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "App Information",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(16.dp))
                InfoRow("Version", "1.0.0")
                InfoRow("Package", "com.cognitech.longjump")
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
