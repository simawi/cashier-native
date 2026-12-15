package com.moaz.cashier.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.moaz.cashier.ui.AppLanguage
import com.moaz.cashier.ui.ParsedVoiceCommand
import com.moaz.cashier.ui.parseVoiceCommand
import com.moaz.cashier.ui.tr
import java.util.Locale

/**
 * Voice control (v1.14.7): a clear microphone button that opens
 * screens by speech («مصروف جديد», «المحاسبة», «الحاسبة»…) and can
 * prefill the new-expense form. Recognition uses the device speech
 * service in the app language (Arabic/English); nothing is recorded
 * or saved by the app, the microphone permission is asked only when
 * the button is first tapped (after an explanation), and no
 * financial record is ever saved from speech without the user
 * reviewing the form and pressing save himself.
 */
@Composable
fun VoiceMicButton(
    onCommand: (ParsedVoiceCommand) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var listening by remember { mutableStateOf(false) }

    FloatingActionButton(
        onClick = { listening = true },
        // 48dp: still a clear touch target, covering less of
        // the screen content/action area underneath.
        modifier = modifier.size(48.dp),
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = CircleShape
    ) {
        Icon(
            Icons.Filled.Mic,
            contentDescription = tr("التحكم الصوتي"),
            modifier = Modifier.size(24.dp)
        )
    }

    if (listening) {
        VoiceListenDialog(
            title = tr("قل أمراً"),
            examples = tr(
                "مثال: «مصروف جديد إيجار 5000» أو «المحاسبة» أو «بيع جديد» أو «الحاسبة»"
            ),
            onResult = { heard ->
                listening = false
                val command = parseVoiceCommand(heard)
                if (command != null) {
                    onCommand(command)
                } else {
                    onMessage(
                        tr("لم أفهم الأمر") + ": «" + heard + "». " +
                            tr("جرّب: مصروف جديد، بيع جديد، المحاسبة، الحاسبة")
                    )
                }
            },
            onDismiss = { listening = false },
            onMessage = onMessage
        )
    }
}

/**
 * Listening dialog shared by the global mic button and the
 * fill-by-voice button inside the expense form. Handles the
 * microphone permission (explanation first, only when needed) and
 * reports the recognised text through [onResult].
 */
@Composable
fun VoiceListenDialog(
    title: String,
    examples: String,
    onResult: (String) -> Unit,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var permissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var explainDismissed by remember { mutableStateOf(false) }
    var heard by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableStateOf(0) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        if (!granted) {
            onMessage(
                tr("بدون إذن الميكروفون لا يعمل التحكم الصوتي. يمكنك منحه من إعدادات الهاتف.")
            )
            onDismiss()
        }
    }

    if (!permissionGranted) {
        if (!explainDismissed) {
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = {
                    Icon(
                        Icons.Filled.Mic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                title = { Text(tr("التحكم الصوتي")) },
                text = {
                    Text(
                        tr(
                            "يحتاج التحكم الصوتي إذن الميكروفون لسماع أوامرك فقط عند الضغط على الزر. لا يُسجَّل أي صوت ولا يُحفظ، ويمكنك إلغاء الإذن في أي وقت من إعدادات الهاتف."
                        )
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            explainDismissed = true
                            permissionLauncher.launch(
                                Manifest.permission.RECORD_AUDIO
                            )
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text(tr("متابعة")) }
                },
                dismissButton = {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) { Text(tr("إلغاء")) }
                }
            )
        }
        return
    }

    if (!SpeechRecognizer.isRecognitionAvailable(context)) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(tr("التحكم الصوتي")) },
            text = {
                Text(
                    tr(
                        "خدمة التعرف على الكلام غير متاحة على هذا الهاتف. فعّل خدمة Google للتعرف على الصوت أو ثبّتها ثم حاول مجدداً."
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(tr("حسناً")) }
            }
        )
        return
    }

    StartVoiceRecognition(
        attempt = attempt,
        title = title,
        onResult = onResult,
        onPartial = { heard = it },
        onError = { failed = it }
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.extraLarge)
                .background(MaterialTheme.colorScheme.surface)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val pulse by rememberInfiniteTransition(label = "micPulse")
                .animateFloat(
                    initialValue = 1f,
                    targetValue = if (failed == null) 1.18f else 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(650),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "micPulseScale"
                )
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .scale(pulse)
                    .clip(CircleShape)
                    .background(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Mic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(38.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                if (failed == null) title else tr("لم يتم التعرف"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                failed ?: heard.ifBlank { examples },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            if (failed != null) {
                TextButton(
                    onClick = {
                        failed = null
                        heard = ""
                        attempt++
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(tr("حاول مرة أخرى")) }
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text(tr("إلغاء")) }
        }
    }
}

/**
 * Runs one recognition attempt; the recognizer is always cancelled
 * and destroyed when this leaves composition (dismiss/retry), so
 * the microphone is never left open.
 */
@Composable
private fun StartVoiceRecognition(
    attempt: Int,
    title: String,
    onResult: (String) -> Unit,
    onPartial: (String) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
// One recognizer per attempt; always destroyed on dismiss/retry
// so the microphone is never left open.
DisposableEffect(attempt) {
    val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
    recognizer.setRecognitionListener(object : RecognitionListener {
        override fun onResults(results: Bundle?) {
            val matches = results?.getStringArrayList(
                SpeechRecognizer.RESULTS_RECOGNITION
            )
            val best = matches?.firstOrNull { it.isNotBlank() }
            if (best != null) {
                onResult(best)
            } else {
                onError(tr("لم أسمع شيئاً واضحاً. حاول مرة أخرى."))
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            partialResults?.getStringArrayList(
                SpeechRecognizer.RESULTS_RECOGNITION
            )?.firstOrNull()?.let { onPartial(it) }
        }

        override fun onError(error: Int) {
            onError(when (error) {
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                    tr("لم أسمع شيئاً واضحاً. حاول مرة أخرى.")
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                    tr("بدون إذن الميكروفون لا يعمل التحكم الصوتي. يمكنك منحه من إعدادات الهاتف.")
                SpeechRecognizer.ERROR_NETWORK,
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    tr("التعرف على الكلام يحتاج اتصالاً بالإنترنت على هذا الهاتف.")
                else -> tr("تعذّر التعرف على الكلام. حاول مرة أخرى.")
            })
        }

        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}
    })
    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(
            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
        )
        // Speak in the app language: Arabic UI -> Arabic speech,
        // English UI -> English speech.
        putExtra(
            RecognizerIntent.EXTRA_LANGUAGE,
            if (AppLanguage.isArabic) "ar" else Locale.ENGLISH.toLanguageTag()
        )
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        putExtra(RecognizerIntent.EXTRA_PROMPT, title)
    }
    runCatching { recognizer.startListening(intent) }
        .onFailure { onError(tr("تعذّر التعرف على الكلام. حاول مرة أخرى.")) }
    onDispose {
        runCatching { recognizer.cancel() }
        recognizer.destroy()
    }
}
}
