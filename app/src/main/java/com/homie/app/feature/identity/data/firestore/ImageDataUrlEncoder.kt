package com.homie.app.feature.identity.data.firestore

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
 * Compresses a local image URI into a small JPEG `data:image/jpeg;base64,...` URL so eKYC and
 * profile photos can be stored directly in Firestore on the free Spark plan (no Storage bucket needed).
 *
 * Keeps each image well under [maxBytes] (default ~160 KB) so 3 KYC images fit comfortably within
 * Firestore's 1 MiB document size limit even after base64 expansion (~33%).
 */
internal suspend fun encodeLocalImageToDataUrl(
    context: Context,
    rawUriOrUrl: String,
    maxDimensionPx: Int = 640,
    maxBytes: Int = 160_000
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
    val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        ?: throw IllegalStateException("Không đọc được file ảnh đã chọn")

    val original = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
        ?: throw IllegalStateException("Định dạng ảnh không hợp lệ")

    val scaled = scaleDownIfNeeded(original, maxDimensionPx)
    if (scaled !== original) {
        original.recycle()
    }

    val baos = ByteArrayOutputStream()
    var quality = 70
    scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
    while (baos.size() > maxBytes && quality > 25) {
        baos.reset()
        quality -= 15
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
    }

    // If still too large at quality 25, shrink dimensions further.
    var finalBitmap = scaled
    while (baos.size() > maxBytes && max(finalBitmap.width, finalBitmap.height) > 280) {
        val smaller = scaleDownIfNeeded(finalBitmap, (max(finalBitmap.width, finalBitmap.height) * 0.75f).roundToInt())
        if (smaller !== finalBitmap) finalBitmap.recycle()
        finalBitmap = smaller
        baos.reset()
        finalBitmap.compress(Bitmap.CompressFormat.JPEG, 40, baos)
    }
    finalBitmap.recycle()

    val base64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
    "data:image/jpeg;base64,$base64"
}

private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimensionPx: Int): Bitmap {
    val maxSide = max(bitmap.width, bitmap.height)
    if (maxSide <= maxDimensionPx) return bitmap
    val ratio = maxDimensionPx.toFloat() / maxSide.toFloat()
    val newWidth = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
    val newHeight = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
}
