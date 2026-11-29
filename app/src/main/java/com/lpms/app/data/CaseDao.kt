package com.lpms.app.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class CaseListItem(
    @Embedded val caseEntity: CaseEntity,
    val clientName: String?,
    val nextHearingDate: String?,
    val latestStage: String?,
    val documentCount: Int = 0,
    val noteCount: Int = 0,
    val draftCount: Int = 0,
) {
    val effectiveStage: String
        get() = caseEntity.currentStage.ifBlank { latestStage.orEmpty() }
}

@Dao
interface CaseDao {

    @Query(
        "SELECT cs.*, cl.name AS clientName, " +
            "COALESCE(" +
            "(SELECT MIN(h.date) FROM hearings h WHERE h.caseId = cs.id AND h.date >= :todayIso AND LOWER(TRIM(h.purpose)) NOT IN ('filed', 'disposed')), " +
            "(SELECT MIN(h.date) FROM hearings h WHERE h.caseId = cs.id AND h.date > :todayIso)" +
            ") AS nextHearingDate, " +
            "(SELECT h2.purpose FROM hearings h2 WHERE h2.caseId = cs.id AND TRIM(h2.purpose) != '' " +
            " ORDER BY h2.date DESC, h2.id DESC LIMIT 1) AS latestStage, " +
            "(SELECT COUNT(*) FROM case_documents d WHERE d.caseId = cs.id) AS documentCount, " +
            "(SELECT COUNT(*) FROM case_notes n WHERE n.caseId = cs.id) AS noteCount, " +
            "(SELECT COUNT(*) FROM drafts dr WHERE dr.caseId = cs.id) AS draftCount " +
            "FROM cases cs " +
            "LEFT JOIN clients cl ON cl.id = cs.clientId " +
            "ORDER BY CASE WHEN cs.status = 'Active' THEN 0 ELSE 1 END, cs.createdAt DESC"
    )
    fun observeAllCaseListItems(todayIso: String): Flow<List<CaseListItem>>

    @Query(
        "SELECT cs.*, cl.name AS clientName, " +
            "COALESCE(" +
            "(SELECT MIN(h.date) FROM hearings h WHERE h.caseId = cs.id AND h.date >= :todayIso AND LOWER(TRIM(h.purpose)) NOT IN ('filed', 'disposed')), " +
            "(SELECT MIN(h.date) FROM hearings h WHERE h.caseId = cs.id AND h.date > :todayIso)" +
            ") AS nextHearingDate, " +
            "(SELECT h2.purpose FROM hearings h2 WHERE h2.caseId = cs.id AND TRIM(h2.purpose) != '' " +
            " ORDER BY h2.date DESC, h2.id DESC LIMIT 1) AS latestStage, " +
            "(SELECT COUNT(*) FROM case_documents d WHERE d.caseId = cs.id) AS documentCount, " +
            "(SELECT COUNT(*) FROM case_notes n WHERE n.caseId = cs.id) AS noteCount, " +
            "(SELECT COUNT(*) FROM drafts dr WHERE dr.caseId = cs.id) AS draftCount " +
            "FROM cases cs " +
            "LEFT JOIN clients cl ON cl.id = cs.clientId " +
            "WHERE cs.clientId = :clientId " +
            "ORDER BY CASE WHEN cs.status = 'Active' THEN 0 ELSE 1 END, cs.createdAt DESC"
    )
    fun observeCaseListItemsForClient(clientId: Long, todayIso: String): Flow<List<CaseListItem>>

    @Query("SELECT * FROM cases ORDER BY createdAt DESC")
    fun observeAllCases(): Flow<List<CaseEntity>>

    @Query("SELECT * FROM cases ORDER BY id ASC")
    suspend fun getAllCasesOnce(): List<CaseEntity>

    @Query("SELECT * FROM cases WHERE id = :caseId LIMIT 1")
    fun observeCaseById(caseId: Long): Flow<CaseEntity?>

    @Query("SELECT * FROM cases WHERE id = :caseId LIMIT 1")
    suspend fun getCaseById(caseId: Long): CaseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCase(caseEntity: CaseEntity): Long

    @Update
    suspend fun updateCase(caseEntity: CaseEntity)

    @Query("UPDATE cases SET status = :status, disposalDate = :disposalDate, updatedAt = :updatedAt WHERE id = :caseId")
    suspend fun updateCaseStatus(
        caseId: Long,
        status: String,
        disposalDate: String?,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query("UPDATE cases SET currentStage = :stage, updatedAt = :updatedAt WHERE id = :caseId")
    suspend fun updateCaseCurrentStage(
        caseId: Long,
        stage: String,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query("UPDATE cases SET updatedAt = :updatedAt WHERE id = :caseId")
    suspend fun touchCaseUpdatedAt(
        caseId: Long,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query("DELETE FROM cases WHERE id = :caseId")
    suspend fun deleteCaseById(caseId: Long)

    @Query("DELETE FROM cases")
    suspend fun deleteAllCases()
}
