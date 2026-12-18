package com.homie.app.feature.listings.data.firestore

import android.net.Uri
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.StorageReference
import kotlinx.coroutines.tasks.await

/**
 * Uploads a picked image and returns its download URL.
 *
 * `putFile(uri)` alone sends no Content-Type for a picker `content://` URI, and storage.rules only accepts
 * `request.resource.contentType.matches('image/.*')`, so the upload was rejected with 403. The type is read from the
 * ContentResolver (the picker only returns images) and falls back to JPEG, which matches the `.jpg` object names.
 */
internal suspend fun StorageReference.uploadImage(uri: Uri): String {
    val type = storage.app.applicationContext.contentResolver.getType(uri)?.takeIf { it.startsWith("image/") } ?: "image/jpeg"
    putFile(uri, StorageMetadata.Builder().setContentType(type).build()).await()
    return downloadUrl.await().toString()
}
