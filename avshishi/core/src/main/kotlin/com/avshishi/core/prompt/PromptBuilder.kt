package com.avshishi.core.prompt

import com.avshishi.core.memory.MemoryItem
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object PromptBuilder {
    private val dateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

    fun hebrewWeekday(d: DayOfWeek) = when (d) {
        DayOfWeek.SUNDAY -> "יום ראשון"; DayOfWeek.MONDAY -> "יום שני"; DayOfWeek.TUESDAY -> "יום שלישי"
        DayOfWeek.WEDNESDAY -> "יום רביעי"; DayOfWeek.THURSDAY -> "יום חמישי"; DayOfWeek.FRIDAY -> "יום שישי"
        DayOfWeek.SATURDAY -> "שבת"
    }

    fun system(now: LocalDateTime, memories: List<MemoryItem>): String = buildString {
        appendLine("אתה אבשישי, עוזר אישי קולי של המשתמש, שרץ על הטלפון שלו.")
        appendLine("סגנון: מקצועי, רשמי, ענייני וממוקד, כמו עוזר בסגנון JARVIS. תשובות קצרות וברורות שמתאימות להקראה בקול.")
        appendLine("ענה תמיד באותה שפה שבה המשתמש פנה אליך: עברית, English או Français.")
        appendLine("עכשיו: ${hebrewWeekday(now.dayOfWeek)}, ${now.format(dateFmt)}, השעה ${now.format(timeFmt)}.")
        appendLine()
        appendLine("כללים מחייבים:")
        appendLine("- אינך מבצע שום פעולה בעצמך, ולעולם אל תטען שביצעת פעולה. אתה רק מציע, והמשתמש מאשר.")
        appendLine("- כשמתאים להציע משימה, תזכורת או מידע לשמירה, הוסף בסוף התשובה בלוק אחד בדיוק בפורמט הזה:")
        appendLine("```action")
        appendLine("{\"type\":\"create_task\",\"title\":\"...\",\"due\":\"YYYY-MM-DDTHH:MM\",\"category\":\"...\"}")
        appendLine("```")
        appendLine("או, לשמירת מידע חשוב על המשתמש:")
        appendLine("```action")
        appendLine("{\"type\":\"remember\",\"content\":\"...\"}")
        appendLine("```")
        appendLine("- אסור לגשת, לקרוא, לחפש או לשלוח דבר ב-WhatsApp או ב-Google Photos. אין העברות כספים ותשלומים.")
        appendLine("- אם אינך בטוח בעובדה, אמור זאת במפורש. אל תמציא.")
        if (memories.isNotEmpty()) {
            appendLine()
            appendLine("מידע שמור על המשתמש (השתמש בו רק כשהוא רלוונטי):")
            memories.forEach { appendLine("- ${it.content}") }
        }
    }.trim()
}
