package com.moaz.cashier.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.moaz.cashier.money.CalculatorEngine
import com.moaz.cashier.ui.theme.MzRadius
import com.moaz.cashier.ui.tr
import java.math.BigDecimal

/**
 * Shop calculator (v1.10.15): + - × ÷, percent, clear, backspace,
 * copy result. When [onUseResult] is given (opened from the
 * checkout paid field) a «استخدام في المبلغ المدفوع» button sends
 * the plain result text back to that field.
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

    AlertDialog(
        shape = RoundedCornerShape(MzRadius.xl),
        properties = DialogProperties(decorFitsSystemWindows = false),
        onDismissRequest = onDismiss,
        icon = {
            Icon(Icons.Filled.Calculate, contentDescription = null)
        },
        title = { Text(tr("الحاسبة")) },
        text = {
            Column(
                modifier = Modifier
                    .imePadding()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = expression,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = currentValue
                        ?.let { CalculatorEngine.format(it) } ?: entry,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                val rows = listOf(
                    listOf("C", "⌫", "%", "÷"),
                    listOf("7", "8", "9", "×"),
                    listOf("4", "5", "6", "-"),
                    listOf("1", "2", "3", "+"),
                    listOf("0", ".", "=")
                )
                rows.forEach { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    ) {
                        row.forEach { key ->
                            val isOperator = key in listOf(
                                "÷", "×", "-", "+", "=", "%"
                            )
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
                                shape = RoundedCornerShape(MzRadius.md),
                                colors = if (isOperator) {
                                    ButtonDefaults.buttonColors()
                                } else {
                                    ButtonDefaults.outlinedButtonColors()
                                },
                                modifier = Modifier
                                    .weight(if (key == "0") 2f else 1f)
                                    .heightIn(min = 52.dp)
                            ) {
                                if (key == "⌫") {
                                    Icon(
                                        Icons.Filled.Backspace,
                                        contentDescription =
                                            tr("حذف آخر رقم")
                                    )
                                } else {
                                    Text(
                                        if (key == "C") {
                                            tr("مسح")
                                        } else {
                                            key
                                        },
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        Icons.Filled.ContentCopy,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                    Text(tr("نسخ النتيجة"))
                }
                if (onUseResult != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            currentValue?.let {
                                onUseResult(CalculatorEngine.format(it))
                            }
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                    ) {
                        Text(tr("استخدام في المبلغ المدفوع"))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(tr("إغلاق"))
            }
        }
    )
}
