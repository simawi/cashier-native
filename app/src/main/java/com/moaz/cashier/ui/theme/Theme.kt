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
 * CASHIER by MZ design system.
 *
 * The palette is derived from the owner's official logo: deep blue,
 * logo blue and cyan on black. The light theme uses a very pale blue
 * canvas with white cards; the dark theme is intentionally black with
 * blue-tinted raised surfaces, matching the logo background.
 */
object MzColors {
    val Primary = Color(0xFF0B3C8C)
    val PrimaryDark = Color(0xFF062B66)
    val Accent = Color(0xFF0E7FE0)
    val Cyan = Color(0xFF22C3EE)
    val Background = Color(0xFFF6F9FC)
    val CardSurface = Color(0xFFFFFFFF)
    val SoftBlue = Color(0xFFEAF3FD)
    val SoftCyan = Color(0xFFE6F8FE)
    val TextPrimary = Color(0xFF101828)
    val TextSecondary = Color(0xFF667085)
    val Success = Color(0xFF15803D)
    val SuccessSoft = Color(0xFFDCFCE7)
    val Warning = Color(0xFFB45309)
    val WarningSoft = Color(0xFFFEF3C7)
    val Danger = Color(0xFFDC2626)
    val DangerSoft = Color(0xFFFEE2E2)
    val DarkBackground = Color(0xFF000000)
    val DarkCard = Color(0xFF141A22)
    val DarkRaised = Color(0xFF1C2530)
    val DarkOutline = Color(0xFF2B3948)
}

private val LightColors = lightColorScheme(
    primary = MzColors.Primary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEBFD),
    onPrimaryContainer = MzColors.PrimaryDark,
    secondary = MzColors.Accent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDFF1FE),
    onSecondaryContainer = Color(0xFF075985),
    tertiary = Color(0xFF0891B2),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCFFAFE),
    onTertiaryContainer = Color(0xFF155E75),
    background = MzColors.Background,
    onBackground = MzColors.TextPrimary,
    surface = MzColors.CardSurface,
    onSurface = MzColors.TextPrimary,
    surfaceVariant = Color(0xFFEDF3F8),
    onSurfaceVariant = MzColors.TextSecondary,
    surfaceTint = MzColors.Accent,
    inverseSurface = Color(0xFF101828),
    inverseOnSurface = Color.White,
    inversePrimary = Color(0xFF93C5FD),
    error = MzColors.Danger,
    onError = Color.White,
    errorContainer = MzColors.DangerSoft,
    onErrorContainer = Color(0xFF7F1D1D),
    outline = Color(0xFFB8C6D6),
    outlineVariant = Color(0xFFDCE6F0),
    scrim = Color(0xFF020617)
)

private val DarkColors = darkColorScheme(
    primary = MzColors.Cyan,
    onPrimary = Color(0xFF03263A),
    primaryContainer = Color(0xFF0B2A52),
    onPrimaryContainer = Color(0xFFDCEBFD),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF03263A),
    secondaryContainer = Color(0xFF0C3552),
    onSecondaryContainer = Color(0xFFDFF1FE),
    tertiary = MzColors.Cyan,
    onTertiary = Color(0xFF03263A),
    tertiaryContainer = Color(0xFF083344),
    onTertiaryContainer = Color(0xFFCFFAFE),
    background = MzColors.DarkBackground,
    onBackground = Color(0xFFF3F6FA),
    surface = MzColors.DarkCard,
    onSurface = Color(0xFFF3F6FA),
    surfaceVariant = MzColors.DarkRaised,
    onSurfaceVariant = Color(0xFFA8B6C5),
    surfaceTint = MzColors.Cyan,
    inverseSurface = Color(0xFFF3F6FA),
    inverseOnSurface = Color(0xFF101828),
    inversePrimary = MzColors.Primary,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFECACA),
    outline = Color(0xFF526579),
    outlineVariant = MzColors.DarkOutline,
    scrim = Color.Black
)

/**
 * Refined Arabic type scale. The bundled system Arabic font is used until a
 * licensed Arabic font asset is added; weights and line heights provide the
 * hierarchy consistently on every device.
 */
private val CashierTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 34.sp,
        lineHeight = 42.sp,
        fontWeight = FontWeight.Black
    ),
    headlineMedium = TextStyle(
        fontSize = 27.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Black
    ),
    headlineSmall = TextStyle(
        fontSize = 23.sp,
        lineHeight = 31.sp,
        fontWeight = FontWeight.Bold
    ),
    titleLarge = TextStyle(
        fontSize = 22.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold
    ),
    titleMedium = TextStyle(
        fontSize = 17.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Bold
    ),
    titleSmall = TextStyle(
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Bold
    ),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Bold
    ),
    labelMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Bold
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Bold
    )
)

/** Commercial, soft geometry: inputs 14dp, cards 18-22dp, sheets 28dp. */
private val CashierShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/** Large money amount style (28-34sp, tabular digits). */
val MoneyLargeStyle = TextStyle(
    fontSize = 30.sp,
    lineHeight = 38.sp,
    fontWeight = FontWeight.Black,
    fontFeatureSettings = "tnum"
)

/** Money amount style for rows/cards (tabular digits). */
val MoneyStyle = TextStyle(
    fontSize = 15.sp,
    lineHeight = 21.sp,
    fontWeight = FontWeight.Bold,
    fontFeatureSettings = "tnum"
)

/** Compact tabular number style for badges, quantities and chart labels. */
val NumberStyle = TextStyle(
    fontSize = 13.sp,
    lineHeight = 17.sp,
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
