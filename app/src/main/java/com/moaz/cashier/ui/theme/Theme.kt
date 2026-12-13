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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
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
    // v1.11.0 owner reference style: teal primary, dark navy bars/hero,
    // pale mint-grey canvas, white cards, colourful filled icons.
    val Primary = Color(0xFF0E9488)
    val PrimaryDark = Color(0xFF0B2A4A)
    val Navy = Color(0xFF0B2A4A)
    val NavyDeep = Color(0xFF071E36)
    val Teal = Color(0xFF12A594)
    val Accent = Color(0xFF1E88E5)
    val Cyan = Color(0xFF2DD4BF)
    val IconBlue = Color(0xFF1E88E5)
    val IconTeal = Color(0xFF12A594)
    val IconOrange = Color(0xFFF59E0B)
    val IconPurple = Color(0xFF8B5CF6)
    val Background = Color(0xFFF2F7F7)
    val CardSurface = Color(0xFFFFFFFF)
    val SoftBlue = Color(0xFFE0F2F1)
    val SoftCyan = Color(0xFFE6FAF7)
    val TextPrimary = Color(0xFF101828)
    val TextSecondary = Color(0xFF667085)
    val Success = Color(0xFF15803D)
    val SuccessSoft = Color(0xFFDCFCE7)
    val Warning = Color(0xFFB45309)
    val WarningSoft = Color(0xFFFEF3C7)
    val Danger = Color(0xFFDC2626)
    val DangerSoft = Color(0xFFFEE2E2)
    val DarkBackground = Color(0xFF07131F)
    val DarkCard = Color(0xFF10202F)
    val DarkRaised = Color(0xFF16293A)
    val DarkOutline = Color(0xFF274155)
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
        colors = listOf(MzColors.NavyDeep, MzColors.Navy, Color(0xFF0E5E63)),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )

    fun heroDark(): Brush = Brush.linearGradient(
        colors = listOf(MzColors.NavyDeep, MzColors.Navy, Color(0xFF0B4F57)),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )

    fun accent(): Brush = Brush.horizontalGradient(
        colors = listOf(MzColors.Teal, MzColors.Cyan)
    )
}

private val LightColors = lightColorScheme(
    primary = MzColors.Primary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCF2EC),
    onPrimaryContainer = MzColors.PrimaryDark,
    secondary = MzColors.Accent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD7F3EE),
    onSecondaryContainer = Color(0xFF0B5E57),
    tertiary = Color(0xFF0E9488),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCFFAFE),
    onTertiaryContainer = Color(0xFF155E75),
    background = MzColors.Background,
    onBackground = MzColors.TextPrimary,
    surface = MzColors.CardSurface,
    onSurface = MzColors.TextPrimary,
    surfaceVariant = Color(0xFFE8F1F1),
    onSurfaceVariant = MzColors.TextSecondary,
    surfaceTint = MzColors.Teal,
    inverseSurface = MzColors.Navy,
    inverseOnSurface = Color.White,
    inversePrimary = Color(0xFF93C5FD),
    error = MzColors.Danger,
    onError = Color.White,
    errorContainer = MzColors.DangerSoft,
    onErrorContainer = Color(0xFF7F1D1D),
    outline = Color(0xFFA9C4C2),
    outlineVariant = Color(0xFFDDEBEA),
    scrim = Color(0xFF020617),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFE2EDED),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEFF6F6),
    surfaceContainer = Color(0xFFE7F1F1),
    surfaceContainerHigh = Color(0xFFDFECEC),
    surfaceContainerHighest = Color(0xFFD3E6E5)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF2DD4BF),
    onPrimary = Color(0xFF03263A),
    primaryContainer = Color(0xFF0B3B3A),
    onPrimaryContainer = Color(0xFFDCEBFD),
    secondary = Color(0xFF5EEAD4),
    onSecondary = Color(0xFF03263A),
    secondaryContainer = Color(0xFF0E3A3F),
    onSecondaryContainer = Color(0xFFCCFBF1),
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
    surfaceBright = Color(0xFF1D3448),
    surfaceDim = Color(0xFF07131F),
    surfaceContainerLowest = Color(0xFF050E18),
    surfaceContainerLow = Color(0xFF0C1B29),
    surfaceContainer = MzColors.DarkCard,
    surfaceContainerHigh = MzColors.DarkRaised,
    surfaceContainerHighest = Color(0xFF1D3448)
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

