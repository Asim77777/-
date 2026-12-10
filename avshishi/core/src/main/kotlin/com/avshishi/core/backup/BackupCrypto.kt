package com.avshishi.core.backup

import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

sealed class BackupException(message: String) : Exception(message) {
    class WrongPassword : BackupException("wrong password or damaged file")
    class NotABackup : BackupException("not an Avshishi backup")
}

/** Password-based backup encryption: PBKDF2-HMAC-SHA256 key, AES-256-GCM. */
class BackupCrypto(private val iterations: Int = 600_000) {
    private val random = SecureRandom()

    fun encrypt(plain: ByteArray, password: CharArray): ByteArray {
        val salt = ByteArray(16).also(random::nextBytes)
        val iv = ByteArray(12).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(password, salt, iterations), GCMParameterSpec(128, iv))
        val body = cipher.doFinal(plain)
        return ByteBuffer.allocate(MAGIC.size + 4 + salt.size + iv.size + body.size)
            .put(MAGIC).putInt(iterations).put(salt).put(iv).put(body).array()
    }

    fun decrypt(data: ByteArray, password: CharArray): ByteArray {
        if (data.size < MAGIC.size + 4 + 16 + 12 + 16 || !data.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) {
            throw BackupException.NotABackup()
        }
        val buf = ByteBuffer.wrap(data, MAGIC.size, data.size - MAGIC.size)
        val iter = buf.int
        if (iter !in 1..10_000_000) throw BackupException.NotABackup()
        val salt = ByteArray(16).also(buf::get)
        val iv = ByteArray(12).also(buf::get)
        val body = ByteArray(buf.remaining()).also(buf::get)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(password, salt, iter), GCMParameterSpec(128, iv))
        return try {
            cipher.doFinal(body)
        } catch (_: AEADBadTagException) {
            throw BackupException.WrongPassword()
        }
    }

    private fun key(password: CharArray, salt: ByteArray, iter: Int): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, iter, 256)
        try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            return SecretKeySpec(bytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private companion object {
        val MAGIC = "AVSB1".toByteArray()
    }
}
