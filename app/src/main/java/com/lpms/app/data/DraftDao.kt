package com.lpms.app.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class DraftListItem(
    @Embedded val draft: Draft,
    val caseNumber: String?,
    val petitioner: String?,
    val respondent: String?,
    val parties: String?,
) {
    val displayParties: String
        get() {
            val p = petitioner.orEmpty().trim()
            val r = respondent.orEmpty().trim()
            return when {
                p.isNotEmpty() && r.isNotEmpty() -> "$p vs $r"
                p.isNotEmpty() -> p
                r.isNotEmpty() -> r
                else -> parties.orEmpty().trim()
            }
        }

    val linkedCaseSummary: String?
        get() {
            if (draft.caseId == null) return null
            val num = caseNumber.orEmpty().trim()
            val partyText = displayParties
            return when {
                num.isNotEmpty() && partyText.isNotEmpty() -> "$num · $partyText"
                num.isNotEmpty() -> num
                partyText.isNotEmpty() -> partyText
                else -> "Linked case"
            }
        }
}

@Dao
interface DraftDao {

    @Query(
        "SELECT d.*, c.caseNumber AS caseNumber, c.petitioner AS petitioner, " +
            "c.respondent AS respondent, c.parties AS parties " +
            "FROM drafts d " +
            "LEFT JOIN cases c ON c.id = d.caseId " +
            "ORDER BY d.updatedAt DESC, d.id DESC"
    )
    fun observeAllDraftItems(): Flow<List<DraftListItem>>

    @Query("SELECT * FROM drafts ORDER BY updatedAt DESC, id DESC")
    fun observeAllDrafts(): Flow<List<Draft>>

    @Query("SELECT * FROM drafts WHERE id = :draftId LIMIT 1")
    fun observeDraftById(draftId: Long): Flow<Draft?>

    @Query("SELECT * FROM drafts WHERE caseId = :caseId ORDER BY updatedAt DESC, id DESC")
    fun observeDraftsForCase(caseId: Long): Flow<List<Draft>>

    @Query("SELECT * FROM drafts WHERE caseId = :caseId ORDER BY updatedAt DESC, id DESC")
    suspend fun getForCaseOnce(caseId: Long): List<Draft>

    @Query("SELECT * FROM drafts WHERE id = :draftId LIMIT 1")
    suspend fun getById(draftId: Long): Draft?

    @Query("SELECT * FROM drafts ORDER BY id ASC")
    suspend fun getAllOnce(): List<Draft>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(draft: Draft): Long

    @Update
    suspend fun update(draft: Draft)

    @Query("UPDATE drafts SET title = :title, updatedAt = :updatedAt WHERE id = :draftId")
    suspend fun rename(
        draftId: Long,
        title: String,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query("UPDATE drafts SET title = :title, body = :body, updatedAt = :updatedAt WHERE id = :draftId")
    suspend fun updateContent(
        draftId: Long,
        title: String,
        body: String,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query("UPDATE drafts SET caseId = :caseId, updatedAt = :updatedAt WHERE id = :draftId")
    suspend fun updateCaseId(
        draftId: Long,
        caseId: Long?,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query("UPDATE drafts SET useLetterhead = :useLetterhead, updatedAt = :updatedAt WHERE id = :draftId")
    suspend fun updateUseLetterhead(
        draftId: Long,
        useLetterhead: Boolean,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query("DELETE FROM drafts WHERE id = :draftId")
    suspend fun deleteById(draftId: Long)

    @Query("DELETE FROM drafts")
    suspend fun deleteAll()
}
