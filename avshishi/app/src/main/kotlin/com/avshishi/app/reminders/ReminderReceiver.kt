package com.avshishi.app.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.avshishi.app.AvshishiApp
import com.avshishi.app.data.AuditOutcome
import com.avshishi.app.data.AuditType
import com.avshishi.app.data.TaskStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1)
        if (taskId < 0) return
        val pending = goAsync()
        val app = context.applicationContext as AvshishiApp
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val c = app.container()
                val task = c.db.tasks().get(taskId)
                when (intent.action) {
                    ACTION_FIRE -> if (task != null && task.status == TaskStatus.OPEN) {
                        Notifications.showReminder(context, taskId, task.title)
                    }
                    ACTION_DONE -> if (task != null) {
                        // The user pressed "done" on the notification: that press is the approval.
                        c.db.tasks().update(task.copy(status = TaskStatus.DONE, reminderAt = null))
                        c.audit.log(AuditType.TASK, "סומנה כבוצעה מההתראה: ${task.title}", AuditOutcome.APPROVED)
                        Notifications.cancel(context, taskId)
                    }
                    ACTION_SNOOZE -> if (task != null) {
                        val at = System.currentTimeMillis() + 10 * 60_000L
                        c.db.tasks().update(task.copy(reminderAt = at))
                        c.alarms.schedule(taskId, at, task.title)
                        Notifications.cancel(context, taskId)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_FIRE = "com.avshishi.assistant.REMINDER_FIRE"
        const val ACTION_DONE = "com.avshishi.assistant.REMINDER_DONE"
        const val ACTION_SNOOZE = "com.avshishi.assistant.REMINDER_SNOOZE"
        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_TITLE = "title"
    }
}
