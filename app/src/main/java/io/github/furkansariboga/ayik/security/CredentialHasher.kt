/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Salted PBKDF2 hashes for the app PIN/password. Slow on purpose: call off the main thread. */
object CredentialHasher {

    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val PREFIX = "pbkdf2"

    // PBKDF2WithHmacSHA256 needs API 26; the algorithm is stored with each hash.
    private const val SHA256 = "PBKDF2WithHmacSHA256"
    private const val SHA1 = "PBKDF2WithHmacSHA1"

    fun hash(credential: String): String {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val algorithm = if (runCatching { SecretKeyFactory.getInstance(SHA256) }.isSuccess) SHA256 else SHA1
        val key = derive(credential, salt, ITERATIONS, algorithm)
        return listOf(PREFIX, algorithm, ITERATIONS, salt.toHex(), key.toHex()).joinToString(":")
    }

    fun verify(credential: String, stored: String): Boolean {
        val expected: String
        val actual: String
        if (isLegacy(stored)) {
            expected = stored
            actual = MessageDigest.getInstance("SHA-256").digest(credential.toByteArray(Charsets.UTF_8)).toHex()
        } else {
            val parts = stored.split(":")
            if (parts.size != 5) return false
            expected = parts[4]
            actual = derive(credential, parts[3].fromHex(), parts[2].toInt(), parts[1]).toHex()
        }
        return MessageDigest.isEqual(expected.toByteArray(), actual.toByteArray())
    }

    /** True for the unsalted SHA-256 hashes written by version 0.4 and older. */
    fun isLegacy(stored: String): Boolean = !stored.startsWith("$PREFIX:")

    private fun derive(credential: String, salt: ByteArray, iterations: Int, algorithm: String): ByteArray =
        SecretKeyFactory.getInstance(algorithm)
            .generateSecret(PBEKeySpec(credential.toCharArray(), salt, iterations, KEY_BITS)).encoded

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.fromHex(): ByteArray = chunked(2).map { it.toInt(16).toByte() }.toByteArray()
}
