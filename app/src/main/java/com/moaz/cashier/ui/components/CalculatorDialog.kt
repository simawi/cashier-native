package com.moaz.cashier.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.moaz.cashier.money.CalculatorEngine
import com.moaz.cashier.ui.theme.MzColors
import com.moaz.cashier.ui.theme.MzGradients
import com.moaz.cashier.ui.theme.MzRadius
import com.moaz.cashier.ui.tr
import java.math.BigDecimal

/**
 * Shop calculator (v1.10.15; premium dark redesign v1.10.19):
 * + - × ÷, percent, clear, backspace, copy result. When
 * [onUseResult] is given (opened from the checkout paid field) a
 * «استخدام في المبلغ المدفوع» button sends the plain result text
 * back to that field.
 *
 * The card is always the dark premium surface (logo black/blue),
 * never the light paper dialog, in both app themes. The display
 * and keypad are forced LTR so the grid reads in the standard
 * calculator order (مسح ⌫ % ÷ on top, 7-8-9, 4-5-6, 1-2-3) even
 * in the Arabic RTL layout; «مسح» stays on one horizontal line.
 * Arithmetic is unchanged ([CalculatorEngine]).
 */
@Composable
fun CalculatorDialog(
    onDismiss: () -> Unit,
    onUseResult: ((String) -> Unit)? = null,
    onMessage: (String) -> Unit = {}
) {
    var entry by remember { mutableStateOf("0") }
    var accumulator by remember { mutableStateOf<BigDecimal?>(null) }
    var pendingOp by remember { mutableStateOf<String?>(null) }
    var justEvaluated by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val clipboard = LocalClipboardManager.current

    val expression = buildString {
        accumulator?.let { append(CalculatorEngine.format(it)) }
        pendingOp?.let { append(" ").append(it).append(" ") }
        if (pendingOp != null || accumulator == null) append(entry)
    }
    val currentValue: BigDecimal? = CalculatorEngine.parse(entry)
        ?: accumulator

    fun clearAll() {
        entry = "0"
        accumulator = null
        pendingOp = null
        justEvaluated = false
        error = null
    }

    fun inputDigit(digit: String) {
        error = null
        entry = when {
            justEvaluated -> {
                accumulator = null
                pendingOp = null
                justEvaluated = false
                digit
            }
            entry == "0" -> digit
            entry.length >= 18 -> entry
            else -> entry + digit
        }
    }

    fun inputDot() {
        error = null
        if (justEvaluated) {
            accumulator = null
            pendingOp = null
            justEvaluated = false
            entry = "0."
        } else if (!entry.contains(".")) {
            entry += "."
        }
    }

    fun backspace() {
        error = null
        entry = if (justEvaluated || entry.length <= 1) {
            "0"
        } else {
            entry.dropLast(1).ifEmpty { "0" }
        }
        justEvaluated = false
    }

    fun evaluatePending(): BigDecimal? {
        val acc = accumulator ?: return CalculatorEngine.parse(entry)
        val op = pendingOp ?: return acc
        val value = CalculatorEngine.parse(entry) ?: return acc
        val result = CalculatorEngine.apply(acc, op, value)
        if (result == null) {
            error = tr("لا يمكن القسمة على صفر")
        }
        return result
    }

    fun inputOperator(op: String) {
        error = null
        val result = evaluatePending() ?: return
        accumulator = result
        pendingOp = op
        entry = "0"
        justEvaluated = false
    }

    fun inputPercent() {
        error = null
        val value = CalculatorEngine.parse(entry) ?: return
        val percent = CalculatorEngine.percentValue(
            accumulator, pendingOp, value
        )
        entry = CalculatorEngine.format(percent)
        justEvaluated = false
    }

    fun inputEquals() {
        error = null
        val result = evaluatePending() ?: return
        entry = CalculatorEngine.format(result)
        accumulator = null
        pendingOp = null
        justEvaluated = true
    }

    // Premium dark palette (fixed in both themes, from the logo).
    val cardColor = Color(0xFF0B1420)
    val displayColor = Color(0xFF050A12)
    val digitKeyColor = Color(0xFF1C2A3A)
    val utilityKeyColor = Color(0xFF24384E)
    val clearKeyColor = Color(0xFF3A1622)
    val clearTextColor = Color(0xFFFCA5A5)
    val mutedTextColor = Color(0xFF93A9BE)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            shape = RoundedCornerShape(MzRadius.xl),
            color = cardColor,
            contentColor = Color.White,
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 430.dp)
                .padding(horizontal = 18.dp, vertical = 24.dp)
                .imePadding()
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            MzColors.Cyan.copy(alpha = 0.55f),
                            MzColors.Primary.copy(alpha = 0.35f),
                            MzColors.DarkOutline
                        )
                    ),
                    shape = RoundedCornerShape(MzRadius.xl)
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                // ---- Header ----
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MzGradients.hero()),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Calculate,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        tr("الحاسبة"),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(digitKeyColor)
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = tr("إغلاق"),
                            tint = mutedTextColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // ---- Display + keypad: always LTR ----
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Ltr
                ) {
                    Column {
                        Surface(
                            shape = RoundedCornerShape(MzRadius.lg),
                            color = displayColor,
                            contentColor = Color.White,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = 1.dp,
                                    color = MzColors.DarkOutline,
                                    shape = RoundedCornerShape(
                                        MzRadius.lg
                                    )
                                )
                        ) {
                            Column(
                                modifier = Modifier.padding(
                                    horizontal = 18.dp,
                                    vertical = 14.dp
                                )
                            ) {
                                Text(
                                    text = expression.ifBlank { " " },
                                    style = TextStyle(
                                        fontSize = 16.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = mutedTextColor,
                                    textAlign = TextAlign.End,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = currentValue?.let {
                                        CalculatorEngine.format(it)
                                    } ?: entry,
                                    style = TextStyle(
                                        fontSize = 42.sp,
                                        lineHeight = 48.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = Color.White,
                                    textAlign = TextAlign.End,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                error?.let {
                                    Spacer(
                                        modifier = Modifier.height(6.dp)
                                    )
                                    Text(
                                        text = it,
                                        style = MaterialTheme.typography
                                            .bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = clearTextColor,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // ---- Keypad grid (standard order) ----
                        val rows = listOf(
                            listOf("C", "⌫", "%", "÷"),
                            listOf("7", "8", "9", "×"),
                            listOf("4", "5", "6", "-"),
                            listOf("1", "2", "3", "+"),
                            listOf("0", ".", "=")
                        )
                        rows.forEach { row ->
                            Row(
                                horizontalArrangement =
                                    Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp)
                            ) {
                                row.forEach { key ->
                                    val isOperator = key in listOf(
                                        "÷", "×", "-", "+"
                                    )
                                    val containerColor = when {
                                        key == "=" -> MzColors.Cyan
                                        key == "C" -> clearKeyColor
                                        key == "⌫" || key == "%" ->
                                            utilityKeyColor
                                        isOperator -> MzColors.Primary
                                        else -> digitKeyColor
                                    }
                                    val contentColor = when {
                                        key == "=" -> Color(0xFF03263A)
                                        key == "C" -> clearTextColor
                                        key == "⌫" || key == "%" ->
                                            MzColors.Cyan
                                        else -> Color.White
                                    }
                                    Button(
                                        onClick = {
                                            when (key) {
                                                "C" -> clearAll()
                                                "⌫" -> backspace()
                                                "%" -> inputPercent()
                                                "÷", "×", "-", "+" ->
                                                    inputOperator(key)
                                                "=" -> inputEquals()
                                                "." -> inputDot()
                                                else -> inputDigit(key)
                                            }
                                        },
                                        shape = RoundedCornerShape(
                                            MzRadius.md
                                        ),
                                        colors = ButtonDefaults
                                            .buttonColors(
                                                containerColor =
                                                    containerColor,
                                                contentColor = contentColor
                                            ),
                                        elevation = ButtonDefaults
                                            .buttonElevation(
                                                defaultElevation = 3.dp,
                                                pressedElevation = 0.dp
                                            ),
                                        // No inner padding: «مسح»
                                        // must fit one horizontal line.
                                        contentPadding = PaddingValues(0.dp),
                                        modifier = Modifier
                                            .weight(
                                                if (key == "0") 2.11f
                                                else 1f
                                            )
                                            .heightIn(min = 60.dp)
                                    ) {
                                        if (key == "⌫") {
                                            Icon(
                                                Icons.Filled.Backspace,
                                                contentDescription =
                                                    tr("حذف آخر رقم"),
                                                modifier =
                                                    Modifier.size(24.dp)
                                            )
                                        } else {
                                            Text(
                                                text = if (key == "C") {
                                                    tr("مسح")
                                                } else {
                                                    key
                                                },
                                                fontSize = when {
                                                    key == "C" -> 17.sp
                                                    isOperator ||
                                                        key == "=" -> 26.sp
                                                    else -> 22.sp
                                                },
                                                fontWeight = when {
                                                    key == "=" ||
                                                        key == "C" ->
                                                        FontWeight.ExtraBold
                                                    isOperator ->
                                                        FontWeight.Bold
                                                    else ->
                                                        FontWeight.SemiBold
                                                },
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // ---- Copy / use result ----
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            currentValue?.let {
                                clipboard.setText(
                                    AnnotatedString(
                                        CalculatorEngine.format(it)
                                    )
                                )
                                onMessage(tr("تم نسخ النتيجة"))
                            }
                        },
                        enabled = currentValue != null,
                        shape = RoundedCornerShape(MzRadius.md),
                        border = BorderStroke(
                            1.dp, MzColors.DarkOutline
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = digitKeyColor,
                            contentColor = Color.White,
                            disabledContainerColor = digitKeyColor,
                            disabledContentColor = mutedTextColor
                        ),
                        contentPadding = PaddingValues(
                            horizontal = 8.dp
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 54.dp)
                    ) {
                        Icon(
                            Icons.Filled.ContentCopy,
                            contentDescription = null,
                            tint = MzColors.Cyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            tr("نسخ النتيجة"),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    if (onUseResult != null) {
                        Button(
                            onClick = {
                                currentValue?.let {
                                    onUseResult(
                                        CalculatorEngine.format(it)
                                    )
                                }
                                onDismiss()
                            },
                            enabled = currentValue != null,
                            shape = RoundedCornerShape(MzRadius.md),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MzColors.Accent,
                                contentColor = Color.White,
                                disabledContainerColor =
                                    utilityKeyColor,
                                disabledContentColor = mutedTextColor
                            ),
                            contentPadding = PaddingValues(
                                horizontal = 8.dp
                            ),
                            modifier = Modifier
                                .weight(1.3f)
                                .heightIn(min = 54.dp)
                        ) {
                            Text(
                                tr("استخدام في المبلغ المدفوع"),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                TextButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = mutedTextColor
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(tr("إغلاق"), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
