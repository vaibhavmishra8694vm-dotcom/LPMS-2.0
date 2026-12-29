package com.lpms.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SourceDao {

    @Query("SELECT * FROM sources WHERE notebookId = :notebookId ORDER BY createdAt DESC, id DESC")
    fun observeByNotebook(notebookId: Long): Flow<List<Source>>

    @Query("SELECT * FROM sources WHERE id = :sourceId")
    fun observeById(sourceId: Long): Flow<Source?>

    @Query("SELECT * FROM sources WHERE id = :sourceId")
    suspend fun getById(sourceId: Long): Source?

    @Query("SELECT * FROM sources WHERE notebookId = :notebookId ORDER BY createdAt DESC, id DESC")
    suspend fun getByNotebookOnce(notebookId: Long): List<Source>

    @Query("SELECT * FROM sources ORDER BY id ASC")
    suspend fun getAllOnce(): List<Source>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(source: Source): Long

    @Query("UPDATE sources SET title = :title WHERE id = :sourceId")
    suspend fun updateTitle(sourceId: Long, title: String)

    @Query("UPDATE sources SET enabled = :enabled WHERE id = :sourceId")
    suspend fun updateEnabled(sourceId: Long, enabled: Boolean)

    @Query(
        """
        UPDATE sources
        SET status = :status,
            errorMessage = :errorMessage,
            pageCount = :pageCount,
            charCount = :charCount
        WHERE id = :sourceId
        """
    )
    suspend fun updateStatus(
        sourceId: Long,
        status: String,
        errorMessage: String?,
        pageCount: Int,
        charCount: Int,
    )

    @Query(
        """
        UPDATE sources
        SET title = :title,
            originalUri = :originalUri
        WHERE id = :sourceId
        """
    )
    suspend fun updateTitleAndUri(
        sourceId: Long,
        title: String,
        originalUri: String?,
    )

    @Query("DELETE FROM sources WHERE id = :sourceId")
    suspend fun deleteById(sourceId: Long)

    @Query("DELETE FROM sources WHERE notebookId = :notebookId")
    suspend fun deleteByNotebookId(notebookId: Long)

    @Query("DELETE FROM sources")
    suspend fun deleteAll()
}
