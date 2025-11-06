package com.cognitech.longjump.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

import com.cognitech.longjump.R

@Composable
fun DashboardScreen(onConnect: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Background gradient (replacing welcome_bg drawable)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF001A00), // Dark green start
                            Color(0xFF003300), // Middle green
                            Color(0xFF006400)  // Primary green end
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                    )
                )
        )
        
        // Connect button at bottom
        Button(
            onClick = onConnect,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(24.dp)
                .fillMaxWidth(0.7f)
                .height(56.dp)
        ) {
            Text("Connect", style = MaterialTheme.typography.titleMedium)
        }
    }
}