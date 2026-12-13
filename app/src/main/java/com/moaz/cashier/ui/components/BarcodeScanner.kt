package com.moaz.cashier.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.moaz.cashier.ui.tr
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Full-screen camera barcode scanner (v1.9.2): the camera preview
 * fills the whole screen edge-to-edge with no card, frame or borders —
 * owner instruction «ماعايز حواف خلي الكاميرا تفتح كما هي».
 * Only a minimal overlay sits on top: close button, torch toggle and
 * a hint pill. CameraX preview + ML Kit on-device detection; calls
 * [onScanned] once with the first decoded value, then closes.
 */
@Composable
fun BarcodeScannerDialog(
    onDismiss: () -> Unit,
    onScanned: (String) -> Unit
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDenied by remember { mutableStateOf(false) }
    var torchOn by remember { mutableStateOf(false) }
    var hasFlash by remember { mutableStateOf(false) }
    var bindError by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        permissionDenied = !granted
    }
    LaunchedEffect(Unit) {
        if (!hasPermission) launcher.launch(Manifest.permission.CAMERA)
    }
    // Re-check on resume: the user may grant/revoke the camera
    // permission in system settings while the dialog is open.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                hasPermission = granted
                if (granted) permissionDenied = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            when {
                hasPermission -> {
                    CameraPreview(
                        torchOn = torchOn,
                        onFlashAvailable = { hasFlash = it },
                        onBindError = { bindError = true },
                        onScanned = { value ->
                            onScanned(value)
                            onDismiss()
                        }
                    )
                    if (bindError) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 28.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.Black.copy(alpha = 0.72f))
                                .padding(horizontal = 20.dp, vertical = 14.dp)
                        ) {
                            Text(
                                tr("تعذّر تشغيل الكاميرا — أغلق الماسح وحاول مجدداً، أو أدخل الباركود يدوياً."),
                                color = Color.White,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    lineHeight = 28.sp
                                ),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // Subtle scan frame in the centre.
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(0.78f)
                            .heightIn(min = 110.dp, max = 180.dp)
                            .fillMaxHeight(0.38f)
                            .border(
                                width = 2.dp,
                                color = Color.White.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(16.dp)
                            )
                    )

                    // Hint pill at the bottom.
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .displayCutoutPadding()
                            .padding(
                                start = 24.dp,
                                end = 24.dp,
                                bottom = 36.dp
                            )
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.55f))
                            .padding(horizontal = 20.dp, vertical = 10.dp)
                    ) {
                        Text(
                            tr("وجّه الكاميرا نحو الباركود"),
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                lineHeight = 24.sp
                            ),
                            textAlign = TextAlign.Center
                        )
                    }
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(28.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            if (permissionDenied) {
                                tr("بدون إذن الكاميرا لا يمكن المسح — أدخل الباركود يدوياً أو فعّل الإذن من إعدادات الهاتف.")
                            } else {
                                tr("جارٍ طلب إذن الكاميرا…")
                            },
                            color = Color.White,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                lineHeight = 28.sp
                            ),
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        TextButton(onClick = onDismiss) {
                            Text(tr("إلغاء"), color = Color.White)
                        }
                    }
                }
            }

            // Top overlay: close + torch on translucent dark circles.
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = tr("إلغاء"),
                        tint = Color.White
                    )
                }
                if (hasPermission && hasFlash) {
                    IconButton(
                        onClick = { torchOn = !torchOn },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                    ) {
                        Icon(
                            if (torchOn) Icons.Filled.FlashOn
                            else Icons.Filled.FlashOff,
                            contentDescription = tr("الكشاف"),
                            tint = if (torchOn) Color(0xFFFFD54F)
                            else Color.White
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.size(48.dp))
                }
            }
        }
    }
}

@Composable
private fun CameraPreview(
    torchOn: Boolean,
    onFlashAvailable: (Boolean) -> Unit,
    onBindError: () -> Unit,
    onScanned: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val delivered = remember { AtomicBoolean(false) }
    // Set on dispose so a late ML Kit result never fires after close.
    val cancelled = remember { AtomicBoolean(false) }
    val executor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember { BarcodeScanning.getClient() }
    var camera by remember { mutableStateOf<Camera?>(null) }
    // Kept so onDispose can unbind and switch the torch off even
    // though the bind happened inside the AndroidView factory.
    var cameraProvider by remember {
        mutableStateOf<ProcessCameraProvider?>(null)
    }

    DisposableEffect(Unit) {
        onDispose {
            cancelled.set(true)
            try {
                camera?.cameraControl?.enableTorch(false)
            } catch (e: Exception) {
                // Best effort: unbind below also stops the torch.
            }
            try {
                cameraProvider?.unbindAll()
            } catch (e: Exception) {
                // Best effort only.
            }
            camera = null
            cameraProvider = null
            executor.shutdown()
            scanner.close()
        }
    }

    LaunchedEffect(torchOn, camera) {
        val cam = camera ?: return@LaunchedEffect
        if (cam.cameraInfo.hasFlashUnit()) {
            cam.cameraControl.enableTorch(torchOn)
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
            val providerFuture = ProcessCameraProvider.getInstance(ctx)
            providerFuture.addListener({
                if (cancelled.get()) return@addListener
                try {
                    val provider = providerFuture.get()
                    cameraProvider = provider
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(
                            ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST
                        )
                        .build()
                    analysis.setAnalyzer(executor) { imageProxy ->
                        processImage(imageProxy, scanner) { value ->
                            if (!cancelled.get() &&
                                delivered.compareAndSet(false, true)
                            ) {
                                previewView.post {
                                    if (!cancelled.get()) onScanned(value)
                                }
                            }
                        }
                    }
                    provider.unbindAll()
                    val bound = provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis
                    )
                    camera = bound
                    onFlashAvailable(bound.cameraInfo.hasFlashUnit())
                    if (cancelled.get()) {
                        // Closed while binding: release immediately.
                        try {
                            bound.cameraControl.enableTorch(false)
                        } catch (e: Exception) {
                            // Best effort only.
                        }
                        provider.unbindAll()
                    }
                } catch (e: Exception) {
                    // No camera / bind failure: tell the user instead
                    // of leaving a silent black screen.
                    if (!cancelled.get()) onBindError()
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        }
    )
}

@androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
private fun processImage(
    imageProxy: ImageProxy,
    scanner: com.google.mlkit.vision.barcode.BarcodeScanner,
    onValue: (String) -> Unit
) {
    try {
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }
        val image = InputImage.fromMediaImage(
            mediaImage, imageProxy.imageInfo.rotationDegrees
        )
        scanner.process(image)
            .addOnSuccessListener { barcodes: List<Barcode> ->
                barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }
                    ?.rawValue?.let(onValue)
            }
            .addOnCompleteListener { imageProxy.close() }
    } catch (e: Exception) {
        // Never leak the frame: an unclosed proxy stalls analysis.
        try {
            imageProxy.close()
        } catch (ignored: Exception) {
            // Already closed.
        }
    }
}
