package com.lpms.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class ChunkSearchRow(
    val chunkId: Long,
    val sourceId: Long,
    val sourceTitle: String,
    val sourceType: String,
    val chunkIndex: Int,
    val pageNumber: Int?,
    val text: String,
    val matchInfo: ByteArray?,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ChunkSearchRow) return false
        return chunkId == other.chunkId &&
            sourceId == other.sourceId &&
            sourceTitle == other.sourceTitle &&
            sourceType == other.sourceType &&
            chunkIndex == other.chunkIndex &&
            pageNumber == other.pageNumber &&
            text == other.text &&
            matchInfo.contentEquals(other.matchInfo)
    }

    override fun hashCode(): Int {
        var result = chunkId.hashCode()
        result = 31 * result + sourceId.hashCode()
        result = 31 * result + sourceTitle.hashCode()
        result = 31 * result + sourceType.hashCode()
        result = 31 * result + chunkIndex
        result = 31 * result + (pageNumber ?: 0)
        result = 31 * result + text.hashCode()
        result = 31 * result + (matchInfo?.contentHashCode() ?: 0)
        return result
    }
}

data class ChunkWithSource(
    val chunkId: Long,
    val sourceId: Long,
    val sourceTitle: String,
    val sourceType: String,
    val chunkIndex: Int,
    val pageNumber: Int?,
    val text: String,
)

@Dao
interface ChunkDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(chunks: List<Chunk>)

    @Query("SELECT * FROM chunks WHERE sourceId = :sourceId ORDER BY chunkIndex ASC, id ASC")
    fun observeBySource(sourceId: Long): Flow<List<Chunk>>

    @Query("SELECT * FROM chunks WHERE sourceId = :sourceId ORDER BY chunkIndex ASC, id ASC")
    suspend fun getBySourceOnce(sourceId: Long): List<Chunk>

    @Query("SELECT * FROM chunks ORDER BY id ASC")
    suspend fun getAllOnce(): List<Chunk>

    @Query("DELETE FROM chunks WHERE sourceId = :sourceId")
    suspend fun deleteBySourceId(sourceId: Long)

    @Query("DELETE FROM chunks WHERE notebookId = :notebookId")
    suspend fun deleteByNotebookId(notebookId: Long)

    @Query("DELETE FROM chunks")
    suspend fun deleteAll()

    @Query(
        """
        SELECT
            c.id AS chunkId,
            c.sourceId AS sourceId,
            s.title AS sourceTitle,
            s.type AS sourceType,
            c.chunkIndex AS chunkIndex,
            c.pageNumber AS pageNumber,
            c.text AS text,
            matchinfo(chunks_fts, 'pcnalx') AS matchInfo
        FROM chunks_fts
        INNER JOIN chunks c ON c.id = chunks_fts.docid
        INNER JOIN sources s ON s.id = c.sourceId
        WHERE c.notebookId = :notebookId
          AND s.enabled = 1
          AND s.status = 'READY'
          AND chunks_fts MATCH :ftsQuery
        LIMIT :rawLimit
        """
    )
    suspend fun searchFtsWithMatchInfo(
        notebookId: Long,
        ftsQuery: String,
        rawLimit: Int,
    ): List<ChunkSearchRow>

    @Query(
        """
        SELECT
            c.id AS chunkId,
            c.sourceId AS sourceId,
            s.title AS sourceTitle,
            s.type AS sourceType,
            c.chunkIndex AS chunkIndex,
            c.pageNumber AS pageNumber,
            c.text AS text
        FROM chunks c
        INNER JOIN sources s ON s.id = c.sourceId
        WHERE c.notebookId = :notebookId
          AND s.enabled = 1
          AND s.status = 'READY'
        ORDER BY c.sourceId ASC, c.chunkIndex ASC
        """
    )
    suspend fun getEnabledChunksInNotebook(notebookId: Long): List<ChunkWithSource>
}
