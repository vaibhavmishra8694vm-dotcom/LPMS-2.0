package com.lpms.app.data

import java.util.ArrayDeque
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class OcrStage {
    WAITING,
    RUNNING,
}

data class OcrJobState(
    val sourceId: Long,
    val stage: OcrStage,
    val currentPage: Int = 0,
    val totalPages: Int = 0,
)

/**
 * App-wide sequential OCR queue ensuring strictly ONE OCR job runs at a time,
 * exposing live progress and active-running state as StateFlows (used for row UI
 * progress bars, Cancel, and FLAG_KEEP_SCREEN_ON).
 */
object OcrJobManager {

    private data class PendingOcrTask(
        val sourceId: Long,
        val onCancelledWhileWaiting: (suspend () -> Unit)?,
        val block: suspend (onProgress: (currentPage: Int, totalPages: Int) -> Unit) -> Unit,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Any()
    private val queue = ArrayDeque<PendingOcrTask>()

    private var activeSourceId: Long? = null
    private var activeJob: Job? = null

    private val _jobsState = MutableStateFlow<Map<Long, OcrJobState>>(emptyMap())
    val jobsState: StateFlow<Map<Long, OcrJobState>> = _jobsState.asStateFlow()

    val isAnyOcrRunning: StateFlow<Boolean> = _jobsState
        .map { map -> map.values.any { it.stage == OcrStage.RUNNING } }
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = false,
        )

    fun enqueue(
        sourceId: Long,
        onCancelledWhileWaiting: (suspend () -> Unit)? = null,
        block: suspend (onProgress: (currentPage: Int, totalPages: Int) -> Unit) -> Unit,
    ): Boolean {
        synchronized(lock) {
            if (activeSourceId == sourceId || queue.any { it.sourceId == sourceId }) {
                return false
            }
            queue.addLast(PendingOcrTask(sourceId, onCancelledWhileWaiting, block))
            _jobsState.update { current ->
                current + (sourceId to OcrJobState(sourceId = sourceId, stage = OcrStage.WAITING))
            }
            if (activeJob == null) {
                startNextLocked()
            }
            return true
        }
    }

    fun cancel(sourceId: Long) {
        var waitingCallback: (suspend () -> Unit)? = null
        synchronized(lock) {
            if (activeSourceId == sourceId) {
                activeJob?.cancel(CancellationException("OCR cancelled by user."))
                return
            }
            val iterator = queue.iterator()
            while (iterator.hasNext()) {
                val item = iterator.next()
                if (item.sourceId == sourceId) {
                    waitingCallback = item.onCancelledWhileWaiting
                    iterator.remove()
                    _jobsState.update { current -> current - sourceId }
                    break
                }
            }
        }
        waitingCallback?.let { cb ->
            scope.launch(Dispatchers.IO) {
                runCatching { cb() }
            }
        }
    }

    fun cancelAll() {
        synchronized(lock) {
            queue.clear()
            activeJob?.cancel(CancellationException("All app data cleared."))
            _jobsState.update { emptyMap() }
        }
    }

    private fun startNextLocked() {
        val next = queue.pollFirst()
        if (next == null) {
            activeSourceId = null
            activeJob = null
            return
        }

        activeSourceId = next.sourceId
        _jobsState.update { current ->
            current + (
                next.sourceId to OcrJobState(
                    sourceId = next.sourceId,
                    stage = OcrStage.RUNNING,
                    currentPage = 0,
                    totalPages = 0,
                )
                )
        }

        activeJob = scope.launch {
            try {
                next.block { currentPage, totalPages ->
                    _jobsState.update { current ->
                        if (current.containsKey(next.sourceId)) {
                            current + (
                                next.sourceId to OcrJobState(
                                    sourceId = next.sourceId,
                                    stage = OcrStage.RUNNING,
                                    currentPage = currentPage,
                                    totalPages = totalPages,
                                )
                                )
                        } else {
                            current
                        }
                    }
                }
            } finally {
                synchronized(lock) {
                    _jobsState.update { current -> current - next.sourceId }
                    activeSourceId = null
                    activeJob = null
                    startNextLocked()
                }
            }
        }
    }
}
