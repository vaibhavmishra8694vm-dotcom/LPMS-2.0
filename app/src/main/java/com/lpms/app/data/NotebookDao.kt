package com.lpms.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NotebookDao {

    @Query("SELECT * FROM notebooks ORDER BY updatedAt DESC, id DESC")
    fun observeAll(): Flow<List<Notebook>>

    @Query("SELECT * FROM notebooks WHERE id = :notebookId")
    fun observeById(notebookId: Long): Flow<Notebook?>

    @Query("SELECT * FROM notebooks WHERE id = :notebookId")
    suspend fun getById(notebookId: Long): Notebook?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(notebook: Notebook): Long

    @Query("UPDATE notebooks SET title = :title, updatedAt = :updatedAt WHERE id = :notebookId")
    suspend fun updateTitle(notebookId: Long, title: String, updatedAt: Long)

    @Query("UPDATE notebooks SET emoji = :emoji, updatedAt = :updatedAt WHERE id = :notebookId")
    suspend fun updateEmoji(notebookId: Long, emoji: String, updatedAt: Long)

    @Query("DELETE FROM notebooks WHERE id = :notebookId")
    suspend fun deleteById(notebookId: Long)

    @Query("SELECT * FROM notebooks ORDER BY id ASC")
    suspend fun getAllOnce(): List<Notebook>

    @Query("DELETE FROM notebooks")
    suspend fun deleteAll()
}
