package com.moaz.cashier.ui.components

import com.moaz.cashier.ui.tr
import com.moaz.cashier.ui.displaySymbol
import com.moaz.cashier.ui.trf

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.moaz.cashier.R
import com.moaz.cashier.money.CurrencyInfo
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.ui.theme.LocalDensityScale
import com.moaz.cashier.ui.theme.LocalIconScale
import com.moaz.cashier.ui.theme.MoneyStyle
import com.moaz.cashier.ui.theme.MzColors
import com.moaz.cashier.ui.theme.MzElevation
import com.moaz.cashier.ui.theme.MzGradients
import com.moaz.cashier.ui.theme.MzMotion
import com.moaz.cashier.ui.theme.MzRadius
import com.moaz.cashier.ui.theme.MzSpacing
import com.moaz.cashier.ui.theme.NumberStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Returns [color] adjusted so small semantic text/icons (success green,
 * warning amber, danger red, deep logo blue) stay readable on the current
 * theme surface. The brand palette was picked for light surfaces; on the
 * black dark theme those same colors fall below usable contrast, so they
 * are lightened toward white. Colors that are already light (e.g. white
 * pills on the dashboard hero gradient) pass through unchanged when
 * [onDarkBackground] is set.
 */
@Composable
fun readableSemanticColor(
    color: Color,
    onDarkBackground: Boolean = false
): Color {
    if (color == Color.Unspecified) return color
    val surfaceIsDark =
        onDarkBackground || MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return if (surfaceIsDark && color.luminance() < 0.35f) {
        lerp(color, Color.White, 0.45f)
    } else {
        color
    }
}

/** Expressive press feedback: a gentle spring scale-down while pressed. */
@Composable
private fun rememberPressScale(interactionSource: MutableInteractionSource): Float {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = MzMotion.expressiveSpring(),
        label = "pressScale"
    )
    return scale
}


/**
 * Keyboard-safe editor sheet (v1.10.9). Material3 ModalBottomSheet in
 * this Compose version does not deliver IME insets to its content, so
 * the keyboard covered the phone field and save button in editors.
 * This Dialog keeps the default decor fitting (opting out offset
 * touch targets on the owner's device, 2026-12-15), applies
 * imePadding to the whole sheet, scrolls the fields and keeps
 * [footer] (save / cancel) pinned above the keyboard. A null
 * [footer] renders nothing at all — no dead padding column.
 */
@Composable
fun EditorSheet(
    onDismissRequest: () -> Unit,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        // Default decor fitting: the dialog window stays inside the
        // system bars, so touch targets line up with what is drawn.
        // The sheet height is still capped below the status-bar
        // inset when one is reported, and the sheet column below
        // applies ime + navigation-bar padding so the footer stays
        // above keyboard/gesture bar.
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
        ) {
            val density = androidx.compose.ui.platform.LocalDensity.current
            val statusBarTop = with(density) {
                WindowInsets.statusBars.getTop(density).toDp()
            }
            val maxSheetHeight =
                ((maxHeight - statusBarTop) * 0.96f)
                    .coerceAtLeast(0.dp)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onDismissRequest() }
            )
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxSheetHeight)
                    .clickable(
                        interactionSource = remember {
                            MutableInteractionSource()
                        },
                        indication = null
                    ) {},
                shape = RoundedCornerShape(
                    topStart = MzRadius.xl,
                    topEnd = MzRadius.xl
                ),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = MzElevation.hero
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding()
                        .navigationBarsPadding()
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(top = 10.dp, bottom = 2.dp)
                            .size(width = 44.dp, height = 5.dp)
                            .clip(RoundedCornerShape(MzRadius.pill))
                            .background(
                                MaterialTheme.colorScheme.outlineVariant
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(start = 20.dp, end = 20.dp, top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        content = content
                    )
                    if (footer != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = 20.dp, end = 20.dp,
                                    top = 12.dp, bottom = 20.dp
                                ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            content = footer
                        )
                    }
                }
            }
        }
    }
}

