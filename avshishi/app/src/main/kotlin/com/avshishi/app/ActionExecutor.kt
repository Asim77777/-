package com.avshishi.app

import com.avshishi.app.data.AuditOutcome
import com.avshishi.app.data.AuditType
import com.avshishi.app.data.MemoryEntity
import com.avshishi.app.data.TaskEntity
import com.avshishi.core.intent.ExternalKind
import com.avshishi.core.policy.ApprovalOutcome
import com.avshishi.core.policy.ProposedAction
import com.avshishi.core.policy.UserResponse
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Where approved actions land. Implemented by the app container, faked in tests. */
interface ExecutorPorts {
    suspend fun addTask(task: TaskEntity): Long
    suspend fun addMemory(memory: MemoryEntity): Long
    suspend fun deleteMemory(id: Long)
    fun scheduleReminder(taskId: Long, atMillis: Long, title: String)
    suspend fun audit(type: AuditType, description: String, outcome: AuditOutcome)
}

sealed interface ExecutionResult {
    data class Done(val message: String) : ExecutionResult
    data class Simulated(val message: String) : ExecutionResult
    data object ProceedToCloud : ExecutionResult
    data object Rejected : ExecutionResult
}

/** The only place where a proposed action becomes real, and only after an explicit approval. */
class ActionExecutor(
    private val ports: ExecutorPorts,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private val fmt = DateTimeFormatter.ofPattern("dd/MM HH:mm")

    suspend fun resolve(action: ProposedAction, response: UserResponse?): ExecutionResult {
        val outcome = ApprovalOutcome.from(response)
        if (!outcome.execute) {
            ports.audit(typeOf(action), describe(action), if (outcome.response == UserResponse.DENY) AuditOutcome.DENIED else AuditOutcome.DISMISSED)
            return ExecutionResult.Rejected
        }
        return run(action, AuditOutcome.APPROVED)
    }

    /** For the few actions the policy allows without a prompt (explicit "remember that…"). */
    suspend fun automatic(action: ProposedAction): ExecutionResult = run(action, AuditOutcome.AUTOMATIC)

    private suspend fun run(action: ProposedAction, outcome: AuditOutcome): ExecutionResult = when (action) {
        is ProposedAction.CreateTask -> {
            val dueMillis = action.due?.atZone(zone)?.toInstant()?.toEpochMilli()
            val id = ports.addTask(
                TaskEntity(title = action.title, notes = action.notes, category = action.category, dueAt = dueMillis, reminderAt = dueMillis),
            )
            if (dueMillis != null && dueMillis > nowMillis()) ports.scheduleReminder(id, dueMillis, action.title)
            ports.audit(AuditType.TASK, describe(action), outcome)
            ExecutionResult.Done("המשימה נוצרה: ${action.title}")
        }
        is ProposedAction.SaveMemory -> {
            ports.addMemory(MemoryEntity(content = action.content, notebook = action.notebook, source = if (action.explicit) "user" else "suggested"))
            ports.audit(AuditType.MEMORY, describe(action), outcome)
            ExecutionResult.Done("נשמר בזיכרון")
        }
        is ProposedAction.DeleteMemory -> {
            ports.deleteMemory(action.id)
            ports.audit(AuditType.MEMORY, describe(action), outcome)
            ExecutionResult.Done("נמחק מהזיכרון")
        }
        is ProposedAction.SendToCloud -> {
            ports.audit(AuditType.CLOUD, describe(action), outcome)
            ExecutionResult.ProceedToCloud
        }
        is ProposedAction.External -> {
            ports.audit(AuditType.EXTERNAL, describe(action), AuditOutcome.SIMULATED)
            ExecutionResult.Simulated("סימולציה בלבד: ${kindName(action.kind)} נרשם ביומן ולא בוצע")
        }
    }

    private fun typeOf(a: ProposedAction) = when (a) {
        is ProposedAction.CreateTask -> AuditType.TASK
        is ProposedAction.SaveMemory, is ProposedAction.DeleteMemory -> AuditType.MEMORY
        is ProposedAction.SendToCloud -> AuditType.CLOUD
        is ProposedAction.External -> AuditType.EXTERNAL
    }

    fun describe(a: ProposedAction): String = when (a) {
        is ProposedAction.CreateTask -> "משימה: ${a.title}" + (a.due?.let { " (${it.format(fmt)})" } ?: "")
        is ProposedAction.SaveMemory -> "שמירה בזיכרון: ${a.content}"
        is ProposedAction.DeleteMemory -> "מחיקה מהזיכרון: ${a.content}"
        is ProposedAction.SendToCloud -> "שליחה ל-${a.provider}: ${a.payload}"
        is ProposedAction.External -> "${kindName(a.kind)}: ${a.summary}"
    }

    companion object {
        fun kindName(k: ExternalKind) = when (k) {
            ExternalKind.EMAIL -> "מייל"
            ExternalKind.MESSAGE -> "הודעה"
            ExternalKind.CALL -> "שיחת טלפון"
            ExternalKind.CALENDAR -> "יומן"
            ExternalKind.PAYMENT -> "תשלום"
            ExternalKind.SMART_HOME -> "בית חכם"
            ExternalKind.NAVIGATION -> "ניווט"
            ExternalKind.FILES -> "קבצים"
        }
    }
}
