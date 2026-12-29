package com.lpms.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FeeDao {

    @Query("SELECT * FROM fee_entries WHERE caseId = :caseId ORDER BY date DESC, id DESC")
    fun observeForCase(caseId: Long): Flow<List<FeeEntry>>

    @Query("SELECT * FROM fee_entries WHERE caseId = :caseId ORDER BY date ASC, id ASC")
    suspend fun getForCaseOnce(caseId: Long): List<FeeEntry>

    @Query("SELECT * FROM fee_entries ORDER BY date DESC, id DESC")
    suspend fun getAllOnce(): List<FeeEntry>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: FeeEntry): Long

    @Query("DELETE FROM fee_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM fee_entries WHERE caseId = :caseId")
    suspend fun deleteByCaseId(caseId: Long)

    @Query("DELETE FROM fee_entries")
    suspend fun deleteAll()
}