/** Money with the currency symbol always visible and tabular digits. */
@Composable
fun MoneyText(
    minor: Long,
    currency: CurrencyInfo,
    modifier: Modifier = Modifier,
    style: TextStyle = MoneyStyle,
    color: Color = Color.Unspecified,
    maxLines: Int = 1,
    textAlign: TextAlign = TextAlign.Unspecified
) {
    val text = MoneyMath.format(minor, currency)
    // Long amounts shrink instead of ellipsizing digits away: a
    // clipped amount is worse than a slightly smaller one. This
    // applies at every text size (small report rows included),
    // with an 11sp floor so the amount stays readable; callers
    // that can wrap pass maxLines = 2 as well.
    val baseSize = style.fontSize.value
    val factor = when {
        text.length > 22 -> 0.68f
        text.length > 18 -> 0.78f
        text.length > 14 -> 0.88f
        else -> 1f
    }
    val adjustedStyle =
        if (factor < 1f && baseSize.isFinite() && baseSize > 11f) {
            val target = (baseSize * factor).coerceAtLeast(11f)
            val ratio = target / baseSize
            style.copy(
                fontSize = target.sp,
                lineHeight = if (style.lineHeight.value.isFinite()) {
                    (style.lineHeight.value * ratio).sp
                } else {
                    style.lineHeight
                }
            )
        } else {
            style
        }
    Text(
        // Bidi isolates keep "-1,200 symbol" in order inside RTL text.
        text = "\u2066" + text + "\u2069",
        modifier = modifier,
        style = adjustedStyle,
        color = readableSemanticColor(color),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        textAlign = textAlign
    )
}

/**
 * The standard raised surface used across CASHIER by MZ. A hairline border
 * plus a very soft shadow keeps cards crisp in light mode and defined on
 * the black dark background.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val colors = CardDefaults.cardColors(containerColor = containerColor)
    val elevation = CardDefaults.cardElevation(
        defaultElevation = MzElevation.card,
        pressedElevation = MzElevation.none
    )
    val border = BorderStroke(
        1.dp,
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    )
    val shape = MaterialTheme.shapes.large
    val densityScale = LocalDensityScale.current
    val scaledPadding = PaddingValues(
        start = contentPadding.calculateStartPadding(
            androidx.compose.ui.platform.LocalLayoutDirection.current
        ) * densityScale,
        end = contentPadding.calculateEndPadding(
            androidx.compose.ui.platform.LocalLayoutDirection.current
        ) * densityScale,
        top = contentPadding.calculateTopPadding() * densityScale,
        bottom = contentPadding.calculateBottomPadding() * densityScale
    )
    if (onClick == null) {
        Card(
            modifier = modifier,
            shape = shape,
            colors = colors,
            elevation = elevation,
            border = border
        ) {
            Column(modifier = Modifier.padding(scaledPadding)) { content() }
        }
    } else {
        val interactionSource = remember { MutableInteractionSource() }
        val scale = rememberPressScale(interactionSource)
        Card(
            onClick = onClick,
            modifier = modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
            shape = shape,
            colors = colors,
            elevation = elevation,
            border = border,
            interactionSource = interactionSource
        ) {
            Column(modifier = Modifier.padding(scaledPadding)) { content() }
        }
    }
}

/** Page title with a quiet supporting line and an optional trailing action. */
@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(5.dp)
                .fillMaxHeight()
                .heightIn(min = 38.dp)
                .clip(RoundedCornerShape(MzRadius.pill))
                .background(MzGradients.accent())
        )
        Spacer(modifier = Modifier.width(MzSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(MzSpacing.xs))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailing?.invoke()
    }
}

/** Section title used inside dashboard, reports and settings. */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            Box(
                modifier = Modifier
                    .widthIn(max = 180.dp)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(MzRadius.pill))
                    .background(
                        MaterialTheme.colorScheme.secondaryContainer
                            .copy(alpha = 0.65f)
                    )
                    .clickable(onClick = onAction)
                    .padding(horizontal = MzSpacing.md, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Rounded search field with a clear action and a comfortable touch target. */
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().heightIn(min = if (compact) 46.dp else 60.dp),
        textStyle = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
        placeholder = {
            Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        leadingIcon = {
            Icon(
                Icons.Filled.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        trailingIcon = if (value.isNotEmpty()) {
            {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Filled.Close, contentDescription = tr("مسح البحث"))
                }
            }
        } else {
            null
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        shape = RoundedCornerShape(MzRadius.lg),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
        )
    )
}

