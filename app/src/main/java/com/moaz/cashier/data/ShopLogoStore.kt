package com.moaz.cashier.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream

/**
 * Stores the shop logo picked by the manager in the app's private files
 * directory (filesDir/shop_logo_<timestamp>.png|jpg).
 *
 * v1.10.1 fixes for "picked logo shows nowhere":
 * - The picked image is read ONCE into memory. Some gallery/file
 *   providers only honour a single open of the returned Uri (or the
 *   temporary grant expires quickly), so the old bounds/decode/EXIF
 *   triple-open could fail silently on real devices.
 * - Every save uses a UNIQUE file name. The old fixed name meant the
 *   stored path string never changed when replacing a logo (or when a
 *   restored backup pointed at the same path), so StateFlow conflation
 *   and remember(path) kept showing the old/empty bitmap forever.
 * - The written file is decoded back to verify it before success is
 *   reported, and callers now surface a clear error instead of
 *   failing silently.
 *
 * The image is kept exactly as sent — never redesigned, cropped or
 * recolored. It is only downscaled (max [MAX_DIMENSION]px on the
 * longest side, aspect preserved) and recompressed so printing and
 * previews stay light. EXIF rotation from camera photos is applied.
 */
object ShopLogoStore {

    private const val MAX_DIMENSION = 1024
    private const val PREFIX = "shop_logo"
    private const val MAX_SOURCE_BYTES = 25L * 1024 * 1024
    private const val PREVIEW_DIMENSION = 512

    // Single cached preview bitmap (v1.10.14): the top bar, dashboard,
    // settings and invoice card each decoded their own 1024px copy on
    // the main thread, multiplying memory while browsing screens.
    @Volatile private var cachedPreviewPath: String? = null
    @Volatile private var cachedPreviewStamp: Long = 0L
    @Volatile private var cachedPreview: Bitmap? = null

    /**
     * Copies the image at [uri] into filesDir and returns its absolute
     * path, or null if the image could not be read/decoded/written.
     * Any previously saved logo file is replaced.
     */
    fun saveLogo(context: Context, uri: Uri): String? {
        val appContext = context.applicationContext
        // Best effort: keep read access if the provider offers it.
        // GetContent usually does not, and the copy below makes it
        // unnecessary — this only helps providers that do grant it.
        try {
            appContext.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (e: Exception) {
            // Not offered by this provider; the internal copy is enough.
        }
        val bytes = try {
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                readCapped(input)
            }
        } catch (e: Exception) {
            null
        } ?: return null
        return saveLogoBytes(appContext, bytes)
    }

