package com.avshishi.core.agent

import com.avshishi.core.intent.ForbiddenTarget
import com.avshishi.core.lang.Lang
import com.avshishi.core.router.UnavailableReason

/** Fixed replies that never need a model, in the user's language. */
object Replies {
    fun forbidden(lang: Lang, target: ForbiddenTarget): String {
        val name = if (target == ForbiddenTarget.WHATSAPP) "WhatsApp" else "Google Photos"
        return when (lang) {
            Lang.HE -> "אין לי גישה ל-$name, ולא תהיה. זו מדיניות קבועה של אבשישי."
            Lang.EN -> "I have no access to $name, by design. That is a fixed Avshishi policy."
            Lang.FR -> "Je n'ai aucun accès à $name, par principe. C'est une règle fixe d'Avshishi."
        }
    }

    fun blocked(lang: Lang) = when (lang) {
        Lang.HE -> "הפעולה הזו חסומה לפי מדיניות האבטחה. לא בוצע דבר."
        Lang.EN -> "That action is blocked by the security policy. Nothing was done."
        Lang.FR -> "Cette action est bloquée par la politique de sécurité. Rien n'a été fait."
    }

    fun remembered(lang: Lang, content: String) = when (lang) {
        Lang.HE -> "רשמתי: $content"
        Lang.EN -> "Noted: $content"
        Lang.FR -> "C'est noté : $content"
    }

    fun confirmMemory(lang: Lang) = when (lang) {
        Lang.HE -> "לשמור את זה בזיכרון? אשר בכרטיס."
        Lang.EN -> "Save this to memory? Please confirm on the card."
        Lang.FR -> "L'enregistrer en mémoire ? Confirmez sur la carte."
    }

    fun taskProposed(lang: Lang) = when (lang) {
        Lang.HE -> "הכנתי משימה מוצעת. אשר, ערוך או דחה."
        Lang.EN -> "I prepared a task. Approve, edit or reject it."
        Lang.FR -> "J'ai préparé une tâche. Approuvez, modifiez ou refusez."
    }

    fun externalSimulated(lang: Lang) = when (lang) {
        Lang.HE -> "בגרסה הזו אין חיבור לשירותים חיצוניים. אם תאשר, הפעולה תירשם ביומן כסימולציה בלבד."
        Lang.EN -> "This version has no connection to outside services. If you approve, it is only logged as a simulation."
        Lang.FR -> "Cette version n'est reliée à aucun service externe. Si vous approuvez, l'action est seulement simulée et journalisée."
    }

    fun cloudNeedsApproval(lang: Lang) = when (lang) {
        Lang.HE -> "כדי לענות אצטרך לשלוח את השאלה ל-Gemini בענן. בדוק בכרטיס מה בדיוק יישלח."
        Lang.EN -> "To answer, I would send the question to Gemini in the cloud. Check exactly what will be sent."
        Lang.FR -> "Pour répondre, je dois envoyer la question à Gemini dans le cloud. Vérifiez ce qui sera envoyé."
    }

    fun unavailable(lang: Lang, reason: UnavailableReason) = when (lang) {
        Lang.HE -> when (reason) {
            UnavailableReason.LOCAL_NOT_READY -> "המודל המקומי עדיין לא מוכן. אפשר להוריד אותו במרכז הניהול, או להוסיף מפתח Gemini."
            UnavailableReason.OFFLINE -> "אין חיבור לאינטרנט, ולכן אי אפשר להשתמש במודל הענן."
            UnavailableReason.NO_CLOUD_KEY -> "לא הוגדר מפתח למודל הענן. אפשר להוסיף אותו במרכז הניהול."
            UnavailableReason.LOCAL_NOT_READY_AND_OFFLINE -> "המודל המקומי עדיין לא הורד ואין אינטרנט. הורד את המודל כשתהיה מחובר."
        }
        Lang.EN -> when (reason) {
            UnavailableReason.LOCAL_NOT_READY -> "The on-device model is not ready yet. Download it in the control center, or add a Gemini key."
            UnavailableReason.OFFLINE -> "There is no internet connection, so the cloud model is unavailable."
            UnavailableReason.NO_CLOUD_KEY -> "No cloud model key is set. You can add one in the control center."
            UnavailableReason.LOCAL_NOT_READY_AND_OFFLINE -> "The on-device model is not downloaded and there is no internet."
        }
        Lang.FR -> when (reason) {
            UnavailableReason.LOCAL_NOT_READY -> "Le modèle local n'est pas encore prêt. Téléchargez-le dans le centre de contrôle."
            UnavailableReason.OFFLINE -> "Pas de connexion internet : le modèle cloud est indisponible."
            UnavailableReason.NO_CLOUD_KEY -> "Aucune clé de modèle cloud n'est définie."
            UnavailableReason.LOCAL_NOT_READY_AND_OFFLINE -> "Le modèle local n'est pas téléchargé et il n'y a pas d'internet."
        }
    }

    fun modelError(lang: Lang) = when (lang) {
        Lang.HE -> "אירעה תקלה בהפעלת המודל. לא בוצעה שום פעולה. נסה שוב."
        Lang.EN -> "The model failed to answer. Nothing was done. Please try again."
        Lang.FR -> "Le modèle n'a pas pu répondre. Rien n'a été fait. Réessayez."
    }

    fun empty(lang: Lang) = when (lang) {
        Lang.HE -> "לא התקבלה תשובה מהמודל."
        Lang.EN -> "The model returned no answer."
        Lang.FR -> "Le modèle n'a rien répondu."
    }

    fun locked(lang: Lang) = when (lang) {
        Lang.HE -> "הטלפון נעול. פתח אותו ואמור שוב."
        Lang.EN -> "The phone is locked. Unlock it and ask again."
        Lang.FR -> "Le téléphone est verrouillé. Déverrouillez-le et redemandez."
    }
}
