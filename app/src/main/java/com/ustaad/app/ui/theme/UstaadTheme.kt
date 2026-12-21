package com.ustaad.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Baize = Color(0xFF061F18)
val DeepGreen = Color(0xFF092B20)
val CardGreen = Color(0xFF103A2B)
val Gold = Color(0xFFD8B66A)
val Champagne = Color(0xFFF1D99A)
val Ivory = Color(0xFFF7F1E3)
val Muted = Color(0xFFB5C1B9)
val ActiveGreen = Color(0xFF267A4D)

@Composable
fun UstaadTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Gold, onPrimary = Baize,
            secondary = Champagne, background = Baize,
            surface = DeepGreen, onSurface = Ivory,
            onBackground = Ivory, error = Color(0xFFC94A4A)
        ),
        content = content
    )
}
