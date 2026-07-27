package com.example.data

import kotlinx.coroutines.flow.Flow

class PasswordRepository(private val passwordDao: PasswordDao) {
    val allPasswords: Flow<List<PasswordItem>> = passwordDao.getAllPasswords()

    suspend fun getById(id: Int): PasswordItem? = passwordDao.getPasswordById(id)

    suspend fun insert(item: PasswordItem): Long = passwordDao.insertPassword(item)

    suspend fun update(item: PasswordItem) = passwordDao.updatePassword(item)

    suspend fun delete(item: PasswordItem) = passwordDao.deletePassword(item)

    suspend fun deleteById(id: Int) = passwordDao.deleteById(id)

    suspend fun deleteAll() = passwordDao.deleteAll()
}
