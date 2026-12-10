package com.avshishi.core.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class DateTimeParserTest {
    // Thursday, 10 December 2026, 15:20
    private val now = LocalDateTime.of(2026, 12, 10, 15, 20)
    private fun p(text: String) = DateTimeParser.parse(text, now)

    @Test fun tomorrowAtNine() {
        val r = p("תזכיר לי מחר ב-9 להתקשר לרופא")!!
        assertEquals(LocalDateTime.of(2026, 12, 11, 9, 0), r.dateTime)
        assertEquals("תזכיר לי להתקשר לרופא", r.remainder)
    }

    @Test fun inTwentyMinutes() =
        assertEquals(LocalDateTime.of(2026, 12, 10, 15, 40), p("בעוד 20 דקות לכבות את התנור")!!.dateTime)

    @Test fun inHalfAnHour() =
        assertEquals(LocalDateTime.of(2026, 12, 10, 15, 50), p("בעוד חצי שעה")!!.dateTime)

    @Test fun inTwoHoursWord() =
        assertEquals(LocalDateTime.of(2026, 12, 10, 17, 20), p("בעוד שעתיים")!!.dateTime)

    @Test fun dayAfterTomorrowAtTime() =
        assertEquals(LocalDateTime.of(2026, 12, 12, 14, 30), p("מחרתיים בשעה 14:30 פגישה")!!.dateTime)

    @Test fun eveningAddsTwelve() =
        assertEquals(LocalDateTime.of(2026, 12, 10, 20, 0), p("היום ב-8 בערב")!!.dateTime)

    @Test fun afternoonAbbreviation() =
        assertEquals(LocalDateTime.of(2026, 12, 11, 17, 0), p("מחר ב-5 אחה\"צ")!!.dateTime)

    @Test fun timeAlreadyPassedTodayMovesToTomorrow() =
        assertEquals(LocalDateTime.of(2026, 12, 11, 9, 0), p("ב-9 בבוקר לשתות מים")!!.dateTime)

    @Test fun weekdayNextOccurrence() =
        assertEquals(LocalDateTime.of(2026, 12, 15, 9, 0), p("ביום שלישי לקנות חלב")!!.dateTime)

    @Test fun sameWeekdayMeansNextWeek() =
        assertEquals(LocalDateTime.of(2026, 12, 17, 10, 0), p("ביום חמישי ב-10")!!.dateTime)

    @Test fun shabbat() =
        assertEquals(LocalDateTime.of(2026, 12, 12, 9, 0), p("בשבת")!!.dateTime)

    @Test fun explicitDate() =
        assertEquals(LocalDateTime.of(2026, 12, 25, 9, 0), p("ב-25/12 לחדש ביטוח")!!.dateTime)

    @Test fun explicitDateInPastRollsToNextYear() =
        assertEquals(LocalDateTime.of(2027, 1, 3, 11, 0), p("ב-3.1 בשעה 11")!!.dateTime)

    @Test fun englishTomorrowAt5pm() =
        assertEquals(LocalDateTime.of(2026, 12, 11, 17, 0), p("remind me tomorrow at 5pm to call mom")!!.dateTime)

    @Test fun englishInAnHour() =
        assertEquals(LocalDateTime.of(2026, 12, 10, 16, 20), p("in an hour")!!.dateTime)

    @Test fun englishOnMonday() =
        assertEquals(LocalDateTime.of(2026, 12, 14, 9, 0), p("on monday buy milk")!!.dateTime)

    @Test fun frenchDemainNeufHeures() =
        assertEquals(LocalDateTime.of(2026, 12, 11, 9, 30), p("rappelle-moi demain à 9h30")!!.dateTime)

    @Test fun frenchDansDixMinutes() =
        assertEquals(LocalDateTime.of(2026, 12, 10, 15, 30), p("dans 10 minutes")!!.dateTime)

    @Test fun noTimeReturnsNull() = assertNull(p("מה שלומך"))

    @Test fun plainChatWithoutTime() = assertNull(p("ספר לי בדיחה"))
}
