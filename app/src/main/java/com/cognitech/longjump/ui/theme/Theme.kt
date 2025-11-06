package com.cognitech.longjump.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable

private val DarkScheme = darkColorScheme(
    primary = LongJumpGreen,
    secondary = LongJumpGreen,
    background = SurfaceDark,
    surface = SurfaceDark
)

@Composable
fun LongJumpTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkScheme,
        typography = Typography,
        content = content
    )
}
