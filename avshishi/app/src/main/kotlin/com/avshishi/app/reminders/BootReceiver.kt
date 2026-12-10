package com.avshishi.app.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.avshishi.app.AvshishiApp
import com.avshishi.app.voice.WakeNotifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Alarms do not survive a restart or an app update, so they are scheduled again. The wake word
 * cannot restart by itself: Android forbids opening the microphone from here, so one tap is asked.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext as AvshishiApp
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val c = app.container()
                c.rescheduleAllReminders()
                val wakeOn = c.settingsRepo.flow.first().wakeWordEnabled
                if (wakeOn && intent.action != "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED") {
                    WakeNotifications.showTapToStart(
                        context,
                        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) "אבשישי עודכן. הקש כדי לחזור להקשיב למילה \"אבשישי\"."
                        else "הטלפון הופעל מחדש. הקש כדי שאבשישי יחזור להקשיב למילה \"אבשישי\".",
                    )
                }
            } finally {
                pending.finish()
            }
        }
    }
}