/** Ready style presets the user picks by mood (v1.12.0). */
enum class StylePreset {
    TEAL, ROYAL_BLUE, PURPLE, WARM_ORANGE, EMERALD,
    BURGUNDY, GOLD, DARK
}

enum class FontScaleOption(val factor: Float) {
    SMALL(0.9f), MEDIUM(1f), LARGE(1.12f)
}

enum class IconScaleOption(val factor: Float) {
    SMALL(0.85f), MEDIUM(1f), LARGE(1.2f)
}

enum class DisplayDensity(val factor: Float) { COMPACT(0.72f), COMFORTABLE(1f) }

enum class CardShapeOption { ROUNDED, SHARP }

enum class DashboardLayout { KPI_FIRST, SALES_FIRST, COMPACT }

data class AppearanceSettings(
    val preset: StylePreset = StylePreset.TEAL,
    val fontScale: FontScaleOption = FontScaleOption.MEDIUM,
    val iconScale: IconScaleOption = IconScaleOption.MEDIUM,
    val density: DisplayDensity = DisplayDensity.COMFORTABLE,
    val cardShape: CardShapeOption = CardShapeOption.ROUNDED,
    val dashboardLayout: DashboardLayout = DashboardLayout.KPI_FIRST
)

/** Icon size multiplier chosen in Settings; shared components read it. */
val LocalIconScale = staticCompositionLocalOf { 1f }

/** Spacing multiplier for compact/comfortable display density. */
val LocalDensityScale = staticCompositionLocalOf { 1f }

/** Top-bar colour of the chosen preset. */
val LocalTopBarColor = staticCompositionLocalOf { MzColors.Navy }

private data class PresetPalette(
    val primary: Color,
    val primaryDarkMode: Color,
    val accent: Color,
    val container: Color,
    val onContainer: Color,
    val background: Color,
    val topBar: Color
)

private fun paletteOf(preset: StylePreset): PresetPalette = when (preset) {
    StylePreset.TEAL -> PresetPalette(
        MzColors.Primary, Color(0xFF2DD4BF), MzColors.Accent,
        Color(0xFFCCF2EC), Color(0xFF0B5E57), MzColors.Background, MzColors.Navy
    )
    StylePreset.ROYAL_BLUE -> PresetPalette(
        Color(0xFF1D4ED8), Color(0xFF93C5FD), Color(0xFF0EA5E9),
        Color(0xFFDBEAFE), Color(0xFF1E3A8A), Color(0xFFF3F6FC), Color(0xFF0A1F44)
    )
    StylePreset.PURPLE -> PresetPalette(
        Color(0xFF7C3AED), Color(0xFFC4B5FD), Color(0xFFDB2777),
        Color(0xFFEDE9FE), Color(0xFF4C1D95), Color(0xFFF7F4FC), Color(0xFF2E1065)
    )
    StylePreset.WARM_ORANGE -> PresetPalette(
        Color(0xFFEA580C), Color(0xFFFDBA74), Color(0xFFF59E0B),
        Color(0xFFFFEDD5), Color(0xFF7C2D12), Color(0xFFFCF6F0), Color(0xFF431407)
    )
    StylePreset.EMERALD -> PresetPalette(
        Color(0xFF047857), Color(0xFF6EE7B7), Color(0xFF10B981),
        Color(0xFFD1FAE5), Color(0xFF064E3B), Color(0xFFF2F8F5), Color(0xFF052E22)
    )
    StylePreset.BURGUNDY -> PresetPalette(
        Color(0xFF991B1B), Color(0xFFFCA5A5), Color(0xFFDC2626),
        Color(0xFFFEE2E2), Color(0xFF7F1D1D), Color(0xFFFBF4F4), Color(0xFF450A0A)
    )
    StylePreset.GOLD -> PresetPalette(
        Color(0xFFB45309), Color(0xFFFCD34D), Color(0xFFF59E0B),
        Color(0xFFFEF3C7), Color(0xFF78350F), Color(0xFFFCF8EF), Color(0xFF451A03)
    )
    StylePreset.DARK -> PresetPalette(
        Color(0xFF2DD4BF), Color(0xFF2DD4BF), MzColors.Cyan,
        Color(0xFF0B3B3A), Color(0xFFCCFBF1), MzColors.DarkBackground, Color.Black
    )
}