/** Consistent form-field styling for dialogs and bottom sheets. */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    leadingIcon: ImageVector? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    isError: Boolean = false,
    supportingText: String? = null,
    singleLine: Boolean = true,
    enabled: Boolean = true
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        placeholder = placeholder?.let {
            { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        },
        leadingIcon = leadingIcon?.let {
            { Icon(it, contentDescription = null) }
        },
        trailingIcon = trailingIcon,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        isError = isError,
        supportingText = supportingText?.let { { Text(it) } },
        singleLine = singleLine,
        shape = RoundedCornerShape(MzRadius.md),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            // Disabled fields must stay legible (e.g. while a login or a
            // sale is in flight), not fade into the card.
            disabledContainerColor =
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            disabledTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
            disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            disabledPlaceholderColor =
                MaterialTheme.colorScheme.onSurfaceVariant,
            disabledBorderColor = MaterialTheme.colorScheme.outlineVariant,
            disabledLeadingIconColor =
                MaterialTheme.colorScheme.onSurfaceVariant,
            disabledTrailingIconColor =
                MaterialTheme.colorScheme.onSurfaceVariant,
            errorContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            focusedBorderColor = MaterialTheme.colorScheme.secondary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            errorBorderColor = MaterialTheme.colorScheme.error,
            errorLabelColor = MaterialTheme.colorScheme.error,
            errorSupportingTextColor = MaterialTheme.colorScheme.error
        )
    )
}


/**
 * Compact floating action (v1.12.2): 44dp pill with small icon/label so
 * list FABs (new product/customer/expense) no longer cover filters or
 * list rows. Same primary colours and press feedback as PrimaryButton.
 */
