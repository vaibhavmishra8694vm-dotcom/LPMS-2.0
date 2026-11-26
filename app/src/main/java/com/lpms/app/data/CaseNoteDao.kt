package com.lpms.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CaseNoteDao {

    @Query("SELECT * FROM case_notes WHERE caseId = :caseId ORDER BY pinned DESC, updatedAt DESC, id DESC")
    fun observeForCase(caseId: Long): Flow<List<CaseNote>>

    @Query("SELECT * FROM case_notes WHERE caseId = :caseId ORDER BY pinned DESC, updatedAt DESC, id DESC")
    suspend fun getForCaseOnce(caseId: Long): List<CaseNote>

    @Query("SELECT * FROM case_notes ORDER BY id ASC")
    suspend fun getAllOnce(): List<CaseNote>

    @Query("SELECT * FROM case_notes WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CaseNote?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(note: CaseNote): Long

    @Update
    suspend fun update(note: CaseNote)

    @Query("UPDATE case_notes SET pinned = :pinned, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM case_notes WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM case_notes")
    suspend fun deleteAll()
}
