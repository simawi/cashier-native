package com.moaz.cashier.printer

import android.Manifest
import android.app.PendingIntent
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.moaz.cashier.ui.tr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.UUID
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

/**
 * Direct ESC/POS thermal printer support (v1.8.0): Bluetooth SPP,
 * WiFi/LAN (raw TCP 9100) and USB host. Receipts are rendered as a
 * bitmap (so Arabic shaping is always correct) and sent as ESC/POS
 * raster image (GS v 0) in bands.
 *
 * Every entry point returns a [PrintResult] with a clear Arabic
 * message and never throws: a printer problem must never crash or
 * block selling.
 */

enum class PrinterConnection { NONE, BLUETOOTH, WIFI, USB }

data class PrinterConfig(
    val connection: PrinterConnection = PrinterConnection.NONE,
    val bluetoothAddress: String = "",
    val bluetoothName: String = "",
    val wifiIp: String = "",
    val wifiPort: Int = 9100,
    val usbVendorId: Int = 0,
    val usbProductId: Int = 0,
    val usbName: String = "",
    /** 58 or 80 (mm). */
    val paperWidthMm: Int = 80,
    val autoPrint: Boolean = false
) {
    val dotsWidth: Int get() = if (paperWidthMm == 58) 384 else 576
    val isConfigured: Boolean
        get() = when (connection) {
            PrinterConnection.NONE -> false
            PrinterConnection.BLUETOOTH -> bluetoothAddress.isNotBlank()
            PrinterConnection.WIFI -> wifiIp.isNotBlank()
            PrinterConnection.USB -> usbVendorId != 0
        }
}

data class PrintResult(val success: Boolean, val message: String)

data class BluetoothPrinterInfo(val name: String, val address: String)
data class UsbPrinterInfo(
    val name: String,
    val vendorId: Int,
    val productId: Int
)

object ThermalPrinter {

    private val SPP_UUID: UUID =
        UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    private const val ACTION_USB_PERMISSION =
        "com.moaz.cashier.USB_PRINTER_PERMISSION"

    // ------------------------------------------------------------------
    // Discovery helpers (used by Settings)
    // ------------------------------------------------------------------

