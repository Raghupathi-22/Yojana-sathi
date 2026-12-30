package com.yojanasathi.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Teal = Color(0xFF0F766E)
val TealDark = Color(0xFF115E59)
val Amber = Color(0xFFF59E0B)
val Green = Color(0xFF15803D)
val Orange = Color(0xFFB45309)

private val colors = lightColorScheme(
    primary = Teal,
    onPrimary = Color.White,
    secondary = Amber,
    onSecondary = Color(0xFF1F2937),
    background = Color(0xFFF6F7F9),
    surface = Color.White,
)

@Composable
fun YojanaSathiTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, content = content)
}
