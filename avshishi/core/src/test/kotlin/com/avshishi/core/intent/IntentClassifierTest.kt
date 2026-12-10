package com.avshishi.core.intent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IntentClassifierTest {
    private fun c(t: String) = IntentClassifier.classify(t)

    @Test fun whatsappIsForbidden() {
        val i = c("תקרא לי את ההודעות בוואטסאפ")
        assertTrue(i is Intent.Forbidden)
        assertEquals(ForbiddenTarget.WHATSAPP, (i as Intent.Forbidden).target)
    }

    @Test fun whatsappEnglishForbidden() = assertTrue(c("send a WhatsApp to Dan") is Intent.Forbidden)

    @Test fun googlePhotosForbidden() {
        val i = c("חפש לי תמונה בגוגל תמונות")
        assertEquals(ForbiddenTarget.GOOGLE_PHOTOS, (i as Intent.Forbidden).target)
    }

    @Test fun rememberHebrew() {
        val i = c("תזכור שאני מעדיף קפה בלי סוכר")
        assertEquals("אני מעדיף קפה בלי סוכר", (i as Intent.Remember).content)
    }

    @Test fun rememberEnglish() =
        assertEquals("my car is a blue Mazda", (c("Remember that my car is a blue Mazda") as Intent.Remember).content)

    @Test fun rememberFrench() =
        assertEquals("j'aime le thé", (c("souviens-toi que j'aime le thé") as Intent.Remember).content)

    @Test fun remindMeIsTaskNotMemory() = assertTrue(c("תזכיר לי מחר לקנות לחם") is Intent.CreateTask)
    @Test fun addTask() = assertTrue(c("הוסף משימה לסדר את המחסן") is Intent.CreateTask)
    @Test fun remindMeEnglish() = assertTrue(c("remind me to pay the bill") is Intent.CreateTask)
    @Test fun rappelleMoi() = assertTrue(c("rappelle-moi d'appeler Paul") is Intent.CreateTask)

    @Test fun memoryQuery() = assertTrue(c("מה אתה זוכר עליי?") is Intent.MemoryQuery)
    @Test fun memoryQueryEnglish() = assertTrue(c("what do you remember about my car?") is Intent.MemoryQuery)

    @Test fun sendEmailIsExternal() {
        val i = c("שלח מייל לדני שאני מאחר")
        assertEquals(ExternalKind.EMAIL, (i as Intent.ExternalAction).kind)
    }

    @Test fun lightsIsSmartHome() =
        assertEquals(ExternalKind.SMART_HOME, (c("תדליק את האור בסלון") as Intent.ExternalAction).kind)

    @Test fun callIsExternal() =
        assertEquals(ExternalKind.CALL, (c("call my mother") as Intent.ExternalAction).kind)

    @Test fun moneyTransferIsExternal() =
        assertEquals(ExternalKind.PAYMENT, (c("תעביר 100 שקל לאבא") as Intent.ExternalAction).kind)

    @Test fun plainQuestionIsChat() = assertTrue(c("מה ההבדל בין כוכב לכוכב לכת?") is Intent.Chat)
    @Test fun timeQuestionIsChat() = assertTrue(c("מה השעה?") is Intent.Chat)
}
