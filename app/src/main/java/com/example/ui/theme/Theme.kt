package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val SonajaDarkColorScheme =
  darkColorScheme(
    primary = WarmGold,
    onPrimary = MidnightNavy,
    secondary = CrimsonRed,
    onSecondary = SnowWhite,
    tertiary = BambooSage,
    onTertiary = PineShadow,
    background = MidnightNavy,
    onBackground = SnowWhite,
    surface = MidnightDeep,
    onSurface = SnowWhite,
    surfaceVariant = PineShadow,
    onSurfaceVariant = MistSilver,
  )

@Composable
fun SonajaTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = SonajaDarkColorScheme,
    typography = SonajaTypography,
    content = content,
  )
}
