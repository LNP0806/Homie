package com.homie.app.feature.matching.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

const val CAMERA_DENIED_NOTICE = "Không có quyền camera, chuyển sang gọi thoại"

private fun Context.granted(permission: String) =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

/** What a call may use once the permission flow is over. */
data class CallPermissionResult(val useCamera: Boolean, val notice: String?)

/**
 * Permission flow shared by placing and answering a call: a short explainer, the system prompts, the camera fallback
 * to voice with a notice, and a card with "Mở cài đặt" when the microphone is refused.
 * Returns the function to call when the user taps a call/answer button; [onReady] runs once a call may start.
 */
@Composable
fun rememberCallPermissionGate(onReady: (CallPermissionResult) -> Unit): (needCamera: Boolean) -> Unit {
    val context = LocalContext.current
    var pendingCamera by remember { mutableStateOf(false) }
    var explainer by remember { mutableStateOf(false) }
    var micDenied by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        when {
            !context.granted(Manifest.permission.RECORD_AUDIO) -> micDenied = true
            pendingCamera && !context.granted(Manifest.permission.CAMERA) ->
                onReady(CallPermissionResult(useCamera = false, notice = CAMERA_DENIED_NOTICE))
            else -> onReady(CallPermissionResult(useCamera = pendingCamera, notice = null))
        }
    }

    fun request() {
        val wanted = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (pendingCamera) add(Manifest.permission.CAMERA)
            // Optional: lets the ongoing-call notification show on Android 13+.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        launcher.launch(wanted.toTypedArray())
    }

    if (explainer) {
        AlertDialog(
            onDismissRequest = { explainer = false },
            title = { Text("Cho phép micro và camera") },
            text = {
                val camera = if (pendingCamera) " và camera để gọi video" else ""
                Text("Homie cần micro để gọi thoại$camera. Cuộc gọi không được ghi âm hay ghi hình.")
            },
            confirmButton = { TextButton(onClick = { explainer = false; request() }) { Text("Tiếp tục") } },
            dismissButton = { TextButton(onClick = { explainer = false }) { Text("Để sau") } }
        )
    }
    if (micDenied) {
        AlertDialog(
            onDismissRequest = { micDenied = false },
            title = { Text("Không có quyền micro") },
            text = { Text("Homie cần micro để gọi thoại. Bật quyền trong Cài đặt.") },
            confirmButton = {
                TextButton(onClick = {
                    micDenied = false
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }) { Text("Mở cài đặt") }
            },
            dismissButton = { TextButton(onClick = { micDenied = false }) { Text("Đóng") } }
        )
    }

    return { needCamera ->
        pendingCamera = needCamera
        val micOk = context.granted(Manifest.permission.RECORD_AUDIO)
        val cameraOk = !needCamera || context.granted(Manifest.permission.CAMERA)
        if (micOk && cameraOk) onReady(CallPermissionResult(useCamera = needCamera, notice = null)) else explainer = true
    }
}
