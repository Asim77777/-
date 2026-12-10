package com.avshishi.app.reminders

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.content.getSystemService
import com.avshishi.app.ActionExecutor
import com.avshishi.app.ApprovalCardModel
import com.avshishi.app.R
import com.avshishi.app.ui.Format
import com.avshishi.app.ui.MainActivity
import com.avshishi.core.policy.ProposedAction

/**
 * A proposal from a spoken request, waiting for a tap. Approving needs the phone unlocked;
 * a cloud request only opens the app, where the exact text that would be sent is shown.
 */
object ApprovalNotifications {
    const val CHANNEL = "approvals"
    private const val BASE_ID = 0x41500000

    fun notificationId(cardId: Long) = BASE_ID + (cardId and 0xFFFFF).toInt()

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService<NotificationManager>() ?: return
        if (nm.getNotificationChannel(CHANNEL) != null) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.channel_approvals), NotificationManager.IMPORTANCE_HIGH).apply {
                description = context.getString(R.string.channel_approvals_desc)
            },
        )
    }

    fun title(a: ProposedAction): String = when (a) {
        is ProposedAction.CreateTask -> "משימה מוצעת"
        is ProposedAction.SaveMemory -> "לשמור בזיכרון?"
        is ProposedAction.DeleteMemory -> "למחוק מהזיכרון?"
        is ProposedAction.SendToCloud -> "שליחה ל-${a.provider} מחכה לבדיקה שלך"
        is ProposedAction.External -> "פעולה חיצונית (סימולציה): ${ActionExecutor.kindName(a.kind)}"
    }

    fun detail(a: ProposedAction): String = when (a) {
        is ProposedAction.CreateTask -> "${a.title}\nמועד: ${Format.due(a.due)}"
        is ProposedAction.SaveMemory -> a.content
        is ProposedAction.DeleteMemory -> a.content
        is ProposedAction.SendToCloud -> "פתח את אבשישי כדי לראות בדיוק מה יישלח, ולהחליט."
        is ProposedAction.External -> "${a.summary}\nבגרסה הזו רק יירשם ביומן, לא יבוצע."
    }

    fun show(context: Context, card: ApprovalCardModel) {
        ensureChannel(context)
        val nm = context.getSystemService<NotificationManager>() ?: return
        if (!nm.areNotificationsEnabled()) return
        val id = notificationId(card.id)
        val open = PendingIntent.getActivity(
            context, id,
            Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_TAB, "chat"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        fun answer(kind: String, code: Int) = PendingIntent.getBroadcast(
            context, id * 4 + code,
            Intent(context, ApprovalReceiver::class.java).setAction(kind).putExtra(ApprovalReceiver.EXTRA_CARD_ID, card.id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = detail(card.action)
        val b = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle(title(card.action))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            // Hidden on the lock screen: only the title shows until the phone is unlocked.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_tile)
                    .setContentTitle("אבשישי מחכה לאישור שלך").build(),
            )
            .setContentIntent(open)
            .setAutoCancel(false)
        if (card.action !is ProposedAction.SendToCloud) {
            b.addAction(
                NotificationCompat.Action.Builder(0, "אשר", answer(ApprovalReceiver.ACTION_APPROVE, 1))
                    .setAuthenticationRequired(true)
                    .build(),
            )
        }
        b.addAction(
            NotificationCompat.Action.Builder(0, "דחה", answer(ApprovalReceiver.ACTION_DENY, 2)).build(),
        )
        nm.notify(id, b.build())
    }

    fun cancel(context: Context, cardId: Long) {
        context.getSystemService<NotificationManager>()?.cancel(notificationId(cardId))
    }

    /** A short result in place of the approval, so the user sees what happened. */
    fun showResult(context: Context, cardId: Long, text: String) {
        ensureChannel(context)
        val nm = context.getSystemService<NotificationManager>() ?: return
        if (!nm.areNotificationsEnabled()) return
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle("אבשישי")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .setTimeoutAfter(60_000)
            .setAutoCancel(true)
            .build()
        nm.notify(notificationId(cardId), n)
    }
}
