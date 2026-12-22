package de.wochenplan.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import de.wochenplan.app.appContainer
import java.time.LocalDate

/** Keeps the process alive until [block] has finished. */
private fun BroadcastReceiver.runAsync(context: Context, block: suspend () -> Unit) {
    val pending: BroadcastReceiver.PendingResult? = goAsync()
    context.appContainer.launch {
        try {
            block()
        } finally {
            pending?.finish()
        }
    }
}

abstract class PlannerWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) =
        runAsync(context) { WidgetUpdater.updateAll(context) }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        runAsync(context) { WidgetUpdater.updateAll(context) }
}

class WeekWidgetProvider : PlannerWidgetProvider()

class TodayWidgetProvider : PlannerWidgetProvider()

/** Handles chip taps on the homescreen. The chip id is part of the data Uri. */
class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_CYCLE) return
        val id = intent.data?.lastPathSegment?.toLongOrNull() ?: return
        // The repository redraws the widgets after the commit.
        runAsync(context) { context.appContainer.repository.cycleStatus(id) }
    }

    companion object {
        const val ACTION_CYCLE = "de.wochenplan.app.action.CYCLE_CHIP"
    }
}

/** Date, time or time zone changed, device booted, app updated, or the scheduled alarm fired. */
class DateChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val clockChanged = intent.action == Intent.ACTION_TIMEZONE_CHANGED || intent.action == Intent.ACTION_TIME_CHANGED
        runAsync(context) {
            context.appContainer.today.value = LocalDate.now()
            WidgetUpdater.updateAll(context) // also schedules the next alarm
            RefreshScheduler.ensureDailyWork(context, reschedule = clockChanged)
        }
    }
}
