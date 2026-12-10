package com.avshishi.core.lang

/** The three languages Avshishi speaks. */
enum class Lang(val bcp47: String) { HE("he-IL"), EN("en-US"), FR("fr-FR") }

/** A run of text in one language, used to read mixed sentences aloud with the right voice. */
data class Segment(val lang: Lang, val text: String)

object LanguageDetector {
    private val frenchAccents = Regex("[àâçéèêëîïôûùüÿœæ]", RegexOption.IGNORE_CASE)
    private val frenchWords = setOf(
        "le", "la", "les", "des", "est", "et", "je", "tu", "vous", "nous", "une", "un", "pour", "avec",
        "que", "qui", "pas", "dans", "demain", "bonjour", "merci", "quelle", "quel", "heure", "suis",
        "moi", "mon", "ma", "mes", "rappel", "rappelle", "veux", "aujourd'hui", "ce", "soir", "très", "il",
    )
    private val englishWords = setOf(
        "the", "is", "are", "and", "you", "i", "to", "of", "a", "in", "for", "with", "what", "how",
        "tomorrow", "today", "my", "me", "it", "time", "remind", "please", "that", "this", "at", "on",
    )

    private fun isHebrew(c: Char) = c in '֐'..'׿'
    private fun isLatin(c: Char) = c.isLetter() && !isHebrew(c)

    fun detect(text: String): Lang {
        val hebrew = text.count(::isHebrew)
        val latin = text.count(::isLatin)
        if (hebrew == 0 && latin == 0) return Lang.HE
        if (hebrew >= latin * 0.5) return Lang.HE
        return latinLanguage(text)
    }

    private fun latinLanguage(text: String): Lang {
        val words = text.lowercase().split(Regex("[^\\p{L}']+")).filter { it.isNotBlank() }
        var fr = words.count { it in frenchWords } + frenchAccents.findAll(text).count() * 2
        if (text.contains("-moi") || text.contains("-toi")) fr += 2
        val en = words.count { it in englishWords }
        return if (fr > en) Lang.FR else Lang.EN
    }

    /** Splits text into runs of Hebrew and Latin script; neutral characters stay with the current run. */
    fun segments(text: String): List<Segment> {
        if (text.isEmpty()) return emptyList()
        val runs = mutableListOf<Pair<Boolean?, StringBuilder>>() // true = Hebrew, false = Latin, null = neutral so far
        for (c in text) {
            val kind: Boolean? = when {
                isHebrew(c) -> true
                isLatin(c) -> false
                else -> null
            }
            val last = runs.lastOrNull()
            when {
                last == null -> runs += kind to StringBuilder().append(c)
                kind == null || last.first == kind -> last.second.append(c)
                last.first == null -> runs[runs.lastIndex] = kind to last.second.append(c)
                else -> {
                    // Move trailing neutral chars that sit right before a script change? Keep them with the
                    // previous run, which reads naturally ("שלום, " then "the meeting").
                    runs += kind to StringBuilder().append(c)
                }
            }
        }
        val result = runs.map { (hebrew, sb) ->
            val s = sb.toString()
            Segment(if (hebrew == false) latinLanguage(s) else Lang.HE, s)
        }
        // Merge neighbours that ended up in the same language.
        return result.fold(mutableListOf<Segment>()) { acc, seg ->
            val prev = acc.lastOrNull()
            if (prev != null && prev.lang == seg.lang) acc[acc.lastIndex] = Segment(prev.lang, prev.text + seg.text)
            else acc += seg
            acc
        }
    }
}
