package com.avshishi.app.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.avshishi.app.ApproveOutcome
import com.avshishi.app.AvshishiApp
import com.avshishi.app.Origin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** "אשר" / "דחה" on an approval notification. Not exported: only our own notifications can send it. */
class ApprovalReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val cardId = intent.getLongExtra(EXTRA_CARD_ID, -1)
        if (cardId < 0) return
        val pending = goAsync()
        val app = context.applicationContext as AvshishiApp
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val assistant = app.container().assistant
                val text = when (intent.action) {
                    ACTION_APPROVE -> when (val r = assistant.approve(cardId, origin = Origin.VOICE)) {
                        is ApproveOutcome.Done -> "✓ ${r.message}"
                        is ApproveOutcome.Simulated -> "◌ ${r.message}"
                        ApproveOutcome.NotFound -> GONE
                        else -> null
                    }
                    ACTION_DENY -> if (assistant.deny(cardId)) "✗ בוטל. לא בוצע דבר." else GONE
                    else -> null
                }
                if (text != null) ApprovalNotifications.showResult(context, cardId, text)
                else ApprovalNotifications.cancel(context, cardId)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_APPROVE = "com.avshishi.assistant.APPROVE"
        const val ACTION_DENY = "com.avshishi.assistant.DENY"
        const val EXTRA_CARD_ID = "card_id"
        private const val GONE = "הבקשה כבר לא בתוקף (אולי האפליקציה הופעלה מחדש). לא בוצע דבר."
    }
}
