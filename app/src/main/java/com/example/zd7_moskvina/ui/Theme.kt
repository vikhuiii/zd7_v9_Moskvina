package com.example.zd7_moskvina.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Colors = lightColorScheme(
    primary = Color(0xFF1B5E8C),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3E6F5),
    onPrimaryContainer = Color(0xFF0B2E45),
    secondary = Color(0xFF2E7D32),
    background = Color(0xFFF7F9FB),
    surface = Color(0xFFFFFFFF)
)

@Composable
fun UniTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
