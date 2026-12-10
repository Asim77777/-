package com.avshishi.core.time

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/** A time found in free text, plus the text with the time words taken out. */
data class ParsedTime(val dateTime: LocalDateTime, val remainder: String)

/**
 * Understands everyday time phrases in Hebrew, English and French:
 * "מחר ב-9", "בעוד 20 דקות", "ביום שלישי", "ב-25/12", "tomorrow at 5pm", "demain à 9h30".
 * Deliberately simple and predictable: every result is shown to the user for approval.
 */
object DateTimeParser {
    private const val NL = "(?<![\\p{L}])"  // no letter before
    private const val NR = "(?![\\p{L}])"   // no letter after
    private val opts = setOf(RegexOption.IGNORE_CASE)

    private val numberWords = mapOf(
        "אחת" to 1, "אחד" to 1, "שתיים" to 2, "שתי" to 2, "שניים" to 2, "שני" to 2, "שלוש" to 3, "שלושה" to 3,
        "ארבע" to 4, "ארבעה" to 4, "חמש" to 5, "חמישה" to 5, "שש" to 6, "שישה" to 6, "שבע" to 7, "שבעה" to 7,
        "שמונה" to 8, "תשע" to 9, "תשעה" to 9, "עשר" to 10, "עשרה" to 10, "עשרים" to 20, "שלושים" to 30,
        "ארבעים" to 40, "חמישים" to 50, "שישים" to 60,
        "a" to 1, "an" to 1, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "ten" to 10,
        "fifteen" to 15, "twenty" to 20, "thirty" to 30,
        "un" to 1, "une" to 1, "deux" to 2, "trois" to 3, "quatre" to 4, "cinq" to 5, "dix" to 10,
        "quinze" to 15, "vingt" to 20, "trente" to 30,
    )
    private val numberAlt = numberWords.keys.sortedByDescending { it.length }.joinToString("|")

    private enum class Unit { MINUTE, HOUR, DAY, WEEK }

    private fun unitOf(word: String): Unit? = when (word.lowercase()) {
        "דקות", "דקה", "minute", "minutes", "min", "mins" -> Unit.MINUTE
        "שעות", "שעה", "hour", "hours", "heure", "heures" -> Unit.HOUR
        "ימים", "יום", "day", "days", "jour", "jours" -> Unit.DAY
        "שבועות", "שבוע", "week", "weeks", "semaine", "semaines" -> Unit.WEEK
        else -> null
    }

    private val relativeSpecial = Regex("${NL}בעוד\\s+(חצי שעה|רבע שעה|שעתיים|יומיים|שבועיים|דקה|שעה|יום|שבוע)$NR", opts)
    private val relativeHe = Regex("${NL}בעוד\\s+(\\d+|$numberAlt)\\s*(דקות|דקה|שעות|שעה|ימים|יום|שבועות|שבוע)$NR", opts)
    private val relativeEn = Regex("${NL}in\\s+(?:(half an hour)|(\\d+|$numberAlt)\\s+(minutes?|mins?|hours?|days?|weeks?))$NR", opts)
    private val relativeFr = Regex("${NL}dans\\s+(?:(une demi-heure)|(\\d+|$numberAlt)\\s+(minutes?|heures?|jours?|semaines?))$NR", opts)

    private val dateRegex = Regex("${NL}(?:ב-?|on\\s+|le\\s+)?(\\d{1,2})[./](\\d{1,2})(?:[./](\\d{2,4}))?(?![\\d])", opts)

    private val dayWords: List<Pair<Regex, (LocalDate) -> LocalDate>> = listOf(
        Regex("${NL}(?:מחרתיים|the day after tomorrow|après-demain)$NR", opts) to { d -> d.plusDays(2) },
        Regex("${NL}(?:מחר|tomorrow|demain)$NR", opts) to { d -> d.plusDays(1) },
        Regex("${NL}(?:היום|today|aujourd'hui)$NR", opts) to { d -> d },
    )
    private val eveningWords = Regex("${NL}(?:הערב|הלילה|tonight|ce soir)$NR", opts)

