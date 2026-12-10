package com.avshishi.app.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.avshishi.app.AvshishiApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Alarms do not survive a restart or an app update, so they are scheduled again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext as AvshishiApp
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                app.container().rescheduleAllReminders()
            } finally {
                pending.finish()
            }
        }
    }
}
