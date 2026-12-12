package com.moaz.cashier.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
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

/** Expressive spacing scale (4dp grid). [screen] is the page gutter. */
object MzSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp
    val screen = 16.dp
}

/** Expressive corner scale: soft, generous rounding is part of the identity. */
object MzRadius {
    val xs = 10.dp
    val sm = 14.dp
    val md = 18.dp
    val lg = 24.dp
    val xl = 28.dp
    val pill = 999.dp
}

/** Tonal elevation steps; prefer tonal surfaces over deep shadows. */
object MzElevation {
    val none = 0.dp
    val card = 1.dp
    val raised = 3.dp
    val hero = 6.dp
}

/**
 * Motion tokens (millis). Springs give the expressive, physical feel for
 * press feedback and entrances; tweens suit fades and progress.
 */
object MzMotion {
    val fast = 150
    val medium = 300
    val slow = 500

    /** Playful but controlled spring for press-scale and pop-in. */
    fun expressiveSpring(): SpringSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    /** Calmer spring for layout/size changes. */
    fun gentleSpring(): SpringSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )
}

/**
 * Brand gradients from the logo colors. [hero] is the signature diagonal
 * deep-blue -> logo-blue -> cyan used on hero/dashboard surfaces.
 */
object MzGradients {
    fun hero(): Brush = Brush.linearGradient(
        colors = listOf(MzColors.Primary, MzColors.Accent, MzColors.Cyan),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )

    fun heroDark(): Brush = Brush.linearGradient(
        colors = listOf(MzColors.PrimaryDark, MzColors.Primary, Color(0xFF075985)),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )

    fun accent(): Brush = Brush.horizontalGradient(
        colors = listOf(MzColors.Accent, MzColors.Cyan)
    )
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
    scrim = Color(0xFF020617),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFE4EDF5),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F6FB),
    surfaceContainer = Color(0xFFEBF2F9),
    surfaceContainerHigh = Color(0xFFE3EDF6),
    surfaceContainerHighest = Color(0xFFD9E6F2)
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
    scrim = Color.Black,
    surfaceBright = Color(0xFF26313F),
    surfaceDim = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0E141C),
    surfaceContainer = MzColors.DarkCard,
    surfaceContainerHigh = MzColors.DarkRaised,
    surfaceContainerHighest = Color(0xFF26313F)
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

/** Expressive geometry: chips 12dp, inputs 16-20dp, cards 26dp, sheets 32dp. */
private val CashierShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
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
    // Status/navigation bar icons must contrast with the app background:
    // dark icons on the light theme, light icons on the black dark theme.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = CashierTypography,
        shapes = CashierShapes,
        content = content
    )
}
