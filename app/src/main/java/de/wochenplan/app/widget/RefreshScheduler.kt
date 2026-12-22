package de.wochenplan.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import de.wochenplan.app.data.db.TimetableBlockEntity
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Two independent refresh paths: an alarm at 00:01 (and whenever a block of today starts or ends),
 * plus a daily WorkManager job that also re-arms the alarm if the system dropped it.
 */
object RefreshScheduler {
    private const val ACTION_REFRESH = "de.wochenplan.app.action.REFRESH_WIDGETS"
    private const val WORK_NAME = "daily_widget_refresh"

    internal fun nextRefresh(now: LocalDateTime, blocks: List<TimetableBlockEntity>): LocalDateTime {
        val midnight = nextMidnightRefresh(now)
        val startOfDay = now.toLocalDate().atStartOfDay()
        return blocks.flatMap { listOf(it.startMinute, it.endMinute) }
            .map { startOfDay.plusMinutes(it.toLong()) }
            .filter { it.isAfter(now) }
            .plus(midnight)
            .min()
    }

    private fun nextMidnightRefresh(now: LocalDateTime): LocalDateTime =
        now.toLocalDate().plusDays(1).atTime(LocalTime.of(0, 1))

    /**
     * Inexact but allowed in Doze, and needs no exact-alarm permission. RTC does not wake a sleeping
     * device; it is delivered as soon as the device wakes, i.e. before anyone looks at the widget.
     */
    fun scheduleNext(context: Context, now: LocalDateTime, blocks: List<TimetableBlockEntity>) {
        val at = nextRefresh(now, blocks).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        context.getSystemService(AlarmManager::class.java)
            .setAndAllowWhileIdle(AlarmManager.RTC, at, alarmIntent(context))
    }

    fun cancelAlarm(context: Context) =
        context.getSystemService(AlarmManager::class.java).cancel(alarmIntent(context))

    fun ensureDailyWork(context: Context, reschedule: Boolean = false) {
        val now = LocalDateTime.now()
        val request = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(Duration.ofDays(1))
            .setInitialDelay(Duration.between(now, nextMidnightRefresh(now)))
            .build()
        val policy = if (reschedule) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP
        try {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, policy, request)
        } catch (e: IllegalStateException) {
            Log.w("RefreshScheduler", "WorkManager unavailable, relying on the alarm", e)
        }
    }

    private fun alarmIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, DateChangeReceiver::class.java).setAction(ACTION_REFRESH),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}

class WidgetRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        WidgetUpdater.updateAll(applicationContext)
        return Result.success()
    }
}
