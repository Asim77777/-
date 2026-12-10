package com.avshishi.core.agent

import com.avshishi.core.intent.ExternalKind
import com.avshishi.core.policy.ProposedAction
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.LocalDateTime

data class ParsedReply(val text: String, val actions: List<ProposedAction>)

/** Pulls ```action {json}``` proposals out of a model reply. Invalid proposals are dropped, never guessed. */
object ActionProposalParser {
    private val block = Regex("```(action|json)?[ \\t]*\\n?(.*?)```", RegexOption.DOT_MATCHES_ALL)
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(reply: String): ParsedReply {
        val actions = mutableListOf<ProposedAction>()
        val text = block.replace(reply) { m ->
            val label = m.groupValues[1]
            val body = m.groupValues[2].trim()
            if (label.isEmpty() && !body.startsWith("{")) return@replace m.value
            runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()?.let { obj -> toAction(obj)?.let(actions::add) }
            ""
        }
        return ParsedReply(text.trim(), actions)
    }

    private fun JsonObject.str(key: String): String? = this[key]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.trim()

    private fun toAction(obj: JsonObject): ProposedAction? = when (obj.str("type")) {
        "create_task", "task", "reminder" -> obj.str("title")?.takeIf { it.isNotBlank() }?.let { title ->
            ProposedAction.CreateTask(
                title = title,
                due = obj.str("due")?.let(::parseDate),
                category = obj.str("category")?.takeIf { it.isNotBlank() } ?: "כללי",
                notes = obj.str("notes") ?: "",
            )
        }
        "remember", "memory" -> obj.str("content")?.takeIf { it.isNotBlank() }?.let {
            ProposedAction.SaveMemory(it, explicit = false, notebook = obj.str("notebook")?.takeIf { n -> n.isNotBlank() } ?: "כללי")
        }
        "external" -> {
            val kind = obj.str("kind")?.uppercase()?.let { k -> ExternalKind.entries.firstOrNull { it.name == k } }
            val summary = obj.str("summary")
            if (kind != null && !summary.isNullOrBlank()) ProposedAction.External(kind, summary) else null
        }
        else -> null
    }

    private fun parseDate(s: String): LocalDateTime? = runCatching { LocalDateTime.parse(s.replace(' ', 'T')) }.getOrNull()
}