@Composable
fun CompactActionFab(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactionSource)
    Button(
        onClick = onClick,
        modifier = modifier
            .height(44.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = RoundedCornerShape(MzRadius.pill),
        interactionSource = interactionSource,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = MzElevation.raised,
            pressedElevation = MzElevation.card
        )
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp * LocalIconScale.current)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Primary action: logo blue, white bold text, optional icon, 56dp tall. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    loading: Boolean = false,
    compact: Boolean = false
) {
    // Deep logo blue in light mode (white on Accent is under 4.5:1);
    // cyan with dark text in dark mode, matching the theme primary.
    val container = MaterialTheme.colorScheme.primary
    val content = MaterialTheme.colorScheme.onPrimary
    val interactionSource = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactionSource)
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier
            .heightIn(min = if (compact) 40.dp else 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = RoundedCornerShape(MzRadius.pill),
        interactionSource = interactionSource,
        contentPadding = if (compact) PaddingValues(horizontal = 6.dp, vertical = 4.dp) else ButtonDefaults.ContentPadding,
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = content,
            // While loading the button is disabled internally but must
            // keep its filled look so the spinner stays visible.
            disabledContainerColor = if (loading) {
                container
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            disabledContentColor = if (loading) {
                content
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = MzElevation.raised,
            pressedElevation = MzElevation.card
        )
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(21.dp),
                color = content,
                strokeWidth = 2.5.dp
            )
            Spacer(modifier = Modifier.width(8.dp))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size((if (compact) 16.dp else 19.dp) * LocalIconScale.current))
            Spacer(modifier = Modifier.width(if (compact) 4.dp else 8.dp))
        }
        Text(
            text,
            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/** Quiet secondary action with the same geometry as [PrimaryButton]. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    contentColor: Color = MaterialTheme.colorScheme.primary,
    compact: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val scale = rememberPressScale(interactionSource)
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = if (compact) 40.dp else 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = RoundedCornerShape(MzRadius.pill),
        interactionSource = interactionSource,
        contentPadding = if (compact) PaddingValues(horizontal = 6.dp, vertical = 4.dp) else ButtonDefaults.ContentPadding,
        border = BorderStroke(
            1.5.dp,
            if (enabled) {
                MaterialTheme.colorScheme.outline
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = contentColor,
            disabledContainerColor =
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size((if (compact) 16.dp else 19.dp) * LocalIconScale.current))
            Spacer(modifier = Modifier.width(if (compact) 4.dp else 8.dp))
        }
        Text(
            text,
            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
            maxLines = if (compact) 1 else 2,
            softWrap = !compact,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

private val AvatarPalette = listOf(
    Color(0xFF0E7FE0),
    Color(0xFF0891B2),
    Color(0xFF2563EB),
    Color(0xFF0F766E),
    Color(0xFF7C3AED),
    Color(0xFFDB2777),
    Color(0xFFEA580C),
    Color(0xFF16A34A)
)

fun avatarColor(name: String): Color {
    if (name.isBlank()) return AvatarPalette.first()
    return AvatarPalette[Math.floorMod(name.trim().hashCode(), AvatarPalette.size)]
}


/**
 * Official CASHIER logo without its rectangular black plate.
 * The artwork itself is unchanged. At display time the black
 * background is un-composited with a smoothstep alpha ramp,
 * despilled (edge colours restored instead of staying dark),
 * eroded by one pixel to drop black residue, then feathered so
 * edges are anti-aliased with no hard fringe on any background.
 */
private var cachedOfficialLogo: Bitmap? = null

@Composable
fun OfficialCashierLogo(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap = remember {
        cachedOfficialLogo ?: run {
            val source = BitmapFactory.decodeResource(
                context.resources,
                R.drawable.file_000000007d488211985af202f3499654
            )
            if (source == null) {
                null
            } else {
                val width = source.width
                val height = source.height
                val pixels = IntArray(width * height)
                source.getPixels(pixels, 0, width, 0, 0, width, height)
                // 1) Smooth alpha from brightness (smoothstep ramp).
                val alpha = FloatArray(width * height)
                for (i in pixels.indices) {
                    val pixel = pixels[i]
                    val brightest = maxOf(
                        (pixel shr 16) and 0xFF,
                        (pixel shr 8) and 0xFF,
                        pixel and 0xFF
                    )
                    val t = ((brightest - 6f) / 54f).coerceIn(0f, 1f)
                    alpha[i] = t * t * (3f - 2f * t)
                }
                // 2) Erode one pixel (3x3 minimum) to remove residue.
                val eroded = FloatArray(width * height)
                for (y in 0 until height) {
                    for (x in 0 until width) {
                        var m = 1f
                        for (dy in -1..1) {
                            val yy = (y + dy).coerceIn(0, height - 1)
                            for (dx in -1..1) {
                                val xx = (x + dx).coerceIn(0, width - 1)
                                val v = alpha[yy * width + xx]
                                if (v < m) m = v
                            }
                        }
                        eroded[y * width + x] = m
                    }
                }
                // 3) Feather: two 3x3 box-blur passes for soft edges.
                var soft = eroded
                repeat(2) {
                    val blurred = FloatArray(width * height)
                    for (y in 0 until height) {
                        for (x in 0 until width) {
                            var sum = 0f
                            for (dy in -1..1) {
                                val yy = (y + dy).coerceIn(0, height - 1)
                                for (dx in -1..1) {
                                    val xx = (x + dx).coerceIn(0, width - 1)
                                    sum += soft[yy * width + xx]
                                }
                            }
                            blurred[y * width + x] = sum / 9f
                        }
                    }
                    soft = blurred
                }
                // 4) Despill: restore edge colour un-composited from
                //    black so no dark halo remains.
                var left = width
                var top = height
                var right = -1
                var bottom = -1
                for (y in 0 until height) {
                    for (x in 0 until width) {
                        val i = y * width + x
                        val a = soft[i]
                        val pixel = pixels[i]
                        val scale = if (a > 0.03f) {
                            1f / maxOf(alpha[i], 0.25f)
                        } else {
                            1f
                        }
                        fun channel(shift: Int): Int =
                            (((pixel shr shift) and 0xFF) * scale)
                                .toInt().coerceIn(0, 255)
                        val outAlpha = (a * 255f).toInt().coerceIn(0, 255)
                        pixels[i] = (outAlpha shl 24) or
                            (channel(16) shl 16) or
                            (channel(8) shl 8) or channel(0)
                        if (outAlpha > 8) {
                            if (x < left) left = x
                            if (y < top) top = y
                            if (x > right) right = x
                            if (y > bottom) bottom = y
                        }
                    }
                }
                val full = Bitmap.createBitmap(
                    pixels, width, height, Bitmap.Config.ARGB_8888
                )
                val trimmed = if (right >= left && bottom >= top) {
                    Bitmap.createBitmap(
                        full, left, top, right - left + 1, bottom - top + 1
                    )
                } else {
                    full
                }
                cachedOfficialLogo = trimmed
                trimmed
            }
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = tr("شعار CASHIER"),
            contentScale = ContentScale.Fit,
            modifier = modifier
        )
    }
}

/**
 * Shop logo image (v1.10.1), shared by Settings preview, the top app
 * bar, the dashboard hero and the invoice success dialog. Keyed by
 * path AND file stamp so a replaced logo refreshes immediately.
 * ContentScale.Fit: the owner's logo is shown exactly, never cropped.
 * Renders nothing when there is no readable logo.
 */
@Composable
fun ShopLogoImage(
    logoPath: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit
) {
    val bitmap = remember(
        logoPath,
        com.moaz.cashier.data.ShopLogoStore.logoVersion(logoPath)
    ) {
        com.moaz.cashier.data.ShopLogoStore.loadPreviewBitmap(logoPath)
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = tr("شعار المحل"),
            contentScale = contentScale,
            modifier = modifier
        )
    }
}

