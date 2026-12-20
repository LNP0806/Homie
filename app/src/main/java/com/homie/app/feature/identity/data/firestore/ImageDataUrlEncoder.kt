package com.homie.app.feature.identity.data.firestore

import android.content.Context
import com.homie.app.core.data.encodeImageUriToDataUrl

internal suspend fun encodeLocalImageToDataUrl(
    context: Context,
    rawUriOrUrl: String,
    maxDimensionPx: Int = 640,
    maxBytes: Int = 120_000
): String = encodeImageUriToDataUrl(context, rawUriOrUrl, maxDimensionPx, maxBytes)
