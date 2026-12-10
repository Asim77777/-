package com.avshishi.core.memory

/** One remembered fact, preference or decision. */
data class MemoryItem(
    val id: Long,
    val content: String,
    val notebook: String = "כללי",
    val category: String = "כללי",
    val source: String = "user",
    val createdAt: Long = 0,
    val confidence: Float = 1f,
    val pinned: Boolean = false,
)

/**
 * Offline keyword retrieval. Hebrew attaches prepositions to words ("ובקפה" = "and in the coffee"),
 * so every word is also matched without its leading prefix letters.
 */
object MemoryRanker {
    private const val PREFIXES = "והבלמשכ"
    private val stopwords = setOf(
        "של", "שלי", "שלך", "שלו", "שלה", "את", "על", "מה", "זה", "זו", "זאת", "אני", "אתה", "הוא", "היא", "לי", "לך",
        "עם", "גם", "כל", "יש", "אין", "או", "אם", "כי", "לא", "כן", "איזה", "איזו", "אבל", "רק", "עוד", "מי", "איך",
        "למה", "מתי", "איפה", "הם", "הן", "אנחנו", "היה", "היתה", "בבקשה", "תודה", "אתה", "עליי", "עלי",
        "the", "a", "an", "is", "are", "was", "my", "me", "i", "you", "your", "who", "what", "how", "when", "where",
        "of", "to", "in", "on", "at", "and", "or", "it", "do", "does", "did", "about", "that", "this", "for", "with",
        "le", "la", "les", "de", "des", "du", "un", "une", "et", "est", "je", "tu", "il", "elle", "mon", "ma", "mes",
        "que", "qui", "quoi",
    )

    private fun isHebrew(c: Char) = c in '֐'..'׿'

    private fun tokens(text: String): List<String> =
        text.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 2 && it !in stopwords }

    private fun variants(token: String): Set<String> {
        val out = mutableSetOf(token)
        var t = token
        var stripped = 0
        while (stripped < 3 && t.length >= 4 && isHebrew(t[0]) && t[0] in PREFIXES) {
            t = t.substring(1)
            out += t
            stripped++
        }
        return out
    }

    private fun score(queryTokens: List<Set<String>>, memory: MemoryItem): Int {
        val memVariants = tokens(memory.content).flatMap(::variants).toSet()
        return queryTokens.count { q -> q.any { it in memVariants } }
    }

    fun rank(query: String, memories: List<MemoryItem>, limit: Int, notebook: String? = null): List<MemoryItem> {
        val q = tokens(query).map(::variants)
        if (q.isEmpty()) return emptyList()
        return memories.asSequence()
            .filter { notebook == null || it.notebook == notebook }
            .map { it to score(q, it) }
            .filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<MemoryItem, Int>> { it.second }
                .thenByDescending { it.first.pinned }
                .thenByDescending { it.first.createdAt })
            .take(limit)
            .map { it.first }
            .toList()
    }

    /** Pinned memories (core preferences) always go first, then the most relevant others. */
    fun selectForPrompt(query: String, memories: List<MemoryItem>, limit: Int): List<MemoryItem> {
        val pinned = memories.filter { it.pinned }.sortedBy { it.createdAt }.take(limit)
        val rest = rank(query, memories.filterNot { it.pinned }, limit - pinned.size)
        return pinned + rest
    }
}
