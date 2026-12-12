package com.moaz.cashier.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val TealPrimary = Color(0xFF0F766E)
private val TealDark = Color(0xFF115E59)
private val OrangeAccent = Color(0xFFEA7A1F)
private val BackgroundLight = Color(0xFFF6F7F9)
private val SurfaceLight = Color(0xFFFFFFFF)

private val LightColors = lightColorScheme(
    primary = TealPrimary,
    onPrimary = Color.White,
    secondary = OrangeAccent,
    onSecondary = Color.White,
    background = BackgroundLight,
    surface = SurfaceLight,
    onBackground = Color(0xFF1A1C1E),
    onSurface = Color(0xFF1A1C1E)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF2DD4BF),
    onPrimary = Color(0xFF042F2E),
    secondary = OrangeAccent,
    onSecondary = Color.White,
    background = Color(0xFF111417),
    surface = Color(0xFF1C1F24),
    onBackground = Color(0xFFE6E8EA),
    onSurface = Color(0xFFE6E8EA)
)

@Composable
fun CashierTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