/** True when a readable shop logo exists at [logoPath]. */
@Composable
fun rememberHasShopLogo(logoPath: String?): Boolean {
    return remember(
        logoPath,
        com.moaz.cashier.data.ShopLogoStore.logoVersion(logoPath)
    ) {
        com.moaz.cashier.data.ShopLogoStore.hasReadableLogo(logoPath)
    }
}

/** Deterministic initial-letter avatar; no photos are required. */
@Composable
fun InitialAvatar(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    containerColor: Color = avatarColor(name)
) {
    val initial = name.trim().firstOrNull()?.toString() ?: "؟"
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size / 2.6f))
            .background(readableSemanticColor(containerColor).copy(alpha = 0.14f))
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            color = readableSemanticColor(containerColor),
            fontSize = (size.value * 0.42f).sp,
            // Arabic initials clip at the top without an explicit
            // line height a little taller than the glyph.
            lineHeight = (size.value * 0.52f).sp,
            fontWeight = FontWeight.Black,
            maxLines = 1
        )
    }
}

/** Soft tinted icon container used by stat and quick-action cards. */
@Composable
fun IconBadge(
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    iconSize: Dp = 20.dp
) {
    val readable = readableSemanticColor(color)
    val scale = LocalIconScale.current
    Box(
        modifier = modifier
            .size(size * scale)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        readable.copy(alpha = 0.14f),
                        readable.copy(alpha = 0.10f)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = readable,
            modifier = Modifier.size(iconSize * scale)
        )
    }
}

/** Small semantic status label; meaning is carried by text as well as color. */
@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onDarkBackground: Boolean = false
) {
    val readable = readableSemanticColor(color, onDarkBackground)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(MzRadius.pill),
        color = readable.copy(alpha = 0.12f),
        contentColor = readable,
        border = BorderStroke(1.dp, readable.copy(alpha = 0.22f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
            }
            Text(
                text,
                style = MaterialTheme.typography.labelSmall,
                // Two lines: a pill carrying a huge count wraps
                // instead of ellipsizing the number away.
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** KPI card with icon, label, prominent money value and optional context. */
@Composable
fun StatCard(
    label: String,
    minor: Long,
    currency: CurrencyInfo,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    valueColor: Color = Color.Unspecified,
    onClick: (() -> Unit)? = null
) {
    AppCard(
        modifier = modifier,
        contentPadding = PaddingValues(MzSpacing.lg),
        onClick = onClick
    ) {
        Column {
            // v1.11.0 reference KPI: colourful filled icon, big value,
            // quiet label under it.
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = readableSemanticColor(color),
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(MzSpacing.md))
            MoneyText(
                minor = minor,
                currency = currency,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = valueColor,
                maxLines = 2
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Quantity control with comfortable touch targets. */
@Composable
fun QuantityStepper(
    quantity: Int,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    modifier: Modifier = Modifier,
    increaseEnabled: Boolean = true
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(MzRadius.pill),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        )
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDecrease, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Remove, contentDescription = tr("إنقاص الكمية"))
            }
            Text(
                text = String.format(Locale.US, "%,d", quantity),
                style = NumberStyle,
                modifier = Modifier
                    .widthIn(min = 28.dp)
                    .padding(horizontal = 2.dp),
                textAlign = TextAlign.Center,
                maxLines = 1
            )
            IconButton(
                onClick = onIncrease,
                enabled = increaseEnabled,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = tr("زيادة الكمية"))
            }
        }
    }
}