    private val weekdays = listOf(
        "ראשון" to DayOfWeek.SUNDAY, "שני" to DayOfWeek.MONDAY, "שלישי" to DayOfWeek.TUESDAY,
        "רביעי" to DayOfWeek.WEDNESDAY, "חמישי" to DayOfWeek.THURSDAY, "שישי" to DayOfWeek.FRIDAY,
    )
    private val weekdayHe = Regex("${NL}(?:ב)?יום\\s+(ראשון|שני|שלישי|רביעי|חמישי|שישי)$NR", opts)
    private val shabbat = Regex("${NL}(?:ב|ביום\\s+)?שבת$NR", opts)
    private val weekdayEn = Regex("${NL}(?:on\\s+|next\\s+)?(monday|tuesday|wednesday|thursday|friday|saturday|sunday)$NR", opts)
    private val weekdayFr = Regex("${NL}(lundi|mardi|mercredi|jeudi|vendredi|samedi|dimanche)$NR", opts)

    private val timeHe = Regex(
        "${NL}(?:בשעה\\s*|ב-|ב)(\\d{1,2})(?::(\\d{2}))?(?![\\d/.])" +
            "(?:\\s*(בבוקר|בצהריים|אחה\"צ|אחה״צ|אחר הצהריים|אחרי הצהריים|בערב|בלילה))?",
        opts,
    )
    private val timeEn = Regex("${NL}(?:at\\s+(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm|a\\.m\\.|p\\.m\\.)?|(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm))$NR", opts)
    private val timeFr = Regex("${NL}(?:à\\s*)?(\\d{1,2})\\s*h\\s*(\\d{2})?$NR", opts)

    fun parse(text: String, now: LocalDateTime): ParsedTime? {
        val spans = mutableListOf<IntRange>()
        fun take(m: MatchResult) { spans += m.range }
        fun Regex.free(): MatchResult? = free(text, spans)
        fun remainder(): String {
            val sb = StringBuilder()
            text.forEachIndexed { i, c -> if (spans.none { i in it }) sb.append(c) }
            return sb.toString().replace(Regex("\\s+"), " ").trim().trim(',', ' ')
        }

        relative(text, now)?.let { (m, dt) -> take(m); return ParsedTime(dt, remainder()) }

        var date: LocalDate? = null
        var explicitDate = false
        var weekday = false
        var evening = false

        dateRegex.free()?.let { m ->
            val day = m.groupValues[1].toInt()
            val month = m.groupValues[2].toInt()
            val yearRaw = m.groupValues[3]
            if (day in 1..31 && month in 1..12) {
                val year = when {
                    yearRaw.isEmpty() -> now.year
                    yearRaw.length == 2 -> 2000 + yearRaw.toInt()
                    else -> yearRaw.toInt()
                }
                runCatching { LocalDate.of(year, month, day) }.getOrNull()?.let { d ->
                    date = if (yearRaw.isEmpty() && d.isBefore(now.toLocalDate())) d.plusYears(1) else d
                    explicitDate = true
                    take(m)
                }
            }
        }
        if (date == null) {
            for ((regex, f) in dayWords) {
                val m = regex.free() ?: continue
                date = f(now.toLocalDate()); take(m); break
            }
        }
        if (date == null) {
            eveningWords.free()?.let { m -> date = now.toLocalDate(); evening = true; take(m) }
        }
        if (date == null) {
            val dow: DayOfWeek? = weekdayHe.free()?.let { m -> take(m); weekdays.first { it.first == m.groupValues[1] }.second }
                ?: shabbat.free()?.let { m -> take(m); DayOfWeek.SATURDAY }
                ?: weekdayEn.free()?.let { m -> take(m); DayOfWeek.valueOf(m.groupValues[1].uppercase()) }
                ?: weekdayFr.free()?.let { m -> take(m); frenchDay(m.groupValues[1].lowercase()) }
            if (dow != null) {
                date = now.toLocalDate().with(TemporalAdjusters.next(dow))
                weekday = true
            }
        }

        val time = findTime(text, evening, spans)?.also { take(it.first) }?.second
        if (date == null && time == null) return null

        val explicitDay = date != null
        var dt = LocalDateTime.of(date ?: now.toLocalDate(), time ?: if (evening) LocalTime.of(20, 0) else LocalTime.of(9, 0))
        if (!explicitDay && !dt.isAfter(now)) dt = dt.plusDays(1)
        if (explicitDay && !explicitDate && !weekday && !dt.isAfter(now) && time == null) {
            // "היום" without a time that already passed 09:00: keep it today, one hour from now.
            dt = now.plusHours(1).withSecond(0).withNano(0)
        }
        return ParsedTime(dt, remainder())
    }

    private fun Regex.free(text: String, spans: List<IntRange>): MatchResult? =
        findAll(text).firstOrNull { m -> spans.none { s -> m.range.first <= s.last && s.first <= m.range.last } }

