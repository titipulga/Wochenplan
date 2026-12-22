package de.wochenplan.app

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import de.wochenplan.app.data.db.AppDatabase
import de.wochenplan.app.data.repository.PlannerRepository
import de.wochenplan.app.data.repository.SettingsRepository
import de.wochenplan.app.widget.DateChangeReceiver
import de.wochenplan.app.widget.RefreshScheduler
import de.wochenplan.app.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

class WochenplanApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // While the process lives, DATE_CHANGED arrives exactly at midnight.
        registerReceiver(DateChangeReceiver(), IntentFilter(Intent.ACTION_DATE_CHANGED))
        container.launch {
            RefreshScheduler.ensureDailyWork(this@WochenplanApp)
            WidgetUpdater.updateAll(this@WochenplanApp)
        }
    }
}

/** Manual dependency container; one instance per process. */
class AppContainer(context: Context) {
    /** Outlives screens, so a write started by a tap always completes. */
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default +
            CoroutineExceptionHandler { _, error -> Log.e("Wochenplan", "Background operation failed", error) },
    )

    val repository = PlannerRepository(
        db = AppDatabase.create(context),
        settingsRepository = SettingsRepository(context),
        onChanged = { WidgetUpdater.updateAll(context) },
    )

    /** Current date as shown in the UI; moved forward by the UI clock and by date broadcasts. */
    val today = MutableStateFlow(LocalDate.now())

    fun launch(block: suspend CoroutineScope.() -> Unit): Job = scope.launch(block = block)
}

val Context.appContainer: AppContainer get() = (applicationContext as WochenplanApp).container