/** Friendly empty state: tinted icon medallion, sentence and optional action. */
@Composable
fun EmptyState(
    icon: ImageVector,
    message: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        // Centers when the caller gives the state a full-height area;
        // no effect when it wraps its content.
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(RoundedCornerShape(MzRadius.xl))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.secondaryContainer,
                            MaterialTheme.colorScheme.tertiaryContainer
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.secondary
            )
        }
        Spacer(modifier = Modifier.height(MzSpacing.lg))
        if (!title.isNullOrBlank()) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(5.dp))
        }
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(MzSpacing.xl))
            PrimaryButton(
                text = actionLabel,
                onClick = onAction,
                icon = Icons.Filled.Add,
                modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth()
            )
        }
    }
}

/** Subtle pulsing placeholder used while report/dashboard data is loading. */
@Composable
fun LoadingSkeleton(
    modifier: Modifier = Modifier,
    height: Dp = 112.dp
) {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val shimmer by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Restart
        ),
        label = "skeletonShimmer"
    )
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest
    // A light band sweeps across the placeholder (start/end follow the
    // layout direction through the brush offsets in absolute pixels).
    val brush = Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(x = -400f + shimmer * 1200f, y = 0f),
        end = Offset(x = 0f + shimmer * 1200f, y = 0f)
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(MzRadius.lg))
            .background(brush)
    )
}

/**
 * Rounded daily-sales bars with compact values for a seven-day view and
 * date labels for longer ranges. Values are minor units.
 */
