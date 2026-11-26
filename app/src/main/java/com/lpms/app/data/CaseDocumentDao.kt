package com.lpms.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CaseDocumentDao {

    @Query("SELECT * FROM case_documents WHERE caseId = :caseId ORDER BY addedAt DESC, id DESC")
    fun observeForCase(caseId: Long): Flow<List<CaseDocument>>

    @Query("SELECT * FROM case_documents WHERE caseId = :caseId ORDER BY addedAt DESC, id DESC")
    suspend fun getForCaseOnce(caseId: Long): List<CaseDocument>

    @Query("SELECT * FROM case_documents ORDER BY id ASC")
    suspend fun getAllOnce(): List<CaseDocument>

    @Query("SELECT * FROM case_documents WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CaseDocument?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(document: CaseDocument): Long

    @Update
    suspend fun update(document: CaseDocument)

    @Query("UPDATE case_documents SET title = :title WHERE id = :id")
    suspend fun rename(id: Long, title: String)

    @Query("UPDATE case_documents SET docType = :docType WHERE id = :id")
    suspend fun updateDocType(id: Long, docType: String)

    @Query("UPDATE case_documents SET note = :note WHERE id = :id")
    suspend fun updateNote(id: Long, note: String?)

    @Query("DELETE FROM case_documents WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM case_documents")
    suspend fun deleteAll()
}
