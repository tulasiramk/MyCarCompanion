package com.carcoststats.app.ui.common

import android.content.Context
import com.carcoststats.app.platform.widget.QuickAddWidgetProvider
import com.carcoststats.app.platform.work.Scheduler
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/** Shown as a snackbar after a delete; [undo] puts the entry back. */
data class UndoEvent(val message: String, val undo: suspend () -> Unit)

/** Lightweight shared event & status bus across feature ViewModels. */
object AppEventBus {
    private val _undoEvents = MutableSharedFlow<UndoEvent>(extraBufferCapacity = 1)
    val undoEvents: SharedFlow<UndoEvent> = _undoEvents.asSharedFlow()

    private val _startupError = MutableStateFlow<String?>(null)
    val startupError: StateFlow<String?> = _startupError.asStateFlow()

    fun emitUndo(event: UndoEvent) {
        _undoEvents.tryEmit(event)
    }

    fun setStartupError(message: String?) {
        _startupError.value = message
    }

    fun afterDataChange(appContext: Context) {
        runCatching { QuickAddWidgetProvider.updateAll(appContext) }
        runCatching { Scheduler.ensureScheduled(appContext) }
    }
}