@Composable
fun SalesBarChart(
    daily: List<Pair<Long, Long>>,
    currency: CurrencyInfo,
    modifier: Modifier = Modifier,
    showDateLabels: Boolean = true
) {
    if (daily.isEmpty()) {
        EmptyState(
            icon = Icons.Filled.BarChart,
            message = tr("لا توجد بيانات مبيعات لعرضها بعد")
        )
        return
    }
    val max = (daily.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(1L)
    val barColor = MzColors.Accent
    val todayColor = MzColors.Cyan
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val chartLocale =
        if (com.moaz.cashier.ui.AppLanguage.isArabic) Locale.Builder().setLanguage("ar")
                .setExtension('u', "nu-latn").build() else Locale.ENGLISH
    val dayFormat = remember(chartLocale) { SimpleDateFormat("EEE", chartLocale) }
    val dateFormat = remember(chartLocale) { SimpleDateFormat("d/M", chartLocale) }

    // Bars grow in with a single shared progress value on first appear
    // (and re-animate when the data set changes, e.g. range switch).
    // Keyed on range identity, not the list instance, so a caller that
    // rebuilds the list on recomposition does not restart the growth.
    val rangeKey = daily.size to daily.lastOrNull()?.first
    var started by remember(rangeKey) { mutableStateOf(false) }
    LaunchedEffect(rangeKey) { started = true }
    val progress by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = MzMotion.slow + 200),
        label = "chartProgress"
    )
    val maxIndex = daily.indices.maxByOrNull { daily[it].second } ?: -1

    Column(modifier = modifier) {
        if (showDateLabels && daily.size <= 7) {
            // Value labels above the bars. This Row follows the layout
            // direction exactly like the day-label Row below (first item
            // at the visual start), so in Arabic RTL each value sits over
            // the same bar the Canvas draws for that day.
            Row(modifier = Modifier.fillMaxWidth()) {
                daily.forEachIndexed { index, (_, total) ->
                    Text(
                        text = compactMoney(total, currency),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = if (index == maxIndex) {
                                FontWeight.Black
                            } else {
                                FontWeight.Bold
                            }
                        ),
                        color = if (index == maxIndex) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.height(MzSpacing.xs))
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .semantics {
                    contentDescription =
                        trf("رسم أعمدة لمبيعات %s أيام، أعلى قيمة ", daily.size) +
                            MoneyMath.format(max, currency)
                }
        ) {
            val slot = size.width / daily.size.coerceAtLeast(1)
            val barWidth = (slot * 0.52f).coerceIn(10f, 34f)
            val topPad = 16f
            val chartHeight = size.height - 6f
            val trackHeight = chartHeight - topPad
            daily.forEachIndexed { index, (_, total) ->
                // In RTL the newest day sits at the visual start (right);
                // in LTR it sits at the end (right) as usual.
                val visualIndex =
                    if (com.moaz.cashier.ui.AppLanguage.isArabic) {
                        daily.lastIndex - index
                    } else {
                        index
                    }
                val centerX = visualIndex * slot + slot / 2f
                val left = centerX - barWidth / 2f
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(left, topPad),
                    size = Size(barWidth, trackHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
                val fraction = (total.toFloat() / max.toFloat()).coerceIn(0f, 1f)
                val fullHeight = (trackHeight * fraction).coerceAtLeast(
                    if (total > 0) 8f else 0f
                )
                val barHeight = fullHeight * progress
                if (barHeight > 0f) {
                    val isMax = index == maxIndex && total > 0
                    val alpha = if (isMax || index == daily.lastIndex) 1f else 0.72f
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                todayColor.copy(alpha = alpha),
                                barColor.copy(alpha = alpha)
                            ),
                            startY = chartHeight - barHeight,
                            endY = chartHeight
                        ),
                        topLeft = Offset(left, chartHeight - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                    if (isMax) {
                        // Highlight dot crowning the tallest bar.
                        drawCircle(
                            color = todayColor,
                            radius = 4f,
                            center = Offset(centerX, chartHeight - barHeight - 8f)
                        )
                    }
                }
            }
            // Baseline under the bars.
            drawLine(
                color = trackColor,
                start = Offset(0f, chartHeight),
                end = Offset(size.width, chartHeight),
                strokeWidth = 2f
            )
        }
        if (showDateLabels) {
            Spacer(modifier = Modifier.height(7.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                daily.forEachIndexed { index, (dayStart, _) ->
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (daily.size <= 7) {
                                dayFormat.format(Date(dayStart))
                            } else if (index % 2 == 0 || index == daily.lastIndex) {
                                dateFormat.format(Date(dayStart))
                            } else {
                                ""
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (index == daily.lastIndex) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private fun compactMoney(minor: Long, currency: CurrencyInfo): String {
    val perMajor = MoneyMath.minorPerMajor(currency.digits).toDouble()
    val major = minor / perMajor
    val absolute = abs(major)
    val number = when {
        absolute >= 999_950_000 ->
            String.format(Locale.US, "%.1fB", major / 1_000_000_000)
        absolute >= 999_950 -> String.format(Locale.US, "%.1fM", major / 1_000_000)
        absolute >= 999.95 -> String.format(Locale.US, "%.1fK", major / 1_000)
        else -> MoneyMath.formatPlain(minor, currency.digits)
    }
    return "$number ${currency.displaySymbol()}"
}

/** Maximum size accepted for restore / import files (25 MB). */
const val MAX_IMPORT_FILE_BYTES: Long = 25L * 1024L * 1024L

/**
 * Reads [input] fully but refuses files larger than [maxBytes],
 * returning null instead of loading an unbounded file into memory.
 */
fun readBytesCapped(
    input: java.io.InputStream,
    maxBytes: Long = MAX_IMPORT_FILE_BYTES
): ByteArray? {
    val output = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    var total = 0L
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        total += read
        if (total > maxBytes) return null
        output.write(buffer, 0, read)
    }
    return output.toByteArray()
}
