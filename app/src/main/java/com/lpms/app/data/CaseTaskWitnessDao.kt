package com.lpms.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CaseTaskDao {
    @Query("SELECT * FROM case_tasks WHERE caseId = :caseId ORDER BY done ASC, dueDate ASC, id DESC")
    fun observeForCase(caseId: Long): Flow<List<CaseTask>>

    @Query("SELECT * FROM case_tasks ORDER BY id ASC")
    suspend fun getAllOnce(): List<CaseTask>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: CaseTask): Long

    @Update
    suspend fun update(task: CaseTask)

    @Delete
    suspend fun delete(task: CaseTask)

    @Query("DELETE FROM case_tasks")
    suspend fun deleteAll()
}

@Dao
interface CaseWitnessDao {
    @Query("SELECT * FROM case_witnesses WHERE caseId = :caseId ORDER BY id ASC")
    fun observeForCase(caseId: Long): Flow<List<CaseWitness>>

    @Query("SELECT * FROM case_witnesses ORDER BY id ASC")
    suspend fun getAllOnce(): List<CaseWitness>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(witness: CaseWitness): Long

    @Update
    suspend fun update(witness: CaseWitness)

    @Delete
    suspend fun delete(witness: CaseWitness)

    @Query("DELETE FROM case_witnesses")
    suspend fun deleteAll()
}
