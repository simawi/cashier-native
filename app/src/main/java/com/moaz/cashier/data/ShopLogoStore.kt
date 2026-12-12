package com.moaz.cashier.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

/**
 * Stores the shop logo picked by the manager in the app's private files
 * directory (filesDir/shop_logo.png|jpg).
 *
 * The image is kept exactly as sent — never redesigned, cropped or
 * recolored. It is only downscaled (max [MAX_DIMENSION]px on the longest
 * side, aspect preserved) and recompressed so printing and previews stay
 * light. EXIF rotation from camera photos is applied so the logo is not
 * stored sideways.
 *
 * All functions fail gracefully: [saveLogo] and [loadBitmap] return null
 * instead of throwing.
 */
object ShopLogoStore {

    private const val MAX_DIMENSION = 1024
    private const val BASE_NAME = "shop_logo"

    /**
     * Copies the image at [uri] into filesDir and returns its absolute
     * path, or null if the image could not be read/decoded/written.
     * Any previously saved logo file is replaced.
     */
    fun saveLogo(context: Context, uri: Uri): String? {
        return try {
            val resolver = context.contentResolver

            // 1) Bounds first, so a huge photo is never decoded at full size.
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            } ?: return null
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            // 2) Decode downsampled close to MAX_DIMENSION.
            val options = BitmapFactory.Options().apply {
                inSampleSize = calculateSampleSize(
                    bounds.outWidth,
                    bounds.outHeight,
                    MAX_DIMENSION
                )
            }
            var bitmap = resolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, options)
            } ?: return null

            // 3) Apply EXIF orientation (camera photos), if present.
            bitmap = applyExifOrientation(context, uri, bitmap)

            // 4) Exact downscale to MAX_DIMENSION, aspect preserved.
            bitmap = scaleDown(bitmap, MAX_DIMENSION)

            // 5) PNG when the logo has transparency, JPEG otherwise.
            val hasAlpha = bitmap.hasAlpha()
            val extension = if (hasAlpha) "png" else "jpg"
            val format = if (hasAlpha) {
                Bitmap.CompressFormat.PNG
            } else {
                Bitmap.CompressFormat.JPEG
            }

            // Remove a previous logo in either format before writing.
            File(context.filesDir, "$BASE_NAME.png").delete()
            File(context.filesDir, "$BASE_NAME.jpg").delete()
            File(context.filesDir, "$BASE_NAME.img").delete()

            val outFile = File(context.filesDir, "$BASE_NAME.$extension")
            val written = FileOutputStream(outFile).use { output ->
                bitmap.compress(format, 90, output)
            }
            if (!written || !outFile.exists() || outFile.length() == 0L) {
                outFile.delete()
                return null
            }
            outFile.absolutePath
        } catch (e: Exception) {
            null
        }
    }

    /** Deletes the logo file at [path] (no-op for null/blank/missing). */
    fun deleteLogo(path: String?) {
        if (path.isNullOrBlank()) return
        try {
            File(path).delete()
        } catch (e: Exception) {
            // Best effort only — a leftover file is harmless.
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
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val options = BitmapFactory.Options().apply {
                inSampleSize = calculateSampleSize(
                    bounds.outWidth,
                    bounds.outHeight,
                    MAX_DIMENSION
                )
            }
            BitmapFactory.decodeFile(path, options)
        } catch (e: Exception) {
            null
        }
    }

    private fun calculateSampleSize(width: Int, height: Int, maxDimension: Int): Int {
        var sampleSize = 1
        var w = width
        var h = height
        while (w / 2 >= maxDimension || h / 2 >= maxDimension) {
            // Only keep halving while the result stays at/above the cap on
            // at least one side; the exact scale happens afterwards.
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

    private fun applyExifOrientation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        return try {
            val orientation = context.contentResolver.openInputStream(uri)?.use { input ->
                ExifInterface(input).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
                else -> return bitmap
            }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (e: Exception) {
            bitmap
        }
    }
}
