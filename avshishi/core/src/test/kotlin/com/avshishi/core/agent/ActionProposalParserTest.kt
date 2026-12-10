package com.avshishi.core.agent

import com.avshishi.core.policy.ProposedAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class ActionProposalParserTest {
    @Test fun extractsTaskBlockAndCleansText() {
        val reply = """
            בסדר, הכנתי משימה.
            ```action
            {"type":"create_task","title":"להתקשר לרופא","due":"2026-12-11T09:00","category":"בריאות"}
            ```
        """.trimIndent()
        val r = ActionProposalParser.parse(reply)
        assertEquals("בסדר, הכנתי משימה.", r.text)
        val a = r.actions.single() as ProposedAction.CreateTask
        assertEquals("להתקשר לרופא", a.title)
        assertEquals(LocalDateTime.of(2026, 12, 11, 9, 0), a.due)
        assertEquals("בריאות", a.category)
    }

    @Test fun rememberSuggestion() {
        val r = ActionProposalParser.parse("""נשמע טוב. ```json
{"type":"remember","content":"אוהב ג'אז"}
```""")
        val a = r.actions.single() as ProposedAction.SaveMemory
        assertEquals("אוהב ג'אז", a.content)
        assertEquals(false, a.explicit)
    }

    @Test fun invalidJsonIgnored() {
        val r = ActionProposalParser.parse("טקסט ```action\n{not json}\n``` סוף")
        assertTrue(r.actions.isEmpty())
        assertEquals("טקסט  סוף", r.text)
    }

    @Test fun unknownTypeIgnored() =
        assertTrue(ActionProposalParser.parse("```action\n{\"type\":\"format_disk\"}\n```").actions.isEmpty())

    @Test fun taskWithoutTitleIgnored() =
        assertTrue(ActionProposalParser.parse("```action\n{\"type\":\"create_task\",\"title\":\"\"}\n```").actions.isEmpty())

    @Test fun badDateKeepsTaskWithoutDue() {
        val a = ActionProposalParser.parse("```action\n{\"type\":\"create_task\",\"title\":\"x\",\"due\":\"מחר\"}\n```").actions.single()
        assertEquals(null, (a as ProposedAction.CreateTask).due)
    }

    @Test fun plainTextUntouched() {
        val r = ActionProposalParser.parse("רק תשובה רגילה.")
        assertEquals("רק תשובה רגילה.", r.text)
        assertTrue(r.actions.isEmpty())
    }
}
