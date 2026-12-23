package com.rotagozu.app.data.auth

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Yerel demo hesaplarının şifrelerini düz metin yerine tuzlanmış PBKDF2 özetiyle saklar. */
object PasswordHasher {

    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16

    /** "tuz:özet" biçiminde, saklanmaya hazır metin üretir. */
    fun hash(password: String): String {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        return encode(salt) + ":" + encode(derive(password, salt))
    }

    fun verify(password: String, stored: String): Boolean {
        val (salt, hash) = stored.split(":").map { Base64.getDecoder().decode(it) }
        return MessageDigest.isEqual(hash, derive(password, salt))
    }

    private fun derive(password: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BITS))
            .encoded

    private fun encode(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)
}
