package com.avshishi.core.memory

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryRankerTest {
    private fun m(id: Long, content: String, pinned: Boolean = false, notebook: String = "כללי", createdAt: Long = id) =
        MemoryItem(id = id, content = content, notebook = notebook, pinned = pinned, createdAt = createdAt)

    private val memories = listOf(
        m(1, "המשתמש מעדיף קפה בלי סוכר"),
        m(2, "הרכב של המשתמש הוא מאזדה כחולה"),
        m(3, "My dentist is Dr. Levi"),
        m(4, "פרויקט אבשישי: לשמור על פרטיות מלאה", notebook = "אבשישי"),
        m(5, "לדבר תמיד בצורה רשמית", pinned = true),
    )

    @Test fun findsByHebrewPrefixedWord() {
        val r = MemoryRanker.rank("איזה צבע הרכב שלי?", memories, 3)
        assertEquals(2L, r.first().id)
    }

    @Test fun stripsPrefixesFromQuery() {
        val r = MemoryRanker.rank("ובקפה שלי יש סוכר?", memories, 3)
        assertEquals(1L, r.first().id)
    }

    @Test fun englishMatch() = assertEquals(3L, MemoryRanker.rank("who is my dentist", memories, 3).first().id)

    @Test fun noMatchReturnsEmpty() = assertTrue(MemoryRanker.rank("מזג אוויר", memories, 3).isEmpty())

    @Test fun selectForPromptAlwaysIncludesPinnedFirst() {
        val r = MemoryRanker.selectForPrompt("הרכב", memories, 3)
        assertEquals(listOf(5L, 2L), r.map { it.id })
    }

    @Test fun respectsLimit() {
        val many = (1L..20L).map { m(it, "קפה מספר $it") }
        assertEquals(5, MemoryRanker.rank("קפה", many, 5).size)
    }

    @Test fun notebookFilter() {
        val r = MemoryRanker.rank("פרטיות", memories, 3, notebook = "כללי")
        assertTrue(r.isEmpty())
        assertEquals(4L, MemoryRanker.rank("פרטיות", memories, 3, notebook = "אבשישי").first().id)
    }
}
