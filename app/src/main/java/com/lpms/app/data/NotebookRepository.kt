package com.lpms.app.data

import android.content.Context
import kotlinx.coroutines.flow.Flow

class NotebookRepository(
    private val notebookDao: NotebookDao,
    private val onBeforeDeleteNotebook: (suspend (Long) -> Unit)? = null,
) {

    fun observeNotebooks(): Flow<List<Notebook>> = notebookDao.observeAll()

    fun observeNotebook(notebookId: Long): Flow<Notebook?> = notebookDao.observeById(notebookId)

    suspend fun createNotebook(rawTitle: String): Long {
        val cleanTitle = rawTitle.trim().ifEmpty { NotebookEmojiMatcher.DEFAULT_TITLE }
        val emoji = NotebookEmojiMatcher.matchEmoji(cleanTitle)
        val now = System.currentTimeMillis()
        return notebookDao.insert(
            Notebook(
                title = cleanTitle,
                emoji = emoji,
                createdAt = now,
                updatedAt = now,
            )
        )
    }

    suspend fun renameNotebook(notebookId: Long, rawTitle: String) {
        val cleanTitle = rawTitle.trim().ifEmpty { NotebookEmojiMatcher.DEFAULT_TITLE }
        notebookDao.updateTitle(
            notebookId = notebookId,
            title = cleanTitle,
            updatedAt = System.currentTimeMillis(),
        )
    }

    suspend fun updateEmoji(notebookId: Long, emoji: String) {
        val cleanEmoji = emoji.trim().ifEmpty { NotebookEmojiMatcher.DEFAULT_EMOJI }
        notebookDao.updateEmoji(
            notebookId = notebookId,
            emoji = cleanEmoji,
            updatedAt = System.currentTimeMillis(),
        )
    }

    suspend fun deleteNotebook(notebookId: Long) {
        onBeforeDeleteNotebook?.invoke(notebookId)
        notebookDao.deleteById(notebookId)
    }

    companion object {
        @Volatile
        private var instance: NotebookRepository? = null

        fun getInstance(context: Context): NotebookRepository {
            return instance ?: synchronized(this) {
                val appContext = context.applicationContext
                instance ?: NotebookRepository(
                    notebookDao = LpmsDatabase.getInstance(appContext).notebookDao(),
                    onBeforeDeleteNotebook = { notebookId ->
                        SourceRepository.getInstance(appContext).deleteAllSourcesForNotebook(notebookId)
                        CaseResearchLinker.getInstance(appContext).onNotebookDeleted(notebookId)
                    },
                ).also { instance = it }
            }
        }
    }
}
