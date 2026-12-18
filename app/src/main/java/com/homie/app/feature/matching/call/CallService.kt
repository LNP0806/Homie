package com.homie.app.feature.matching.call

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.homie.app.MainActivity

private const val CHANNEL_ID = "homie_calls"
private const val NOTIFICATION_ID = 4201
private const val EXTRA_VIDEO = "video"
private const val EXTRA_PEER = "peer"

/** Intent extra of [MainActivity] that asks the app to show the call screen (ongoing-call notification tap). */
const val EXTRA_OPEN_CALL = "com.homie.app.OPEN_CALL"

/** Intent extra of [MainActivity]: "Trả lời" on the incoming-call notification; the call screen runs the permission flow. */
const val EXTRA_ANSWER_CALL = "com.homie.app.ANSWER_CALL"

/**
 * Foreground service of a running call: keeps the microphone (and camera for video) alive after Home and shows the
 * ongoing-call notification that returns to the call. Its type follows the media actually in use (design decision 10).
 */
class CallService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val video = intent?.getBooleanExtra(EXTRA_VIDEO, false) == true && has(Manifest.permission.CAMERA)
        val peer = intent?.getStringExtra(EXTRA_PEER).orEmpty()
        // startForegroundService() obliges this service to call startForeground() first thing, so it is always attempted
        // here; callers only start the service when the microphone permission exists (see ServiceCallForeground), and a
        // repeated start while running re-runs this with the new types (camera toggled).
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(peer), serviceType(video))
        } catch (e: Exception) {
            // The permission was revoked between the check and now: the call goes on without the foreground protection.
            Log.w("CallService", "Cannot run as a foreground service: ${e.message}")
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun has(permission: String) =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun serviceType(video: Boolean): Int =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            0
        } else {
            (if (has(Manifest.permission.RECORD_AUDIO)) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0) or
                (if (video) ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA else 0)
        }

    private fun notification(peer: String): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Cuộc gọi", NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(EXTRA_OPEN_CALL, true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.sym_action_call)
            .setContentTitle("Đang trong cuộc gọi")
            .setContentText(peer.ifBlank { "Homie" })
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setContentIntent(open)
            .build()
    }

    companion object {
        fun start(context: Context, video: Boolean, peerName: String) {
            val intent = Intent(context, CallService::class.java).putExtra(EXTRA_VIDEO, video).putExtra(EXTRA_PEER, peerName)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, CallService::class.java))
        }
    }
}

class ServiceCallForeground(private val context: Context) : CallForeground {
    override fun onCallActive(video: Boolean, peerName: String) {
        // A microphone-type service cannot start without the permission (it would crash on Android 14): skip it, the call runs.
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Log.w("CallService", "No microphone permission: no foreground service")
            return
        }
        try {
            CallService.start(context, video, peerName)
        } catch (e: Exception) {
            // Android 12+ refuses to start a foreground service from the background.
            Log.w("CallService", "Foreground service not started: ${e.message}")
        }
    }
    override fun onCallInactive() = CallService.stop(context)
}
