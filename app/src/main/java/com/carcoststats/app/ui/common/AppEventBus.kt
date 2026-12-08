package com.carcoststats.app.ui.common

import com.carcoststats.app.R
import android.content.Context
import com.carcoststats.app.data.backup.BackupManager
import com.carcoststats.app.platform.widget.QuickAddWidgetProvider
import com.carcoststats.app.platform.work.Scheduler
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/** Shown as a snackbar after a delete; [undo] puts the entry back. */
data class UndoEvent(
    @androidx.annotation.StringRes val messageRes: Int = 0,
    @androidx.annotation.PluralsRes val pluralRes: Int = 0,
    val count: Int = 0,
    val undo: suspend () -> Unit
)

/** Lightweight shared event & status bus across feature ViewModels. */
object AppEventBus {
    private val _undoEvents = MutableSharedFlow<UndoEvent>(extraBufferCapacity = 1)
    val undoEvents: SharedFlow<UndoEvent> = _undoEvents.asSharedFlow()

    private val _restoreCompleted = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val restoreCompleted: SharedFlow<Unit> = _restoreCompleted.asSharedFlow()

    private val _startupError = MutableStateFlow<String?>(null)
    val startupError: StateFlow<String?> = _startupError.asStateFlow()

    fun emitUndo(event: UndoEvent) {
        _undoEvents.tryEmit(event)
    }

    fun notifyRestoreCompleted() {
        _restoreCompleted.tryEmit(Unit)
    }

    fun setStartupError(message: String?) {
        _startupError.value = message
    }

    fun afterDataChange(appContext: Context) {
        runCatching { QuickAddWidgetProvider.refresh(appContext) }
        runCatching { Scheduler.ensureScheduled(appContext) }
        // Auto-backup: queue a debounced background backup after every data change.
        runCatching { BackupManager.onDataChanged(appContext) }
    }
}