    fun hasBluetoothPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun bluetoothAdapter(context: Context): BluetoothAdapter? {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE)
            as? BluetoothManager
        return manager?.adapter
    }

    /** Paired Bluetooth devices (printers are paired in Android settings). */
    fun pairedBluetoothDevices(context: Context): List<BluetoothPrinterInfo> {
        if (!hasBluetoothPermission(context)) return emptyList()
        val adapter = bluetoothAdapter(context) ?: return emptyList()
        return try {
            adapter.bondedDevices.orEmpty().map { device ->
                BluetoothPrinterInfo(
                    name = safeDeviceName(device),
                    address = device.address ?: ""
                )
            }.filter { it.address.isNotBlank() }
                .sortedBy { it.name.lowercase() }
        } catch (e: SecurityException) {
            emptyList()
        }
    }

    private fun safeDeviceName(device: BluetoothDevice): String {
        return try {
            device.name?.takeIf { it.isNotBlank() } ?: tr("طابعة بلوتوث")
        } catch (e: SecurityException) {
            tr("طابعة بلوتوث")
        }
    }

    /** Attached USB devices that expose a bulk-OUT endpoint. */
    fun usbDevices(context: Context): List<UsbPrinterInfo> {
        val manager = context.getSystemService(Context.USB_SERVICE)
            as? UsbManager ?: return emptyList()
        return manager.deviceList.values
            .filter { findBulkOutEndpoint(it) != null }
            .map { device ->
                UsbPrinterInfo(
                    name = device.productName?.takeIf { it.isNotBlank() }
                        ?: device.deviceName,
                    vendorId = device.vendorId,
                    productId = device.productId
                )
            }
    }

    private fun findBulkOutEndpoint(
        device: UsbDevice
    ): Pair<UsbInterface, UsbEndpoint>? {
        // Prefer the printer class interface (7), fall back to any bulk OUT.
        var fallback: Pair<UsbInterface, UsbEndpoint>? = null
        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            for (j in 0 until iface.endpointCount) {
                val endpoint = iface.getEndpoint(j)
                if (endpoint.type == UsbConstants.USB_ENDPOINT_XFER_BULK &&
                    endpoint.direction == UsbConstants.USB_DIR_OUT
                ) {
                    if (iface.interfaceClass == UsbConstants.USB_CLASS_PRINTER) {
                        return iface to endpoint
                    }
                    if (fallback == null) fallback = iface to endpoint
                }
            }
        }
        return fallback
    }

    // ------------------------------------------------------------------
    // Printing
    // ------------------------------------------------------------------

    suspend fun printBitmap(
        context: Context,
        config: PrinterConfig,
        bitmap: Bitmap
    ): PrintResult {
        if (!config.isConfigured) {
            return PrintResult(
                false,
                tr("لا توجد طابعة حرارية مُعدّة — أعدّها من الإعدادات ← الطابعات")
            )
        }
        return try {
            val bytes = EscPos.bitmapToEscPos(bitmap)
            when (config.connection) {
            PrinterConnection.BLUETOOTH ->
                printBluetooth(context, config, bytes)
            PrinterConnection.WIFI -> printWifi(config, bytes)
            PrinterConnection.USB -> printUsb(context, config, bytes)
                PrinterConnection.NONE -> PrintResult(
                    false,
                    tr("لا توجد طابعة حرارية مُعدّة — أعدّها من الإعدادات ← الطابعات")
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            // Includes OutOfMemoryError from rendering huge bitmaps:
            // printing must never crash the sale flow.
            PrintResult(false, tr("حدثت مشكلة أثناء الطباعة — حاول مجدداً"))
        }
    }

    private suspend fun printBluetooth(
        context: Context,
        config: PrinterConfig,
        bytes: ByteArray
    ): PrintResult = withContext(Dispatchers.IO) {
        if (!hasBluetoothPermission(context)) {
            return@withContext PrintResult(
                false,
                tr("إذن البلوتوث مرفوض — اسمح للتطبيق بالبلوتوث من إعدادات الهاتف")
            )
        }
        val adapter = bluetoothAdapter(context)
            ?: return@withContext PrintResult(
                false, tr("هذا الجهاز لا يدعم البلوتوث")
            )
        if (!adapter.isEnabled) {
            return@withContext PrintResult(
                false, tr("البلوتوث متوقف — شغّله وحاول مجدداً")
            )
        }
        val device = try {
            adapter.getRemoteDevice(config.bluetoothAddress)
        } catch (e: Exception) {
            return@withContext PrintResult(
                false, tr("عنوان الطابعة غير صحيح — اختر الطابعة مجدداً")
            )
        }
        var socket: android.bluetooth.BluetoothSocket? = null
        try {
            try {
                adapter.cancelDiscovery()
            } catch (e: SecurityException) {
                // Discovery cancel is best-effort only.
            }
            socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            // Watchdog: close the socket if connect hangs (printer off /
            // out of range) or the write stalls, so the UI never waits
            // forever. Overall deadline covers connect + write.
            val finished = AtomicBoolean(false)
            val watchdog = Thread {
                try {
                    Thread.sleep(9000)
                    if (socket?.isConnected != true) {
                        socket?.close()
                    } else {
                        Thread.sleep(21000)
                        if (!finished.get()) socket?.close()
                    }
                } catch (e: Exception) {
                    // Best effort.
                }
            }
            watchdog.isDaemon = true
            watchdog.start()
            try {
                socket.connect()
                val out: OutputStream = socket.outputStream
                writeChunked(out, bytes)
                out.flush()
            } finally {
                finished.set(true)
            }
            // Give the printer a moment to drain its buffer before close.
            Thread.sleep(350)
            PrintResult(true, tr("أُرسل إلى الطابعة"))
        } catch (e: SecurityException) {
            PrintResult(
                false,
                tr("إذن البلوتوث مرفوض — اسمح للتطبيق بالبلوتوث من إعدادات الهاتف")
            )
        } catch (e: Exception) {
            PrintResult(
                false,
                tr("تعذّر الاتصال بالطابعة — تأكد أنها تعمل وقريبة ومقترنة بالهاتف")
            )
        } finally {
            try {
                socket?.close()
            } catch (e: Exception) {
                // Best effort.
            }
        }
    }

    private suspend fun printWifi(
        config: PrinterConfig,
        bytes: ByteArray
    ): PrintResult = withContext(Dispatchers.IO) {
        val ip = config.wifiIp.trim()
        val port = if (config.wifiPort in 1..65535) config.wifiPort else 9100
        var socket: Socket? = null
        val finished = AtomicBoolean(false)
        try {
            socket = Socket()
            // Overall write deadline watchdog: a stalled printer
            // must not block printing forever.
            val watchdog = Thread {
                try {
                    Thread.sleep(30000)
                    if (!finished.get()) socket?.close()
                } catch (e: Exception) {
                    // Best effort.
                }
            }
            watchdog.isDaemon = true
            watchdog.start()
            socket.connect(InetSocketAddress(ip, port), 5000)
            socket.soTimeout = 5000
            val out = socket.getOutputStream()
            writeChunked(out, bytes)
            out.flush()
            finished.set(true)
            Thread.sleep(250)
            PrintResult(true, tr("أُرسل إلى الطابعة"))
        } catch (e: Exception) {
            PrintResult(
                false,
                tr("تعذّر الاتصال بطابعة الشبكة — تأكد من عنوان IP وأنها تعمل وعلى الشبكة نفسها")
            )
        } finally {
            finished.set(true)
            try {
                socket?.close()
            } catch (e: Exception) {
                // Best effort.
            }
        }
    }

    private suspend fun printUsb(
        context: Context,
        config: PrinterConfig,
        bytes: ByteArray
    ): PrintResult {
        val manager = context.getSystemService(Context.USB_SERVICE)
            as? UsbManager
            ?: return PrintResult(false, tr("هذا الجهاز لا يدعم USB"))
        val device = manager.deviceList.values.firstOrNull {
            it.vendorId == config.usbVendorId &&
                it.productId == config.usbProductId
        } ?: return PrintResult(
            false,
            tr("الطابعة غير موصلة — صِلها بكابل USB وحاول مجدداً")
        )
        if (!manager.hasPermission(device)) {
            val granted = requestUsbPermission(context, manager, device)
            if (!granted) {
                return PrintResult(
                    false,
                    tr("إذن USB مرفوض — اسمح للتطبيق باستخدام الطابعة")
                )
            }
        }
        return withContext(Dispatchers.IO) {
            val found = findBulkOutEndpoint(device)
                ?: return@withContext PrintResult(
                    false, tr("الجهاز الموصول ليس طابعة صالحة")
                )
            val (iface, endpoint) = found
            val connection = manager.openDevice(device)
                ?: return@withContext PrintResult(
                    false, tr("تعذّر فتح الطابعة — افصلها وأعد توصيلها")
                )
            try {
                if (!connection.claimInterface(iface, true)) {
                    return@withContext PrintResult(
                        false,
                        tr("الطابعة مشغولة — حاول بعد لحظات")
                    )
                }
                var offset = 0
                val chunkSize = 4096
                var zeroRetries = 0
                while (offset < bytes.size) {
                    val length = minOf(chunkSize, bytes.size - offset)
                    val sent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        connection.bulkTransfer(
                            endpoint, bytes, offset, length, 5000
                        )
                    } else {
                        // The offset overload needs API 26; on API 24-25
                        // send a copied chunk with the older overload.
                        connection.bulkTransfer(
                            endpoint,
                            bytes.copyOfRange(offset, offset + length),
                            length,
                            5000
                        )
                    }
                    if (sent == 0) {
                        // Zero progress is a failure, not success:
                        // retry a few times, then give up instead of
                        // looping forever.
                        zeroRetries++
                        if (zeroRetries > 3) {
                            return@withContext PrintResult(
                                false,
                                tr("انقطع الاتصال بالطابعة أثناء الطباعة — تأكد من الكابل والورق")
                            )
                        }
                        Thread.sleep(150)
                        continue
                    }
                    zeroRetries = 0
                    if (sent < 0) {
                        return@withContext PrintResult(
                            false,
                            tr("انقطع الاتصال بالطابعة أثناء الطباعة — تأكد من الكابل والورق")
                        )
                    }
                    offset += sent
                }
                PrintResult(true, tr("أُرسل إلى الطابعة"))
            } catch (e: Exception) {
                PrintResult(
                    false,
                    tr("حدثت مشكلة في طباعة USB — تأكد من الكابل والورق وحاول مجدداً")
                )
            } finally {
                try {
                    connection.releaseInterface(iface)
                } catch (e: Exception) {
                    // Best effort.
                }
                connection.close()
            }
        }
    }

    private suspend fun requestUsbPermission(
        context: Context,
        manager: UsbManager,
        device: UsbDevice
    ): Boolean {
        val result = withTimeoutOrNull(30000) {
            suspendCancellableCoroutine<Boolean> { continuation ->
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context, intent: Intent) {
                        if (intent.action == ACTION_USB_PERMISSION) {
                            val granted = intent.getBooleanExtra(
                                UsbManager.EXTRA_PERMISSION_GRANTED, false
                            )
                            try {
                                context.unregisterReceiver(this)
                            } catch (e: Exception) {
                                // Already unregistered.
                            }
                            if (continuation.isActive) {
                                continuation.resume(granted)
                            }
                        }
                    }
                }
                val filter = IntentFilter(ACTION_USB_PERMISSION)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.registerReceiver(
                        receiver, filter, Context.RECEIVER_NOT_EXPORTED
                    )
                } else {
                    context.registerReceiver(receiver, filter)
                }
                continuation.invokeOnCancellation {
                    try {
                        context.unregisterReceiver(receiver)
                    } catch (e: Exception) {
                        // Already unregistered.
                    }
                }
                val flags = if (Build.VERSION.SDK_INT >=
                    Build.VERSION_CODES.S
                ) {
                    PendingIntent.FLAG_UPDATE_CURRENT or
                        PendingIntent.FLAG_MUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val pendingIntent = PendingIntent.getBroadcast(
                    context, 0,
                    Intent(ACTION_USB_PERMISSION).setPackage(context.packageName),
                    flags
                )
                manager.requestPermission(device, pendingIntent)
            }
        }
        return result == true
    }

    private fun writeChunked(out: OutputStream, bytes: ByteArray) {
        var offset = 0
        val chunkSize = 4096
        // Overall write deadline (the socket watchdog unblocks a
        // write that is stuck inside the stream itself).
        val deadline = System.currentTimeMillis() + 25000
        while (offset < bytes.size) {
            if (System.currentTimeMillis() > deadline) {
                throw IOException("printer write deadline exceeded")
            }
            val length = minOf(chunkSize, bytes.size - offset)
            out.write(bytes, offset, length)
            out.flush()
            offset += length
            // Small pause so slow printer buffers are not overrun.
            Thread.sleep(12)
        }
    }
}