    private fun frenchDay(word: String) = when (word) {
        "lundi" -> DayOfWeek.MONDAY; "mardi" -> DayOfWeek.TUESDAY; "mercredi" -> DayOfWeek.WEDNESDAY
        "jeudi" -> DayOfWeek.THURSDAY; "vendredi" -> DayOfWeek.FRIDAY; "samedi" -> DayOfWeek.SATURDAY
        else -> DayOfWeek.SUNDAY
    }

    private fun relative(text: String, now: LocalDateTime): Pair<MatchResult, LocalDateTime>? {
        relativeSpecial.find(text)?.let { m ->
            val d = when (m.groupValues[1]) {
                "חצי שעה" -> Duration.ofMinutes(30); "רבע שעה" -> Duration.ofMinutes(15)
                "שעתיים" -> Duration.ofHours(2); "יומיים" -> Duration.ofDays(2); "שבועיים" -> Duration.ofDays(14)
                "דקה" -> Duration.ofMinutes(1); "שעה" -> Duration.ofHours(1); "יום" -> Duration.ofDays(1)
                else -> Duration.ofDays(7)
            }
            return m to now.plus(d)
        }
        relativeHe.find(text)?.let { m -> amount(m.groupValues[1], m.groupValues[2])?.let { return m to now.plus(it) } }
        relativeEn.find(text)?.let { m ->
            if (m.groupValues[1].isNotEmpty()) return m to now.plusMinutes(30)
            amount(m.groupValues[2], m.groupValues[3])?.let { return m to now.plus(it) }
        }
        relativeFr.find(text)?.let { m ->
            if (m.groupValues[1].isNotEmpty()) return m to now.plusMinutes(30)
            amount(m.groupValues[2], m.groupValues[3])?.let { return m to now.plus(it) }
        }
        return null
    }

    private fun amount(number: String, unitWord: String): Duration? {
        val n = number.toIntOrNull() ?: numberWords[number.lowercase()] ?: return null
        return when (unitOf(unitWord.lowercase().removeSuffix("s").let { if (unitOf(it) != null) it else unitWord })) {
            Unit.MINUTE -> Duration.ofMinutes(n.toLong())
            Unit.HOUR -> Duration.ofHours(n.toLong())
            Unit.DAY -> Duration.ofDays(n.toLong())
            Unit.WEEK -> Duration.ofDays(7L * n)
            null -> null
        }
    }

    private fun findTime(text: String, evening: Boolean, spans: List<IntRange>): Pair<MatchResult, LocalTime>? {
        timeHe.free(text, spans)?.let { m ->
            val period = m.groupValues[3]
            toTime(m.groupValues[1], m.groupValues[2], when {
                period == "בבוקר" -> Period.AM
                period == "בלילה" -> Period.NIGHT
                period.isNotEmpty() -> Period.PM
                evening -> Period.PM
                else -> Period.NONE
            })?.let { return m to it }
        }
        timeEn.free(text, spans)?.let { m ->
            val (h, min, ap) = if (m.groupValues[1].isNotEmpty()) Triple(m.groupValues[1], m.groupValues[2], m.groupValues[3])
            else Triple(m.groupValues[4], m.groupValues[5], m.groupValues[6])
            val period = when {
                ap.lowercase().startsWith("a") -> Period.AM
                ap.lowercase().startsWith("p") -> Period.PM
                evening -> Period.PM
                else -> Period.NONE
            }
            toTime(h, min, period)?.let { return m to it }
        }
        timeFr.free(text, spans)?.let { m ->
            toTime(m.groupValues[1], m.groupValues[2], if (evening) Period.PM else Period.EXACT)?.let { return m to it }
        }
        return null
    }

    private enum class Period { NONE, AM, PM, NIGHT, EXACT }

    private fun toTime(hourText: String, minuteText: String, period: Period): LocalTime? {
        var h = hourText.toIntOrNull() ?: return null
        val m = minuteText.toIntOrNull() ?: 0
        if (h > 23 || m > 59) return null
        when (period) {
            Period.AM -> if (h == 12) h = 0
            Period.PM -> if (h < 12) h += 12
            Period.NIGHT -> if (h in 7..11) h += 12 else if (h == 12) h = 0
            Period.NONE -> if (h in 1..6) h += 12 // "ב-5" in everyday speech means 17:00
            Period.EXACT -> Unit
        }
        return LocalTime.of(h, m)
    }
}
