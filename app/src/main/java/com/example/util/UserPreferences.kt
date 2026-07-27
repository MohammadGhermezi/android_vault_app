package com.example.util

import android.content.Context
import android.content.SharedPreferences

class UserPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("vault_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_MASTER_PIN_HASH = "master_pin_hash"
        private const val KEY_PIN_HINT = "pin_hint"
        private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val KEY_DARK_THEME = "dark_theme_enabled"
    }

    fun hasMasterPin(): Boolean {
        return !prefs.getString(KEY_MASTER_PIN_HASH, null).isNullOrEmpty()
    }

    fun setMasterPin(pin: String, hint: String = "") {
        val hash = SecurityUtils.hashPin(pin)
        prefs.edit()
            .putString(KEY_MASTER_PIN_HASH, hash)
            .putString(KEY_PIN_HINT, hint)
            .apply()
    }

    fun verifyPin(pin: String): Boolean {
        val storedHash = prefs.getString(KEY_MASTER_PIN_HASH, null) ?: return false
        val enteredHash = SecurityUtils.hashPin(pin)
        return storedHash == enteredHash
    }

    fun getPinHint(): String {
        return prefs.getString(KEY_PIN_HINT, "") ?: ""
    }

    fun isBiometricEnabled(): Boolean {
        return prefs.getBoolean(KEY_BIOMETRIC_ENABLED, true)
    }

    fun setBiometricEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply()
    }

    fun isDarkTheme(): Boolean {
        return prefs.getBoolean(KEY_DARK_THEME, false)
    }

    fun setDarkTheme(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_THEME, enabled).apply()
    }
}

