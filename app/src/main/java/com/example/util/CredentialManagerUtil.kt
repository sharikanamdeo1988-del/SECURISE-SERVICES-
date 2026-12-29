package com.example.util

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Generates readable Login IDs and strong random passwords, and hashes/verifies
 * passwords using salted PBKDF2WithHmacSHA256 (never stores plaintext passwords).
 */
object CredentialManagerUtil {
    private const val ITERATIONS = 10_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val PREFIX = "pbkdf2"
    private val random = SecureRandom()

    private const val UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val LOWER = "abcdefghjkmnpqrstuvwxyz"
    private const val DIGITS = "23456789"
    private const val SYMBOLS = "@#$%&"
    private const val ALL_CHARS = UPPER + LOWER + DIGITS + SYMBOLS

    fun loginDirectoryKey(loginId: String, isAdminPortal: Boolean): String {
        val sanitized = loginId.trim().lowercase(Locale.US).replace(Regex("[^a-z0-9\\-]"), "")
        val prefix = if (isAdminPortal) "adm" else "emp"
        return "${prefix}_$sanitized".take(70)
    }

    /** Generates an unguessable 256-bit random hex channel ID (64 lowercase hex chars). */
    fun generateChannelId(): String {
        val bytes = ByteArray(32).also { random.nextBytes(it) }
        return toHex(bytes)
    }

    /**
     * Derives a one-way 64-char hex lookup key from the exact Login ID and exact Password.
     * Cannot be computed without knowing the password, so it safely guards /deviceSessions/{key}
     * without storing plaintext passwords in the database.
     */
    fun deviceSessionKey(loginId: String, rawPassword: String, isAdminPortal: Boolean): String {
        val normId = loginId.trim().lowercase(Locale.US).replace(Regex("[^a-z0-9\\-]"), "")
        val normPwd = rawPassword.trim()
        if (normId.isEmpty() || normPwd.isEmpty()) return ""
        val portal = if (isAdminPortal) "adm" else "emp"
        val material = "sg_session_v1|$portal|$normId|$normPwd".toByteArray(Charsets.UTF_8)
        val digest = MessageDigest.getInstance("SHA-256").digest(material)
        return toHex(digest)
    }

    fun generateEmployeeId(fullName: String, sequenceHint: Int = 1): String {
        val initials = fullName
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifBlank { "EM" }
        val num = ((sequenceHint.coerceAtLeast(1) * 17 + random.nextInt(899)) % 9000) + 1000
        return "EMP-$initials$num"
    }

    fun generateAdminLoginId(rolePrefix: String, name: String): String {
        val cleanPrefix = rolePrefix.uppercase(Locale.US).take(3).ifBlank { "ADM" }
        val tag = name.trim().filter { it.isLetterOrDigit() }.uppercase(Locale.US).take(3).ifBlank { "USR" }
        val num = random.nextInt(900) + 100
        return "$cleanPrefix-$tag$num"
    }

    fun generateStrongPassword(length: Int = 8): String {
        val target = length.coerceIn(6, 20)
        val chars = mutableListOf(
            UPPER[random.nextInt(UPPER.length)],
            LOWER[random.nextInt(LOWER.length)],
            DIGITS[random.nextInt(DIGITS.length)],
            SYMBOLS[random.nextInt(SYMBOLS.length)]
        )
        while (chars.size < target) {
            chars += ALL_CHARS[random.nextInt(ALL_CHARS.length)]
        }
        for (i in chars.lastIndex downTo 1) {
            val j = random.nextInt(i + 1)
            val tmp = chars[i]
            chars[i] = chars[j]
            chars[j] = tmp
        }
        return chars.joinToString("")
    }

    fun hashPassword(rawPassword: String): String {
        val clean = rawPassword.trim()
        if (clean.isEmpty()) return ""
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val derived = deriveKey(clean.toCharArray(), salt)
        return "$PREFIX$${toHex(salt)}$${toHex(derived)}"
    }

    fun verifyPassword(rawPassword: String, storedHash: String): Boolean {
        val clean = rawPassword.trim()
        if (clean.isEmpty() || storedHash.isBlank()) return false
        val parts = storedHash.split("$")
        if (parts.size != 3 || parts[0] != PREFIX) return false
        val salt = fromHex(parts[1]) ?: return false
        val expected = fromHex(parts[2]) ?: return false
        val actual = deriveKey(clean.toCharArray(), salt)
        return MessageDigest.isEqual(actual, expected)
    }

    private fun deriveKey(password: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun toHex(bytes: ByteArray): String = buildString(bytes.size * 2) {
        bytes.forEach { b ->
            val v = b.toInt() and 0xFF
            append(HEX[v ushr 4])
            append(HEX[v and 0x0F])
        }
    }

    private fun fromHex(hex: String): ByteArray? {
        if (hex.length % 2 != 0) return null
        return runCatching {
            ByteArray(hex.length / 2) { i ->
                hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        }.getOrNull()
    }

    private const val HEX = "0123456789abcdef"
}
