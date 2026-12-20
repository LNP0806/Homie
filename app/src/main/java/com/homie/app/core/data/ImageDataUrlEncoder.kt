package com.homie.app.core.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Compresses a local image URI into a small JPEG `data:image/jpeg;base64,...` URL so photos can
 * be stored safely in Firestore on the free Spark plan (no Storage bucket needed).
 *
 * Uses two-pass `inSampleSize` decoding to avoid OOM on high-megapixel photos, recycles bitmaps
 * in `finally`, and monotonically reduces quality/size to stay under [maxBytes].
 */
suspend fun encodeImageUriToDataUrl(
    context: Context,
    rawUriOrUrl: String,
    maxDimensionPx: Int = 640,
    maxBytes: Int = 140_000
): String = withContext(Dispatchers.IO) {
    val trimmed = rawUriOrUrl.trim()
    if (trimmed.isBlank()) return@withContext ""
    if (trimmed.startsWith("http://") ||
        trimmed.startsWith("https://") ||
        trimmed.startsWith("data:image/")
    ) {
        return@withContext trimmed
    }

    val uri = Uri.parse(trimmed)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
    } ?: throw IllegalStateException("Không đọc được file ảnh đã chọn")

    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
        throw IllegalStateException("Định dạng ảnh không hợp lệ")
    }

    val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx)
    val decodeOpts = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = Bitmap.Config.RGB_565
    }
    val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, decodeOpts)
    } ?: throw IllegalStateException("Định dạng ảnh không hợp lệ")

    var currentBitmap: Bitmap = decoded
    try {
        val scaled = scaleDownIfNeeded(currentBitmap, maxDimensionPx)
        if (scaled !== currentBitmap) {
            currentBitmap.recycle()
            currentBitmap = scaled
        }

        val baos = ByteArrayOutputStream()
        var quality = 72
        currentBitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        while (baos.size() > maxBytes && quality > 25) {
            baos.reset()
            quality = (quality - 15).coerceAtLeast(25)
            currentBitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        }

        while (baos.size() > maxBytes && max(currentBitmap.width, currentBitmap.height) > 240) {
            val nextMax = (max(currentBitmap.width, currentBitmap.height) * 0.75f).roundToInt()
            val smaller = scaleDownIfNeeded(currentBitmap, nextMax)
            if (smaller !== currentBitmap) {
                currentBitmap.recycle()
                currentBitmap = smaller
            }
            baos.reset()
            currentBitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        }

        val base64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        "data:image/jpeg;base64,$base64"
    } finally {
        if (!currentBitmap.isRecycled) {
            currentBitmap.recycle()
        }
    }
}

internal fun computeInSampleSize(width: Int, height: Int, targetMaxDim: Int): Int {
    var sampleSize = 1
    var maxSide = max(width, height)
    while (maxSide / 2 >= targetMaxDim * 2) {
        sampleSize *= 2
        maxSide /= 2
    }
    return sampleSize
}

private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimensionPx: Int): Bitmap {
    val maxSide = max(bitmap.width, bitmap.height)
    if (maxSide <= maxDimensionPx) return bitmap
    val ratio = maxDimensionPx.toFloat() / maxSide.toFloat()
    val newWidth = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
    val newHeight = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
}
