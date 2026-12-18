package com.homie.app.feature.matching.call

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.homie.app.core.di.ApplicationScope
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

/** "Từ chối" on the incoming-call notification: needs no screen, so the manager declines straight away. */
@AndroidEntryPoint
class CallActionReceiver : BroadcastReceiver() {
    @Inject lateinit var manager: CallManager
    @Inject @ApplicationScope lateinit var scope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != IncomingCallNotifier.DECLINE) return
        val pending = goAsync()
        scope.launch {
            try {
                manager.decline()
            } finally {
                pending.finish()
            }
        }
    }
}
