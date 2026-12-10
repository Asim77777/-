package com.avshishi.core.backup

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class BackupCryptoTest {
    private val crypto = BackupCrypto(iterations = 1_000)

    @Test fun roundTrip() {
        val data = "זיכרון סודי 🔒".toByteArray()
        val enc = crypto.encrypt(data, "סיסמה-חזקה".toCharArray())
        assertFalse(enc.contentEquals(data))
        assertArrayEquals(data, crypto.decrypt(enc, "סיסמה-חזקה".toCharArray()))
    }

    @Test(expected = BackupException.WrongPassword::class)
    fun wrongPasswordFails() {
        val enc = crypto.encrypt("x".toByteArray(), "a".toCharArray())
        crypto.decrypt(enc, "b".toCharArray())
    }

    @Test(expected = BackupException.NotABackup::class)
    fun garbageFails() { crypto.decrypt("hello world, not a backup".toByteArray(), "a".toCharArray()) }

    @Test fun twoEncryptionsDiffer() {
        val a = crypto.encrypt("x".toByteArray(), "p".toCharArray())
        val b = crypto.encrypt("x".toByteArray(), "p".toCharArray())
        assertFalse(a.contentEquals(b))
    }

    @Test fun backupJsonRoundTrip() {
        val backup = BackupData(
            createdAt = 1_000L,
            memories = listOf(MemoryDto(1, "קפה בלי סוכר", "כללי", "העדפה", "user", 5L, 1.0f, true)),
            tasks = listOf(TaskDto(2, "לקנות חלב", "", "בית", 10L, 10L, "OPEN", 3L)),
            settings = mapOf("router_mode" to "HYBRID"),
        )
        val json = BackupFormat.encode(backup)
        assertEquals(backup, BackupFormat.decode(json))
    }
}
