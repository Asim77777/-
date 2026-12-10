package com.avshishi.app.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.content.getSystemService

/** Schedules reminders for approved tasks. Exact when Android allows it, otherwise within ~10 minutes. */
class AlarmScheduler(private val context: Context) {
    private val am: AlarmManager = context.getSystemService()!!

    val canScheduleExact: Boolean get() = am.canScheduleExactAlarms()

    private fun pending(taskId: Long, title: String?): PendingIntent = PendingIntent.getBroadcast(
        context, taskId.toInt(),
        Intent(context, ReminderReceiver::class.java)
            .setAction(ReminderReceiver.ACTION_FIRE)
            .putExtra(ReminderReceiver.EXTRA_TASK_ID, taskId)
            .apply { title?.let { putExtra(ReminderReceiver.EXTRA_TITLE, it) } },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun schedule(taskId: Long, atMillis: Long, title: String) {
        if (atMillis <= System.currentTimeMillis()) return
        val pi = pending(taskId, title)
        if (canScheduleExact) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
        } else {
            am.setWindow(AlarmManager.RTC_WAKEUP, atMillis, 10 * 60_000L, pi)
        }
    }

    fun cancel(taskId: Long) = am.cancel(pending(taskId, null))
}
