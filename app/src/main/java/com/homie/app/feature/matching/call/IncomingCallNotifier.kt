package com.homie.app.feature.matching.call

import android.app.Activity
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import com.homie.app.MainActivity

private const val CHANNEL_ID = "homie_incoming_calls"
private const val NOTIFICATION_ID = 4202
private const val ACTION_DECLINE = "com.homie.app.DECLINE_CALL"

/**
 * The incoming-call alert, owned by [CallManager] and independent of every screen (so it also works when the app is in
 * the background): the system ringtone with vibration, plus a high-priority call-style notification with "Trả lời" and
 * "Từ chối" and a full-screen intent to the call screen. While the app is in the foreground the in-app screen is
 * enough, so only the ringing runs; the notification appears as soon as the app goes to the background.
 *
 * Reusable by a push handler (P6.2): build the [CallSession] from the message and call [ring] / [stop].
 */
class IncomingCallNotifier(context: Context) : CallAlerter, Application.ActivityLifecycleCallbacks {
    private val app = context.applicationContext as Application
    private val notifications = NotificationManagerCompat.from(app)
    private var current: CallSession? = null
    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null
    private var startedActivities = 0

    init {
        app.registerActivityLifecycleCallbacks(this)
    }

    @Synchronized
    override fun ring(session: CallSession) {
        current = session
        startRinging()
        if (startedActivities == 0) post(session)
    }

    @Synchronized
    override fun stop() {
        current = null
        ringtone?.stop()
        ringtone = null
        vibrator?.cancel()
        vibrator = null
        notifications.cancel(NOTIFICATION_ID)
    }

    // ---- foreground / background ----

    @Synchronized
    override fun onActivityStarted(activity: Activity) {
        startedActivities++
        if (startedActivities == 1) notifications.cancel(NOTIFICATION_ID)
    }

    @Synchronized
    override fun onActivityStopped(activity: Activity) {
        startedActivities = (startedActivities - 1).coerceAtLeast(0)
        if (startedActivities == 0) current?.let { post(it) }
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit

    // ---- ringing ----

    private fun startRinging() {
        if (ringtone != null) return
        ringtone = RingtoneManager.getRingtone(app, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE))?.also {
            it.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) it.isLooping = true
            it.play()
        }
        vibrator = vibratorOf(app)?.also { it.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 800), 0)) }
    }

    private fun vibratorOf(context: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

    // ---- notification ----

    private fun post(session: CallSession) {
        if (!notifications.areNotificationsEnabled()) return
        val manager = app.getSystemService(NotificationManager::class.java)
        // The channel is silent: ringing and vibration are owned by this class so they stop with the state, not on a timer.
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Cuộc gọi đến", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
        )
        if (Build.VERSION.SDK_INT >= 34 && !manager.canUseFullScreenIntent()) {
            // The user turned "full-screen notifications" off: the system shows this as a heads-up instead.
            Log.i("IncomingCall", "Full-screen intent not allowed, heads-up only")
        }
        val open = activity(0, answer = false)
        val answer = activity(1, answer = true)
        val decline = PendingIntent.getBroadcast(
            app, 2, Intent(app, CallActionReceiver::class.java).setAction(ACTION_DECLINE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val caller = Person.Builder().setName(session.peer.name).setImportant(true).build()
        val notification = NotificationCompat.Builder(app, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.sym_action_call)
            .setContentText(if (session.isVideo) "Cuộc gọi video đến" else "Cuộc gọi thoại đến")
            .setStyle(NotificationCompat.CallStyle.forIncomingCall(caller, decline, answer).setIsVideo(session.isVideo))
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)
            .setTimeoutAfter(RING_WINDOW_MS)
            .build()
        try {
            notifications.notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            Log.w("IncomingCall", "Notification not shown: ${e.message}")
        }
    }

    private fun activity(requestCode: Int, answer: Boolean): PendingIntent = PendingIntent.getActivity(
        app, requestCode,
        Intent(app, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(EXTRA_OPEN_CALL, true)
            .putExtra(EXTRA_ANSWER_CALL, answer),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    companion object {
        const val DECLINE = ACTION_DECLINE
    }
}
