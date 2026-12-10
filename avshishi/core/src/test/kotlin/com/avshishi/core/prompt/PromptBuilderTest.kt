package com.avshishi.core.prompt

import com.avshishi.core.memory.MemoryItem
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class PromptBuilderTest {
    private val now = LocalDateTime.of(2026, 12, 10, 15, 20)
    private val mem = listOf(MemoryItem(1, "המשתמש מעדיף קפה בלי סוכר"))

    @Test fun includesDateAndWeekday() {
        val p = PromptBuilder.system(now, mem)
        assertTrue(p.contains("10/12/2026"))
        assertTrue(p.contains("15:20"))
        assertTrue(p.contains("יום חמישי"))
    }

    @Test fun includesMemories() = assertTrue(PromptBuilder.system(now, mem).contains("קפה בלי סוכר"))

    @Test fun includesSafetyRules() {
        val p = PromptBuilder.system(now, mem)
        assertTrue(p.contains("אבשישי"))
        assertTrue(p.contains("```action"))
        assertTrue(p.contains("WhatsApp"))
    }

    @Test fun noMemorySectionWhenEmpty() = assertFalse(PromptBuilder.system(now, emptyList()).contains("מידע שמור"))
}
