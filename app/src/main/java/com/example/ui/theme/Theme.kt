package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val MayaDarkColorScheme =
  darkColorScheme(
    primary = NeonPurple,
    secondary = NeonBlue,
    tertiary = StatusSuccess,
    background = BackgroundTop,
    surface = BackgroundBottom,
    surfaceVariant = GlassCardFill,
    onPrimary = TextPrimary,
    onSecondary = TextPrimary,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary,
    error = StatusError,
    onError = TextPrimary,
  )

@Composable
fun MayaTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = MayaDarkColorScheme,
    typography = Typography,
    content = content,
  )
}