/** Swatch colours for the preset picker preview in Settings. */
fun presetSwatches(preset: StylePreset): List<Color> {
    val palette = paletteOf(preset)
    return listOf(palette.topBar, palette.primary, palette.accent)
}

private fun scaledTypography(factor: Float): Typography {
    if (factor == 1f) return CashierTypography
    fun TextStyle.scaled(): TextStyle = copy(
        fontSize = fontSize * factor,
        lineHeight = lineHeight * factor
    )
    val t = CashierTypography
    return Typography(
        displayLarge = t.displayLarge.scaled(),
        displayMedium = t.displayMedium.scaled(),
        displaySmall = t.displaySmall.scaled(),
        headlineLarge = t.headlineLarge.scaled(),
        headlineMedium = t.headlineMedium.scaled(),
        headlineSmall = t.headlineSmall.scaled(),
        titleLarge = t.titleLarge.scaled(),
        titleMedium = t.titleMedium.scaled(),
        titleSmall = t.titleSmall.scaled(),
        bodyLarge = t.bodyLarge.scaled(),
        bodyMedium = t.bodyMedium.scaled(),
        bodySmall = t.bodySmall.scaled(),
        labelLarge = t.labelLarge.scaled(),
        labelMedium = t.labelMedium.scaled(),
        labelSmall = t.labelSmall.scaled()
    )
}

@Composable
fun CashierTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    appearance: AppearanceSettings = AppearanceSettings(),
    content: @Composable () -> Unit
) {
    val palette = paletteOf(appearance.preset)
    val darkTheme = appearance.preset == StylePreset.DARK || when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = false // dark top bar
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    val base = if (darkTheme) DarkColors else LightColors
    val scheme = base.copy(
        primary = if (darkTheme) palette.primaryDarkMode else palette.primary,
        onPrimary = if (darkTheme) Color(0xFF101828) else Color.White,
        primaryContainer = palette.container,
        onPrimaryContainer = palette.onContainer,
        secondary = palette.accent,
        secondaryContainer = palette.container,
        onSecondaryContainer = palette.onContainer,
        tertiary = if (darkTheme) palette.primaryDarkMode else palette.primary,
        background = if (darkTheme) base.background else palette.background,
        surfaceTint = palette.primary,
        inverseSurface = palette.topBar
    )
    CompositionLocalProvider(
        LocalIconScale provides appearance.iconScale.factor,
        LocalDensityScale provides appearance.density.factor,
        LocalTopBarColor provides palette.topBar
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = scaledTypography(appearance.fontScale.factor),
            shapes = if (appearance.cardShape == CardShapeOption.SHARP) {
                Shapes(
                    extraSmall = RoundedCornerShape(4.dp),
                    small = RoundedCornerShape(6.dp),
                    medium = RoundedCornerShape(8.dp),
                    large = RoundedCornerShape(10.dp),
                    extraLarge = RoundedCornerShape(12.dp)
                )
            } else {
                CashierShapes
            },
            content = content
        )
    }
}
