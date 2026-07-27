package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PasswordDao {
    @Query("SELECT * FROM passwords ORDER BY isFavorite DESC, title ASC")
    fun getAllPasswords(): Flow<List<PasswordItem>>

    @Query("SELECT * FROM passwords WHERE id = :id")
    suspend fun getPasswordById(id: Int): PasswordItem?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPassword(item: PasswordItem): Long

    @Update
    suspend fun updatePassword(item: PasswordItem)

    @Delete
    suspend fun deletePassword(item: PasswordItem)

    @Query("DELETE FROM passwords WHERE id = :id")
    suspend fun deleteById(id: Int)

    @Query("DELETE FROM passwords")
    suspend fun deleteAll()
}
