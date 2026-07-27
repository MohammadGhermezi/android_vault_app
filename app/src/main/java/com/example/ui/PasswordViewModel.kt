package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.PasswordItem
import com.example.data.PasswordRepository
import com.example.util.PasswordStrength
import com.example.util.SecurityUtils
import com.example.util.UserPreferences
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class SecurityHealthReport(
    val totalCount: Int = 0,
    val weakCount: Int = 0,
    val reusedCount: Int = 0,
    val healthyCount: Int = 0,
    val healthScore: Int = 100
)

class PasswordViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: PasswordRepository
    val userPrefs: UserPreferences

    private val _isLocked = MutableStateFlow(true)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val _hasMasterPin = MutableStateFlow(false)
    val hasMasterPin: StateFlow<Boolean> = _hasMasterPin.asStateFlow()

    private val _isDarkTheme = MutableStateFlow(false)
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _isHealthAuditMode = MutableStateFlow(false)
    val isHealthAuditMode: StateFlow<Boolean> = _isHealthAuditMode.asStateFlow()

    private val _toastEvent = MutableSharedFlow<String>()
    val toastEvent = _toastEvent.asSharedFlow()

    // Plain text visible password map by ID
    private val _visiblePasswords = MutableStateFlow<Map<Int, String>>(emptyMap())
    val visiblePasswords: StateFlow<Map<Int, String>> = _visiblePasswords.asStateFlow()

    init {
        val db = AppDatabase.getDatabase(application)
        repository = PasswordRepository(db.passwordDao())
        userPrefs = UserPreferences(application)
        _hasMasterPin.value = userPrefs.hasMasterPin()
        _isDarkTheme.value = userPrefs.isDarkTheme()
    }

    fun setDarkTheme(enabled: Boolean) {
        userPrefs.setDarkTheme(enabled)
        _isDarkTheme.value = enabled
        emitToast(if (enabled) "Dark Purple Theme enabled" else "Light Theme enabled")
    }

    val rawPasswords: StateFlow<List<PasswordItem>> = repository.allPasswords
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val filteredPasswords: StateFlow<List<PasswordItem>> = combine(
        rawPasswords,
        _searchQuery,
        _selectedCategory,
        _isHealthAuditMode
    ) { items, query, category, healthMode ->
        items.filter { item ->
            val matchesQuery = query.isEmpty() ||
                    item.title.contains(query, ignoreCase = true) ||
                    item.username.contains(query, ignoreCase = true) ||
                    item.websiteUrl.contains(query, ignoreCase = true)

            val matchesCategory = when (category) {
                "All" -> true
                "Favorites" -> item.isFavorite
                else -> item.category.equals(category, ignoreCase = true)
            }

            val matchesHealth = if (healthMode) {
                val decrypted = SecurityUtils.decryptPassword(item.passwordEncrypted)
                val strength = SecurityUtils.calculateStrength(decrypted)
                strength == PasswordStrength.WEAK || strength == PasswordStrength.FAIR
            } else {
                true
            }

            matchesQuery && matchesCategory && matchesHealth
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val healthReport: StateFlow<SecurityHealthReport> = rawPasswords.combine(_isLocked) { items, locked ->
        if (items.isEmpty()) return@combine SecurityHealthReport()

        var weak = 0
        val passwordCountMap = mutableMapOf<String, Int>()

        items.forEach { item ->
            val plain = SecurityUtils.decryptPassword(item.passwordEncrypted)
            val str = SecurityUtils.calculateStrength(plain)
            if (str == PasswordStrength.WEAK || str == PasswordStrength.FAIR) {
                weak++
            }
            if (plain.isNotEmpty()) {
                passwordCountMap[plain] = (passwordCountMap[plain] ?: 0) + 1
            }
        }

        val reused = passwordCountMap.values.count { it > 1 }
        val healthy = items.size - weak

        val score = if (items.isNotEmpty()) {
            val ratio = (healthy.toDouble() / items.size.toDouble()) * 100
            val penalty = reused * 10
            (ratio.toInt() - penalty).coerceIn(0, 100)
        } else 100

        SecurityHealthReport(
            totalCount = items.size,
            weakCount = weak,
            reusedCount = reused,
            healthyCount = healthy,
            healthScore = score
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SecurityHealthReport()
    )

    fun setupMasterPin(pin: String, hint: String) {
        userPrefs.setMasterPin(pin, hint)
        _hasMasterPin.value = true
        _isLocked.value = false
        emitToast("Master Lock configured! Vault unlocked.")
    }

    fun unlockWithPin(pin: String): Boolean {
        return if (userPrefs.verifyPin(pin)) {
            _isLocked.value = false
            emitToast("Vault Unlocked")
            true
        } else {
            emitToast("Incorrect Master PIN")
            false
        }
    }

    fun unlockWithBiometrics(): Boolean {
        if (!userPrefs.hasMasterPin()) {
            emitToast("Please create a Master PIN first")
            return false
        }
        if (!userPrefs.isBiometricEnabled()) {
            emitToast("Biometrics is disabled in Settings")
            return false
        }
        _isLocked.value = false
        emitToast("Biometric verification successful")
        return true
    }

    fun lockVault() {
        _isLocked.value = true
        _visiblePasswords.value = emptyMap()
        emitToast("Vault Locked")
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedCategory(category: String) {
        _selectedCategory.value = category
    }

    fun toggleHealthAuditMode() {
        _isHealthAuditMode.value = !_isHealthAuditMode.value
    }

    fun togglePasswordVisibility(itemId: Int) {
        val current = _visiblePasswords.value.toMutableMap()
        if (current.containsKey(itemId)) {
            current.remove(itemId)
        } else {
            val item = rawPasswords.value.find { it.id == itemId }
            if (item != null) {
                current[itemId] = SecurityUtils.decryptPassword(item.passwordEncrypted)
            }
        }
        _visiblePasswords.value = current
    }

    fun decryptPassword(encryptedText: String): String {
        return SecurityUtils.decryptPassword(encryptedText)
    }

    fun savePassword(
        id: Int = 0,
        title: String,
        username: String,
        plainPassword: String,
        category: String,
        websiteUrl: String,
        notes: String,
        isFavorite: Boolean
    ) {
        viewModelScope.launch {
            val encrypted = SecurityUtils.encryptPassword(plainPassword)
            val item = PasswordItem(
                id = id,
                title = title.ifBlank { "Untitled Account" },
                username = username,
                passwordEncrypted = encrypted,
                category = category,
                websiteUrl = websiteUrl,
                notes = notes,
                isFavorite = isFavorite,
                updatedAt = System.currentTimeMillis()
            )
            if (id == 0) {
                repository.insert(item)
                emitToast("Saved password for ${item.title}")
            } else {
                repository.update(item)
                emitToast("Updated password for ${item.title}")
            }
        }
    }

    fun toggleFavorite(item: PasswordItem) {
        viewModelScope.launch {
            val updated = item.copy(isFavorite = !item.isFavorite)
            repository.update(updated)
        }
    }

    fun deletePassword(item: PasswordItem) {
        viewModelScope.launch {
            repository.delete(item)
            emitToast("Deleted ${item.title}")
        }
    }

    fun exportVaultJson(): String {
        val array = JSONArray()
        rawPasswords.value.forEach { item ->
            val obj = JSONObject()
            obj.put("title", item.title)
            obj.put("username", item.username)
            obj.put("password", SecurityUtils.decryptPassword(item.passwordEncrypted))
            obj.put("category", item.category)
            obj.put("websiteUrl", item.websiteUrl)
            obj.put("notes", item.notes)
            obj.put("isFavorite", item.isFavorite)
            array.put(obj)
        }
        val plainJson = array.toString()
        // Encrypt the JSON payload for backup security
        return SecurityUtils.encryptPassword(plainJson)
    }

    fun importVaultJson(inputString: String): Boolean {
        return try {
            val trimmed = inputString.trim()
            val jsonString = if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
                trimmed
            } else {
                SecurityUtils.decryptPassword(trimmed)
            }

            val array = JSONArray(jsonString)
            viewModelScope.launch {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val title = obj.optString("title", "Imported Account")
                    val username = obj.optString("username", "")
                    val password = obj.optString("password", "")
                    val category = obj.optString("category", "Logins")
                    val websiteUrl = obj.optString("websiteUrl", "")
                    val notes = obj.optString("notes", "")
                    val isFavorite = obj.optBoolean("isFavorite", false)

                    val encrypted = SecurityUtils.encryptPassword(password)
                    repository.insert(
                        PasswordItem(
                            title = title,
                            username = username,
                            passwordEncrypted = encrypted,
                            category = category,
                            websiteUrl = websiteUrl,
                            notes = notes,
                            isFavorite = isFavorite
                        )
                    )
                }
                emitToast("Imported ${array.length()} accounts successfully")
            }
            true
        } catch (e: Exception) {
            emitToast("Invalid or corrupted encrypted backup string")
            false
        }
    }

    fun clearAllVaultItems() {
        viewModelScope.launch {
            repository.deleteAll()
            _visiblePasswords.value = emptyMap()
            emitToast("All vault accounts cleared")
        }
    }

    private fun emitToast(msg: String) {
        viewModelScope.launch {
            _toastEvent.emit(msg)
        }
    }
}
