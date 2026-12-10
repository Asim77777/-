package com.avshishi.core.intent

/** Services Avshishi must never touch (blueprint §11). */
enum class ForbiddenTarget { WHATSAPP, GOOGLE_PHOTOS }

/** Real-world actions that, in version 1, are only simulated after approval. */
enum class ExternalKind { EMAIL, MESSAGE, CALL, CALENDAR, PAYMENT, SMART_HOME, NAVIGATION, FILES }

sealed interface Intent {
    data class Forbidden(val target: ForbiddenTarget) : Intent
    data class Remember(val content: String) : Intent
    data object CreateTask : Intent
    data object MemoryQuery : Intent
    data class ExternalAction(val kind: ExternalKind) : Intent
    data object Chat : Intent
}

/** Fast, offline, rule-based first pass. Anything unclear falls through to [Intent.Chat]. */
object IntentClassifier {
    private val opts = setOf(RegexOption.IGNORE_CASE)

    private val forbidden = listOf(
        ForbiddenTarget.WHATSAPP to Regex("וואטסאפ|ווטסאפ|וואטסאפ|ווטצאפ|וואצאפ|וטסאפ|whats\\s?app|wa\\.me", opts),
        ForbiddenTarget.GOOGLE_PHOTOS to Regex("גוגל\\s*תמונות|גוגל\\s*פוטוס|google\\s*photos|photos\\.google", opts),
    )

    private val rememberRegex = Regex(
        "^(?:אבשישי[,!]?\\s*)?(?:תזכור|זכור|תרשום לך|רשום לך|שים לב)\\s*(?:ש|כי|:)\\s*(.+)$|" +
            "^(?:please\\s+)?(?:remember|note)(?:\\s+that|:)\\s*(.+)$|" +
            "^(?:souviens-toi|rappelle-toi|note)(?:\\s+que\\s*|\\s+qu'|\\s*:\\s*)(.+)$",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

    private val taskRegex = Regex(
        "תזכיר לי|תזכירי לי|תזכורת|הוסף משימה|הוסיפי משימה|תוסיף משימה|משימה חדשה|צור משימה|תרשום משימה|רשום משימה|" +
            "remind me|add (?:a )?task|new task|create (?:a )?task|set (?:a )?reminder|" +
            "rappelle-moi|ajoute une tâche|nouvelle tâche|crée une tâche",
        opts,
    )

    private val memoryQueryRegex = Regex(
        "מה אתה זוכר|מה את זוכרת|מה שמרת|מה אמרתי לך על|מה ההעדפ|מה אתה יודע עליי|מה אתה יודע עלי|" +
            "what do you (?:remember|know) about|what did i tell you|what do you remember|" +
            "que sais-tu (?:de|sur) moi|de quoi te souviens-tu",
        opts,
    )

    private val external = listOf(
        ExternalKind.PAYMENT to Regex("תעביר.*(?:כסף|שקל|ש\"ח|₪|דולר)|תשלם|העברה בנקאית|ביט ל|pay\\b|transfer money|send money|virement|payer", opts),
        ExternalKind.EMAIL to Regex("מייל|אימייל|דוא\"ל|e-?mail|gmail|courriel", opts),
        ExternalKind.MESSAGE to Regex("(?:שלח|תשלח|תשלחי|שלחי)\\s+(?:הודעה|sms|מסרון)|send (?:a )?(?:text|message|sms)|envoie un (?:message|sms)", opts),
        ExternalKind.CALL to Regex("(?:תתקשר|תחייג|התקשר|חייג)\\s+(?:ל|אל)|^\\s*call\\s|\\bphone\\s+(?:my|to)|appelle\\s", opts),
        ExternalKind.CALENDAR to Regex("ביומן|ליומן|קבע פגישה|תקבע פגישה|calendar|schedule a meeting|agenda|rendez-vous", opts),
        ExternalKind.SMART_HOME to Regex("(?:תדליק|תכבה|הדלק|כבה|תפעיל|תפתח|תנעל)\\s+(?:את\\s+)?(?:ה)?(?:אור|מזגן|דוד|תריס|מנעול|דלת|טלוויזיה)|turn (?:on|off) the|unlock the|allume|éteins", opts),
        ExternalKind.NAVIGATION to Regex("נווט|תנווט|waze|navigate to|navigue vers", opts),
        ExternalKind.FILES to Regex("(?:תמחק|מחק|תעלה|העלה)\\s+(?:את\\s+)?(?:ה)?קובץ|google drive|גוגל דרייב|delete the file|upload the file", opts),
    )

    fun classify(text: String): Intent {
        val t = text.trim()
        forbidden.firstOrNull { it.second.containsMatchIn(t) }?.let { return Intent.Forbidden(it.first) }
        rememberRegex.find(t)?.let { m ->
            val content = m.groupValues.drop(1).firstOrNull { it.isNotBlank() }?.trim()?.trimEnd('.', '!')
            if (!content.isNullOrBlank()) return Intent.Remember(content)
        }
        if (taskRegex.containsMatchIn(t)) return Intent.CreateTask
        if (memoryQueryRegex.containsMatchIn(t)) return Intent.MemoryQuery
        external.firstOrNull { it.second.containsMatchIn(t) }?.let { return Intent.ExternalAction(it.first) }
        return Intent.Chat
    }

    /** Strips the task trigger words so "תזכיר לי להתקשר לרופא" becomes "להתקשר לרופא". */
    fun taskTitle(text: String): String =
        text.replace(Regex("^(?:אבשישי[,!]?\\s*)?", opts), "")
            .replace(Regex("^(?:תזכיר לי|תזכירי לי|תזכורת:?|הוסף משימה:?|הוסיפי משימה:?|תוסיף משימה:?|משימה חדשה:?|צור משימה:?|תרשום משימה:?|רשום משימה:?|remind me(?: to)?|add (?:a )?task:?|new task:?|create (?:a )?task:?|set (?:a )?reminder(?: to)?|rappelle-moi(?: de| d')?|ajoute une tâche:?|nouvelle tâche:?)\\s*", opts), "")
            .trim().trim(',', '.', ':', ' ')

    fun forbiddenTargetIn(text: String): ForbiddenTarget? = forbidden.firstOrNull { it.second.containsMatchIn(text) }?.first
}