/** ESC/POS byte building: init, raster image bands, feed and cut. */
object EscPos {

    private const val BAND_ROWS = 256

    fun bitmapToEscPos(bitmap: Bitmap): ByteArray {
        val width = bitmap.width
        val height = bitmap.height
        val widthBytes = (width + 7) / 8
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        val out = java.io.ByteArrayOutputStream()
        // ESC @ initialize, ESC a 1 center alignment.
        out.write(byteArrayOf(0x1B, 0x40))
        out.write(byteArrayOf(0x1B, 0x61, 0x01))

        var y = 0
        while (y < height) {
            val bandHeight = minOf(BAND_ROWS, height - y)
            // GS v 0 m xL xH yL yH : raster bit image, normal density.
            out.write(
                byteArrayOf(
                    0x1D, 0x76, 0x30, 0x00,
                    (widthBytes and 0xFF).toByte(),
                    ((widthBytes shr 8) and 0xFF).toByte(),
                    (bandHeight and 0xFF).toByte(),
                    ((bandHeight shr 8) and 0xFF).toByte()
                )
            )
            for (row in 0 until bandHeight) {
                val base = (y + row) * width
                for (byteIndex in 0 until widthBytes) {
                    var value = 0
                    for (bit in 0 until 8) {
                        val x = byteIndex * 8 + bit
                        if (x < width) {
                            val pixel = pixels[base + x]
                            val r = (pixel shr 16) and 0xFF
                            val g = (pixel shr 8) and 0xFF
                            val b = pixel and 0xFF
                            val luminance = (r * 299 + g * 587 + b * 114) / 1000
                            if (luminance < 160) {
                                value = value or (0x80 shr bit)
                            }
                        }
                    }
                    out.write(value)
                }
            }
            y += bandHeight
        }

        // Feed 4 lines, then partial cut (ignored by printers w/o cutter).
        out.write(byteArrayOf(0x1B, 0x64, 0x04))
        out.write(byteArrayOf(0x1D, 0x56, 0x42, 0x00))
        return out.toByteArray()
    }
}
