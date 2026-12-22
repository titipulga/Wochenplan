package de.wochenplan.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.util.SizeF
import android.widget.RemoteViews
import de.wochenplan.app.appContainer
import de.wochenplan.app.util.weekStart
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDateTime

/** Redraws all placed widgets from Room. Called after every mutation, date change and resize. */
object WidgetUpdater {
    private const val TAG = "WidgetUpdater"

    /** Reads and draws under one lock, so an older snapshot can never overwrite a newer one. */
    private val mutex = Mutex()

    suspend fun updateAll(context: Context) = mutex.withLock {
        try {
            update(context.applicationContext)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The data is already saved; a launcher problem must not break the app.
            Log.e(TAG, "Widget update failed", e)
        }
    }

    private suspend fun update(context: Context) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val weekIds = manager.ids<WeekWidgetProvider>(context)
        val todayIds = manager.ids<TodayWidgetProvider>(context)
        if (weekIds.isEmpty() && todayIds.isEmpty()) {
            RefreshScheduler.cancelAlarm(context)
            return
        }
        val repository = context.appContainer.repository
        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        val weekChips = repository.getDayChips(today.weekStart, today.weekStart.plusDays(6))
        val blocks = if (repository.currentSettings().vacationMode) null else repository.getBlocksForDay(today)

        for (id in weekIds) {
            val views = responsive(manager.getAppWidgetOptions(id), SizeF(320f, 200f)) { size ->
                WeekWidgetRenderer.render(context, size, today, weekChips)
            }
            manager.updateAppWidget(id, views)
        }
        val todayChips = weekChips.filter { it.date == today }
        for (id in todayIds) {
            val views = responsive(manager.getAppWidgetOptions(id), SizeF(320f, 130f)) { size ->
                TodayWidgetRenderer.render(context, size, now, todayChips, blocks)
            }
            manager.updateAppWidget(id, views)
        }
        RefreshScheduler.scheduleNext(context, now, if (todayIds.isEmpty()) emptyList() else blocks.orEmpty())
    }

    /** One layout per size the launcher may show (orientation, foldables). */
    internal fun responsive(options: Bundle, fallback: SizeF, build: (SizeF) -> RemoteViews): RemoteViews {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            @Suppress("DEPRECATION") // the typed getter is broken on API 33
            val sizes = options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
                .orEmpty().filter { it.width > 0 && it.height > 0 }.distinct().take(4)
            if (sizes.isNotEmpty()) return RemoteViews(sizes.associateWith(build))
        }
        val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val maxWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)
        val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        val maxHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        if (minWidth <= 0 || maxWidth <= 0 || minHeight <= 0 || maxHeight <= 0) return build(fallback)
        val portrait = build(SizeF(minWidth.toFloat(), maxHeight.toFloat()))
        val landscape = build(SizeF(maxWidth.toFloat(), minHeight.toFloat()))
        return RemoteViews(landscape, portrait)
    }

    private inline fun <reified T : AppWidgetProvider> AppWidgetManager.ids(context: Context): IntArray =
        getAppWidgetIds(ComponentName(context, T::class.java))
}
