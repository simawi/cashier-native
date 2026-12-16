package com.moaz.cashier.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.moaz.cashier.ui.tr
import com.moaz.cashier.ui.trRepo
import com.moaz.cashier.util.CsvExporter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * One file export waiting for the user's choice (v1.10.11): save to
 * the phone (SAF CreateDocument — the user picks folder and name)
 * or share (WhatsApp etc.). [content] is generated only after the
 * user picks, so tapping an export button shows the choice at once.
 * A null content (or a thrown error) shows [failureMessage].
 */
data class ExportRequest(
    val title: String,
    val fileName: String,
    val mimeType: String,
    val failureMessage: String? = null,
    val content: suspend () -> String?
)

/**
 * Hosts the save/share choice dialog for [request] plus the SAF
 * launchers behind «حفظ في الهاتف». Place it at screen root (not
 * inside a lazy item) so the save callback survives the dialog
 * closing and the system file picker opening. Cancelling the
 * picker is silent; success and failure report via [onMessage].
 */
@Composable
fun ExportChoiceHost(
    request: ExportRequest?,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnMessage by rememberUpdatedState(onMessage)
    var busy by remember { mutableStateOf(false) }
    var pendingSaveContent by remember { mutableStateOf<String?>(null) }

    fun writePending(uri: android.net.Uri?) {
        val content = pendingSaveContent
        pendingSaveContent = null
if (uri == null) return // user cancelled
        if (content == null) {
            // Content was lost (e.g. rotation during the SAF picker):
            // never leave the empty file CreateDocument made silently.
            currentOnMessage(tr("تعذّر حفظ الملف — حاول مجدداً"))
            return
        }
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                CsvExporter.writeTextFile(context, uri, content)
            }
            currentOnMessage(
                if (saved) {
                    tr("تم حفظ الملف في الهاتف")
                } else {
                    tr("تعذّر حفظ الملف — حاول مجدداً")
                }
            )
        }
    }

    val csvSaver = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> writePending(uri) }
    val jsonSaver = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> writePending(uri) }
    val genericSaver = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri -> writePending(uri) }

    if (request == null) return

    fun generate(onReady: (String) -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
val content = withContext(Dispatchers.Default) { request.content() }
                busy = false
                if (content == null) {
                    currentOnMessage(
                        request.failureMessage
                            ?: tr("تعذّر إنشاء الملف — حاول مجدداً")
                    )
                } else {
                    onReady(content)
                }
            } catch (e: CancellationException) {
                busy = false
                throw e
            } catch (e: Exception) {
                busy = false
                currentOnMessage(
                    e.message?.takeIf { it.isNotBlank() }?.let { trRepo(it) }
                        ?: request.failureMessage
                        ?: tr("تعذّر إنشاء الملف — حاول مجدداً")
                )
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(request.title) },
        text = {
            Column {
                Text(
                    tr("اختر طريقة التصدير"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                PrimaryButton(
                    text = tr("حفظ في الهاتف"),
                    onClick = {
                        generate { content ->
                            pendingSaveContent = content
                            onDismiss()
                            try {
                                when (request.mimeType) {
                                    "text/csv" -> csvSaver.launch(request.fileName)
                                    "application/json" ->
                                        jsonSaver.launch(request.fileName)
                                    else -> genericSaver.launch(request.fileName)
                                }
                            } catch (e: Exception) {
                                pendingSaveContent = null
                                currentOnMessage(
                                    tr("تعذّر حفظ الملف — حاول مجدداً")
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Filled.Save,
                    loading = busy
                )
                Spacer(modifier = Modifier.height(10.dp))
                SecondaryButton(
                    text = tr("مشاركة"),
                    onClick = {
                        generate { content ->
                            onDismiss()
                            if (!CsvExporter.shareTextFile(
                                    context,
                                    request.fileName,
                                    content,
                                    request.mimeType,
                                    request.title
                                )
                            ) {
                                currentOnMessage(
                                    tr("تعذّرت مشاركة الملف — حاول مجدداً")
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    icon = Icons.Filled.Share
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text(tr("إلغاء"))
            }
        }
    )
}
