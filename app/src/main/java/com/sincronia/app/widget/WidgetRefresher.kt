package com.sincronia.app.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import com.sincronia.app.core.database.AppDatabase
import com.sincronia.app.core.log.AppLogger
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

/**
 * Sprint 9: redraws the widget whenever a table it shows changes, whoever wrote it (the app, the sync or
 * the widget itself). Writes only happen while the process is alive, so this covers all of them; the
 * passing of time (ended events, a new day) is covered by `updatePeriodMillis`.
 */
@Singleton
class WidgetRefresher @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val database: AppDatabase,
    private val logger: AppLogger,
) {
    @OptIn(FlowPreview::class)
    fun start(scope: CoroutineScope) {
        scope.launch {
            database.invalidationTracker.createFlow(*TABLES, emitInitialState = false)
                .debounce(DEBOUNCE_MILLIS)
                .collect {
                    try {
                        TodayWidget().updateAll(context)
                    } catch (cancellation: CancellationException) {
                        throw cancellation
                    } catch (error: Exception) {
                        logger.w(TAG, "Widget update failed", error)
                    }
                }
        }
    }

    private companion object {
        const val TAG = "Widget"
        const val DEBOUNCE_MILLIS = 800L
        val TABLES = arrayOf("events", "tasks", "alarms", "habits", "habit_checks", "task_xp")
    }
}
