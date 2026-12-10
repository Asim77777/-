package com.avshishi.core.lang

import org.junit.Assert.assertEquals
import org.junit.Test

class LanguageDetectorTest {
    @Test fun hebrewText() = assertEquals(Lang.HE, LanguageDetector.detect("מה השעה עכשיו?"))
    @Test fun englishText() = assertEquals(Lang.EN, LanguageDetector.detect("What time is it now?"))
    @Test fun frenchText() = assertEquals(Lang.FR, LanguageDetector.detect("Quelle heure est-il maintenant ?"))
    @Test fun frenchWithoutAccents() = assertEquals(Lang.FR, LanguageDetector.detect("je veux un rappel pour demain"))
    @Test fun mostlyHebrewWithEnglishTerm() = assertEquals(Lang.HE, LanguageDetector.detect("תסביר לי מה זה Claude Code בבקשה"))
    @Test fun emptyDefaultsToHebrew() = assertEquals(Lang.HE, LanguageDetector.detect("  123 !! "))

    @Test fun segmentsSplitMixedText() {
        val segments = LanguageDetector.segments("שלום, the meeting is at 5 ואז נדבר")
        assertEquals(listOf(Lang.HE, Lang.EN, Lang.HE), segments.map { it.lang })
        assertEquals("שלום, ", segments[0].text)
        assertEquals("the meeting is at 5 ", segments[1].text)
        assertEquals("ואז נדבר", segments[2].text)
    }

    @Test fun segmentsSingleLanguageIsOneSegment() {
        val segments = LanguageDetector.segments("זו תשובה בעברית בלבד, עם מספר 42.")
        assertEquals(1, segments.size)
        assertEquals(Lang.HE, segments[0].lang)
    }

    @Test fun segmentsFrenchRun() {
        val segments = LanguageDetector.segments("הוא אמר: je suis très content")
        assertEquals(Lang.FR, segments.last().lang)
    }
}
