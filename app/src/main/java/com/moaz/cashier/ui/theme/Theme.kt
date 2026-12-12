package com.moaz.cashier.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Cashier brand theme, per the approved UI/UX spec
 * (cashier-ui-ux-spec.md) and the official app logo sent by the owner:
 * deep blue #0B3C8C primary, logo blue #0E7FE0 accent, cyan #22C3EE
 * secondary accent, white background, black dark theme (like the logo
 * background). Dark follows the system by default with a manual override
 * in Settings.
 */
object MzColors {
    val Primary = Color(0xFF0B3C8C)
    val Accent = Color(0xFF0E7FE0)
    val Cyan = Color(0xFF22C3EE)
    val Background = Color(0xFFFFFFFF)
    val CardSurface = Color(0xFFF4F8FC)
    val TextPrimary = Color(0xFF1A1A1A)
    val TextSecondary = Color(0xFF6B7280)
    val Success = Color(0xFF16A34A)
    val Warning = Color(0xFFD97706)
    val Danger = Color(0xFFDC2626)
    val DarkBackground = Color(0xFF000000)
    val DarkCard = Color(0xFF141A22)
}

private val LightColors = lightColorScheme(
    primary = MzColors.Primary,
    onPrimary = Color.White,
    secondary = MzColors.Accent,
    onSecondary = Color.White,
    tertiary = MzColors.Cyan,
    background = MzColors.Background,
    onBackground = MzColors.TextPrimary,
    surface = MzColors.Background,
    onSurface = MzColors.TextPrimary,
    surfaceVariant = MzColors.CardSurface,
    onSurfaceVariant = MzColors.TextSecondary,
    primaryContainer = MzColors.CardSurface,
    onPrimaryContainer = MzColors.TextPrimary,
    secondaryContainer = Color(0xFFDBEAFE),
    onSecondaryContainer = MzColors.TextPrimary,
    error = MzColors.Danger,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = MzColors.Danger,
    outline = Color(0xFFD1D5DB)
)

private val DarkColors = darkColorScheme(
    primary = MzColors.Cyan,
    onPrimary = Color.Black,
    secondary = MzColors.Accent,
    onSecondary = Color.White,
    tertiary = MzColors.Cyan,
    background = MzColors.DarkBackground,
    onBackground = Color(0xFFF3F4F6),
    surface = MzColors.DarkCard,
    onSurface = Color(0xFFF3F4F6),
    surfaceVariant = Color(0xFF1C2530),
    onSurfaceVariant = Color(0xFF9CA3AF),
    primaryContainer = MzColors.DarkCard,
    onPrimaryContainer = Color(0xFFF3F4F6),
    secondaryContainer = Color(0xFF0B2A52),
    onSecondaryContainer = Color(0xFFDBEAFE),
    error = Color(0xFFF87171),
    onError = Color.Black,
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFCA5A5),
    outline = Color(0xFF4B5563)
)

/** Spec type scale: title 22sp bold, card titles 17sp, body 15sp, helper 13sp. */
private val CashierTypography = Typography(
    titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold),
    bodyLarge = TextStyle(fontSize = 15.sp),
    bodyMedium = TextStyle(fontSize = 15.sp),
    bodySmall = TextStyle(fontSize = 13.sp),
    labelLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold)
)

/** Spec shapes: cards 16dp, buttons/inputs 12dp. */
private val CashierShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(16.dp)
)

/** Large money amount style (spec: 28-34sp bold, tabular digits). */
val MoneyLargeStyle = TextStyle(
    fontSize = 30.sp,
    fontWeight = FontWeight.Bold,
    fontFeatureSettings = "tnum"
)

/** Money amount style for rows/cards (tabular digits). */
val MoneyStyle = TextStyle(
    fontSize = 15.sp,
    fontWeight = FontWeight.Bold,
    fontFeatureSettings = "tnum"
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Composable
fun CashierTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = CashierTypography,
        shapes = CashierShapes,
        content = content
    )
}
