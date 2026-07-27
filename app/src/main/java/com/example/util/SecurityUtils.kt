package com.example.util

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

enum class PasswordStrength(val label: String, val score: Int) {
    WEAK("Weak", 25),
    FAIR("Fair", 50),
    GOOD("Good", 75),
    STRONG("Strong", 100)
}

object SecurityUtils {

    private const val AES_KEY_STRING = "VaultSecKey2026X" // 16 bytes local cipher key

    /**
     * Hash the Master PIN using SHA-256 for secure local verification
     */
    fun hashPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("VaultSalt2026_$pin".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    /**
     * Simple AES encryption for stored passwords in local SQLite DB
     */
    fun encryptPassword(plainText: String): String {
        if (plainText.isEmpty()) return ""
        return try {
            val keySpec = SecretKeySpec(AES_KEY_STRING.toByteArray(Charsets.UTF_8), "AES")
            val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
            cipher.init(Cipher.ENCRYPT_MODE, keySpec)
            val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            Base64.encodeToString(encrypted, Base64.NO_WRAP)
        } catch (e: Exception) {
            // Fallback obfuscation if AES cipher fails
            Base64.encodeToString(plainText.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        }
    }

    /**
     * Simple AES decryption
     */
    fun decryptPassword(encryptedText: String): String {
        if (encryptedText.isEmpty()) return ""
        return try {
            val keySpec = SecretKeySpec(AES_KEY_STRING.toByteArray(Charsets.UTF_8), "AES")
            val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, keySpec)
            val decoded = Base64.decode(encryptedText, Base64.NO_WRAP)
            String(cipher.doFinal(decoded), Charsets.UTF_8)
        } catch (e: Exception) {
            try {
                String(Base64.decode(encryptedText, Base64.NO_WRAP), Charsets.UTF_8)
            } catch (ex: Exception) {
                encryptedText
            }
        }
    }

    /**
     * Evaluates password strength score (0..100) and returns PasswordStrength enum
     */
    fun calculateStrength(password: String): PasswordStrength {
        if (password.length < 6) return PasswordStrength.WEAK

        var score = 0
        if (password.length >= 8) score += 20
        if (password.length >= 12) score += 15
        if (password.length >= 16) score += 15

        if (password.any { it.isUpperCase() }) score += 15
        if (password.any { it.isLowerCase() }) score += 10
        if (password.any { it.isDigit() }) score += 10
        if (password.any { !it.isLetterOrDigit() }) score += 15

        return when {
            score >= 80 -> PasswordStrength.STRONG
            score >= 60 -> PasswordStrength.GOOD
            score >= 40 -> PasswordStrength.FAIR
            else -> PasswordStrength.WEAK
        }
    }

    /**
     * Generates a random secure password based on selected options
     */
    fun generatePassword(
        length: Int = 16,
        includeUppercase: Boolean = true,
        includeLowercase: Boolean = true,
        includeNumbers: Boolean = true,
        includeSymbols: Boolean = true
    ): String {
        val uppercaseChars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        val lowercaseChars = "abcdefghijklmnopqrstuvwxyz"
        val numberChars = "0123456789"
        val symbolChars = "!@#$%^&*()_+-=[]{}|;:,.<>?"

        val charPool = StringBuilder()
        val guaranteedChars = mutableListOf<Char>()
        val random = SecureRandom()

        if (includeUppercase) {
            charPool.append(uppercaseChars)
            guaranteedChars.add(uppercaseChars[random.nextInt(uppercaseChars.length)])
        }
        if (includeLowercase) {
            charPool.append(lowercaseChars)
            guaranteedChars.add(lowercaseChars[random.nextInt(lowercaseChars.length)])
        }
        if (includeNumbers) {
            charPool.append(numberChars)
            guaranteedChars.add(numberChars[random.nextInt(numberChars.length)])
        }
        if (includeSymbols) {
            charPool.append(symbolChars)
            guaranteedChars.add(symbolChars[random.nextInt(symbolChars.length)])
        }

        if (charPool.isEmpty()) {
            charPool.append(lowercaseChars)
            guaranteedChars.add(lowercaseChars[random.nextInt(lowercaseChars.length)])
        }

        val resultChars = mutableListOf<Char>()
        resultChars.addAll(guaranteedChars)

        while (resultChars.size < length) {
            val randomIndex = random.nextInt(charPool.length)
            resultChars.add(charPool[randomIndex])
        }

        resultChars.shuffle(random)
        return resultChars.take(length).joinToString("")
    }
}
