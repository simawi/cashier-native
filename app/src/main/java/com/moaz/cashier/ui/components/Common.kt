package com.moaz.cashier.ui.components

import com.moaz.cashier.ui.tr
import com.moaz.cashier.ui.trf

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import com.moaz.cashier.money.CurrencyInfo
import com.moaz.cashier.money.MoneyMath
import com.moaz.cashier.ui.theme.MoneyStyle
import com.moaz.cashier.ui.theme.MzColors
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

/** Money with the currency symbol always visible and tabular digits. */
@Composable
fun MoneyText(
    minor: Long,
    currency: CurrencyInfo,
    modifier: Modifier = Modifier,
    style: TextStyle = MoneyStyle,
    color: Color = Color.Unspecified,
    maxLines: Int = 1
) {
    val text = MoneyMath.format(minor, currency)
    // Long amounts shrink a step instead of ellipsizing digits away:
    // a clipped amount is worse than a slightly smaller one.
    val adjustedStyle = when {
        text.length > 18 && style.fontSize.value > 15f ->
            style.copy(
                fontSize = (style.fontSize.value * 0.72f).sp,
                lineHeight = if (style.lineHeight.value.isFinite()) {
                    (style.lineHeight.value * 0.78f).sp
                } else {
                    style.lineHeight
                }
            )
        text.length > 14 && style.fontSize.value > 15f ->
            style.copy(
                fontSize = (style.fontSize.value * 0.85f).sp,
                lineHeight = if (style.lineHeight.value.isFinite()) {
                    (style.lineHeight.value * 0.88f).sp
                } else {
                    style.lineHeight
                }
            )
        else -> style
    }
    Text(
        // Bidi isolates keep "-1,200 symbol" in order inside RTL text.
        text = "\u2066" + text + "\u2069",
        modifier = modifier,
        style = adjustedStyle,
        color = readableSemanticColor(color),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis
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
    val elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    if (onClick == null) {
        Card(
            modifier = modifier,
            shape = MaterialTheme.shapes.large,
            colors = colors,
            elevation = elevation,
            border = border
        ) {
            Box(modifier = Modifier.padding(contentPadding)) { content() }
        }
    } else {
        Card(
            onClick = onClick,
            modifier = modifier,
            shape = MaterialTheme.shapes.large,
            colors = colors,
            elevation = elevation,
            border = border
        ) {
            Box(modifier = Modifier.padding(contentPadding)) { content() }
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
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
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
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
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
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().heightIn(min = 58.dp),
        placeholder = {
            Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        leadingIcon = {
            Icon(
                Icons.Filled.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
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
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline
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
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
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
            errorContainerColor = MaterialTheme.colorScheme.surface,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            errorBorderColor = MaterialTheme.colorScheme.error,
            errorLabelColor = MaterialTheme.colorScheme.error,
            errorSupportingTextColor = MaterialTheme.colorScheme.error
        )
    )
}

/** Primary action: logo blue, white bold text, optional icon, 54dp tall. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    loading: Boolean = false
) {
    // Deep logo blue in light mode (white on Accent is under 4.5:1);
    // cyan with dark text in dark mode, matching the theme primary.
    val container = MaterialTheme.colorScheme.primary
    val content = MaterialTheme.colorScheme.onPrimary
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.heightIn(min = 54.dp),
        shape = RoundedCornerShape(16.dp),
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
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(21.dp),
                color = content,
                strokeWidth = 2.5.dp
            )
            Spacer(modifier = Modifier.width(8.dp))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(21.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 2,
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
    contentColor: Color = MaterialTheme.colorScheme.primary
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 54.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.dp,
            if (enabled) {
                MaterialTheme.colorScheme.outline
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = contentColor,
            disabledContainerColor =
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(21.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 2,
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
    return AvatarPalette[abs(name.trim().hashCode()) % AvatarPalette.size]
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
            .clip(RoundedCornerShape(size / 3))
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
    size: Dp = 42.dp,
    iconSize: Dp = 22.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(readableSemanticColor(color).copy(alpha = 0.13f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = readableSemanticColor(color),
            modifier = Modifier.size(iconSize)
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
        shape = RoundedCornerShape(999.dp),
        color = readable.copy(alpha = 0.12f),
        contentColor = readable
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
            }
            Text(
                text,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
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
        contentPadding = PaddingValues(15.dp),
        onClick = onClick
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                IconBadge(icon = icon, color = color, size = 40.dp, iconSize = 21.dp)
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(readableSemanticColor(color))
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            MoneyText(
                minor = minor,
                currency = currency,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = valueColor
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
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDecrease, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Remove, contentDescription = tr("إنقاص الكمية"))
            }
            Text(
                text = quantity.toString(),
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
                .size(76.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(36.dp),
                tint = MaterialTheme.colorScheme.secondary
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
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
            Spacer(modifier = Modifier.height(18.dp))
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
    val alpha by transition.animateFloat(
        initialValue = 0.42f,
        targetValue = 0.82f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeletonAlpha"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .alpha(alpha)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceVariant)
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
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val chartLocale =
        if (com.moaz.cashier.ui.AppLanguage.isArabic) Locale.Builder().setLanguage("ar")
                .setExtension('u', "nu-latn").build() else Locale.ENGLISH
    val dayFormat = remember(chartLocale) { SimpleDateFormat("EEE", chartLocale) }
    val dateFormat = remember(chartLocale) { SimpleDateFormat("d/M", chartLocale) }

    Column(modifier = modifier) {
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
            val chartHeight = size.height - 18f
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
                    topLeft = Offset(left, 14f),
                    size = Size(barWidth, chartHeight - 14f),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
                val fraction = (total.toFloat() / max.toFloat()).coerceIn(0f, 1f)
                val barHeight = ((chartHeight - 14f) * fraction).coerceAtLeast(
                    if (total > 0) 8f else 0f
                )
                if (barHeight > 0f) {
                    drawRoundRect(
                        color = if (index == daily.lastIndex) todayColor else barColor,
                        topLeft = Offset(left, chartHeight - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }
        }
        if (showDateLabels) {
            Spacer(modifier = Modifier.height(7.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                daily.forEachIndexed { index, (dayStart, total) ->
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
                        if (daily.size <= 7) {
                            Text(
                                text = compactMoney(total, currency),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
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
        absolute >= 999_950 -> String.format(Locale.US, "%.1fM", major / 1_000_000)
        absolute >= 999.95 -> String.format(Locale.US, "%.1fK", major / 1_000)
        else -> MoneyMath.formatPlain(minor, currency.digits)
    }
    return "$number ${currency.symbol}"
}
