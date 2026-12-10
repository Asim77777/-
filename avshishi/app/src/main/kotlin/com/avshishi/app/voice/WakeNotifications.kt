package com.avshishi.app.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.content.getSystemService
import com.avshishi.app.R
import com.avshishi.app.ui.MainActivity

object WakeNotifications {
    /** The quiet, always-on notification while the service listens. */
    const val CHANNEL = "wake"
    /** "Tap to turn the wake word back on" after a restart or a stop by the system. */
    const val CHANNEL_ALERTS = "wake_alerts"
    const val ID_ONGOING = 0x57414B45
    const val ID_TAP_TO_START = 0x57414B46

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService<NotificationManager>() ?: return
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.channel_wake), NotificationManager.IMPORTANCE_LOW).apply {
                    description = context.getString(R.string.channel_wake_desc)
                    setShowBadge(false)
                },
            )
        }
        if (nm.getNotificationChannel(CHANNEL_ALERTS) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ALERTS, "הפעלה מחדש של מילת ההפעלה", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "תזכורת להפעיל את אבשישי אחרי שהטלפון הופעל מחדש"
                },
            )
        }
    }

    private fun openApp(context: Context, code: Int) = PendingIntent.getActivity(
        context, code,
        Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_TAB, "chat"),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun serviceAction(context: Context, action: String, code: Int) = PendingIntent.getService(
        context, code,
        Intent(context, WakeWordService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun ongoing(context: Context, text: String, userPaused: Boolean): Notification {
        ensureChannels(context)
        return NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle("אבשישי")
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openApp(context, 1))
            .addAction(
                0,
                if (userPaused) "המשך להקשיב" else "השהה",
                serviceAction(context, if (userPaused) WakeWordService.ACTION_RESUME else WakeWordService.ACTION_PAUSE, 2),
            )
            .addAction(0, "כבה", serviceAction(context, WakeWordService.ACTION_TURN_OFF, 3))
            .build()
    }

    fun update(context: Context, text: String, userPaused: Boolean) {
        context.getSystemService<NotificationManager>()?.notify(ID_ONGOING, ongoing(context, text, userPaused))
    }

    /** Android does not let an app open the microphone in the background by itself: the user taps once. */
    fun showTapToStart(context: Context, reason: String) {
        ensureChannels(context)
        val nm = context.getSystemService<NotificationManager>() ?: return
        if (!nm.areNotificationsEnabled()) return
        val n = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle("הקש כדי להפעיל את אבשישי")
            .setContentText(reason)
            .setStyle(NotificationCompat.BigTextStyle().bigText(reason))
            .setAutoCancel(true)
            .setContentIntent(openApp(context, 4))
            .build()
        nm.notify(ID_TAP_TO_START, n)
    }

    fun cancelTapToStart(context: Context) {
        context.getSystemService<NotificationManager>()?.cancel(ID_TAP_TO_START)
    }
}
