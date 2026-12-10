package com.avshishi.app.reminders

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.content.getSystemService
import com.avshishi.app.R
import com.avshishi.app.ui.MainActivity

object Notifications {
    const val CHANNEL = "reminders"

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService<NotificationManager>() ?: return
        if (nm.getNotificationChannel(CHANNEL) != null) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.channel_reminders), NotificationManager.IMPORTANCE_HIGH).apply {
                description = context.getString(R.string.channel_reminders_desc)
            },
        )
    }

    fun showReminder(context: Context, taskId: Long, title: String) {
        ensureChannel(context)
        val nm = context.getSystemService<NotificationManager>() ?: return
        if (!nm.areNotificationsEnabled()) return
        val open = PendingIntent.getActivity(
            context, taskId.toInt(),
            Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_TAB, "tasks"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        fun action(kind: String, code: Int) = PendingIntent.getBroadcast(
            context, taskId.toInt() * 10 + code,
            Intent(context, ReminderReceiver::class.java).setAction(kind).putExtra(ReminderReceiver.EXTRA_TASK_ID, taskId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle("תזכורת מאבשישי")
            .setContentText(title)
            .setStyle(NotificationCompat.BigTextStyle().bigText(title))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(open)
            .addAction(0, "בוצע", action(ReminderReceiver.ACTION_DONE, 1))
            .addAction(0, "נודניק 10 דק'", action(ReminderReceiver.ACTION_SNOOZE, 2))
            .build()
        nm.notify(taskId.toInt(), n)
    }

    fun cancel(context: Context, taskId: Long) {
        context.getSystemService<NotificationManager>()?.cancel(taskId.toInt())
    }
}
