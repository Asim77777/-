package com.avshishi.app.data

/** What kind of event an audit entry records. */
enum class AuditType { TASK, MEMORY, CLOUD, EXTERNAL, BLOCKED, SETTINGS, SECURITY, MODEL, BACKUP, VOICE, ERROR }

/** How it ended. */
enum class AuditOutcome { APPROVED, DENIED, DISMISSED, AUTOMATIC, BLOCKED, SIMULATED, INFO, FAILED }

/** Important actions, approvals, refusals, changes and failures. Not every internal step (blueprint §11). */
class AuditLog(private val dao: AuditDao) {
    suspend fun log(type: AuditType, description: String, outcome: AuditOutcome) {
        dao.insert(AuditEntity(type = type.name, description = description.take(500), outcome = outcome.name))
    }

    fun observe() = dao.observeRecent()
}