    /**
     * Decodes [bytes] (a picked image or a backup-restored logo),
     * downscales it, writes it under a unique name, verifies the
     * written file decodes, removes older logo files, and returns the
     * new absolute path — or null on any failure.
     */
    fun saveLogoBytes(context: Context, bytes: ByteArray): String? {
        if (bytes.isEmpty() || bytes.size > MAX_SOURCE_BYTES) return null
        return try {
            val appContext = context.applicationContext

            // 1) Bounds first, so a huge photo is never decoded full-size.
            val bounds = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            // 2) Decode downsampled close to MAX_DIMENSION.
            val options = BitmapFactory.Options().apply {
                inSampleSize = calculateSampleSize(
                    bounds.outWidth, bounds.outHeight, MAX_DIMENSION
                )
            }
            var bitmap = BitmapFactory.decodeByteArray(
                bytes, 0, bytes.size, options
            ) ?: return null

            // 3) EXIF orientation (camera photos), from the same bytes.
            bitmap = applyExifOrientation(bytes, bitmap)

            // 4) Exact downscale, aspect preserved.
            bitmap = scaleDown(bitmap, MAX_DIMENSION)

            // 5) PNG when the logo has transparency, JPEG otherwise.
            val hasAlpha = bitmap.hasAlpha()
            val extension = if (hasAlpha) "png" else "jpg"
            val format = if (hasAlpha) {
                Bitmap.CompressFormat.PNG
            } else {
                Bitmap.CompressFormat.JPEG
            }

            // Unique name every save: the stored path always changes,
            // so flows and remember(path) refresh immediately.
            val outFile = File(
                appContext.filesDir,
                "${PREFIX}_${System.currentTimeMillis()}.$extension"
            )
            val written = FileOutputStream(outFile).use { output ->
                bitmap.compress(format, 90, output)
            }
            if (!written || !outFile.exists() || outFile.length() == 0L) {
                outFile.delete()
                return null
            }
            // Verify the file on disk really decodes before reporting
            // success — a logo that cannot be read back must never be
            // stored as if it worked.
            if (loadBitmap(outFile.absolutePath) == null) {
                outFile.delete()
                return null
            }
            // Remove older logo files only after the new one verified.
            appContext.filesDir.listFiles()?.forEach { file ->
                if (file.name.startsWith(PREFIX) && file != outFile) {
                    file.delete()
                }
            }
            outFile.absolutePath
        } catch (e: OutOfMemoryError) {
            // A huge image must fail the save, never kill the app.
            null
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Newest logo file already in internal storage, or null. Used to
     * self-heal when the stored setting is blank or points at a file
     * that no longer exists (e.g. restored on another device) while a
     * previously copied logo is still on this device.
     */
    fun existingLogoPath(context: Context): String? {
        return try {
            context.applicationContext.filesDir.listFiles()
                ?.filter {
                    it.isFile && it.name.startsWith(PREFIX) &&
                        it.length() > 0L
                }
                ?.maxByOrNull { it.lastModified() }
                ?.absolutePath
                ?.takeIf { loadBitmap(it) != null }
        } catch (e: Exception) {
            null
        }
    }

    /** Deletes the logo file at [path] (no-op for null/blank/missing). */
    fun deleteLogo(path: String?) {
        if (path.isNullOrBlank()) return
        try {
            val file = File(path)
            // Security: only our own logo files may be deleted.
            if (!file.name.startsWith(PREFIX)) return
            file.delete()
        } catch (e: Exception) {
            // Best effort only — a leftover file is harmless.
        }
    }

    /** Deletes every stored logo file (used when the owner removes it). */
    fun deleteAllLogos(context: Context) {
        try {
            context.applicationContext.filesDir.listFiles()?.forEach { file ->
                if (file.name.startsWith(PREFIX)) file.delete()
            }
        } catch (e: Exception) {
            // Best effort only.
        }
    }

    /**
     * Loads the logo at [path] as a [Bitmap] (downsampled to at most
     * [MAX_DIMENSION]px) for Compose preview via `asImageBitmap()`,
     * or null if the path is missing/unreadable.
     */
    fun loadBitmap(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        return try {
            val file = File(path)
            if (!file.exists() || file.length() == 0L) return null
            val bounds = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val options = BitmapFactory.Options().apply {
                inSampleSize = calculateSampleSize(
                    bounds.outWidth, bounds.outHeight, MAX_DIMENSION
                )
            }
            BitmapFactory.decodeFile(path, options)
        } catch (e: OutOfMemoryError) {
            null
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Cached 512px preview for Compose (v1.10.14). One bitmap is
     * shared by every logo surface instead of a fresh 1024px decode
     * per surface; invalidated when the file path/stamp changes.
     */
    @Synchronized
    fun loadPreviewBitmap(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        val stamp = logoVersion(path)
        val cached = cachedPreview
        if (cached != null && cachedPreviewPath == path &&
            cachedPreviewStamp == stamp && !cached.isRecycled
        ) {
            return cached
        }
        val decoded = decodeDownsampled(path, PREVIEW_DIMENSION)
        cachedPreviewPath = path
        cachedPreviewStamp = stamp
        cachedPreview = decoded
        return decoded
    }

    /** Bounds-only readability check; decodes no pixels. */
    fun hasReadableLogo(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        return try {
            val file = File(path)
            if (!file.exists() || file.length() == 0L) return false
            val bounds = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeFile(path, bounds)
            bounds.outWidth > 0 && bounds.outHeight > 0
        } catch (e: OutOfMemoryError) {
            false
        } catch (e: Exception) {
            false
        }
    }

    private fun decodeDownsampled(path: String, maxDimension: Int): Bitmap? {
        return try {
            val file = File(path)
            if (!file.exists() || file.length() == 0L) return null
            val bounds = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val options = BitmapFactory.Options().apply {
                inSampleSize = calculateSampleSize(
                    bounds.outWidth, bounds.outHeight, maxDimension
                )
            }
            BitmapFactory.decodeFile(path, options)
        } catch (e: OutOfMemoryError) {
            null
        } catch (e: Exception) {
            null
        }
    }

    /** File modification stamp, so previews refresh when a file changes. */
    fun logoVersion(path: String?): Long {
        if (path.isNullOrBlank()) return 0L
        return try {
            File(path).lastModified()
        } catch (e: Exception) {
            0L
        }
    }

    /** Base64 of the stored logo file, for backup export. */
    fun readLogoBase64(path: String?): String? {
        if (path.isNullOrBlank()) return null
        return try {
            val file = File(path)
            if (!file.name.startsWith(PREFIX) ||
                !file.exists() || file.length() == 0L ||
                file.length() > MAX_SOURCE_BYTES
            ) {
                null
            } else {
                Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
            }
        } catch (e: Exception) {
            null
        }
    }

    /** Restores a logo from backup [base64]; returns the new path. */
    fun writeLogoFromBase64(context: Context, base64: String?): String? {
        if (base64.isNullOrBlank()) return null
        val bytes = try {
            Base64.decode(base64, Base64.DEFAULT)
        } catch (e: Exception) {
            null
        } ?: return null
        return saveLogoBytes(context, bytes)
    }

    private fun readCapped(input: java.io.InputStream): ByteArray? {
        val buffer = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(chunk)
            if (read < 0) break
            total += read
            if (total > MAX_SOURCE_BYTES) return null
            buffer.write(chunk, 0, read)
        }
        return buffer.toByteArray().takeIf { it.isNotEmpty() }
    }

    private fun calculateSampleSize(
        width: Int,
        height: Int,
        maxDimension: Int
    ): Int {
        var sampleSize = 1
        var w = width
        var h = height
        while (w / 2 >= maxDimension || h / 2 >= maxDimension) {
            if (maxOf(w, h) / 2 < maxDimension) break
            w /= 2
            h /= 2
            sampleSize *= 2
        }
        return sampleSize
    }

    private fun scaleDown(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= maxDimension) return bitmap
        val scale = maxDimension.toFloat() / longest.toFloat()
        val newWidth = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val newHeight = (bitmap.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }

    private fun applyExifOrientation(bytes: ByteArray, bitmap: Bitmap): Bitmap {
        return try {
            val orientation = ExifInterface(ByteArrayInputStream(bytes))
                .getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL ->
                    matrix.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL ->
                    matrix.postScale(1f, -1f)
                else -> return bitmap
            }
            Bitmap.createBitmap(
                bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
            )
        } catch (e: Exception) {
            bitmap
        }
    }
}
