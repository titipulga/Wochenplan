package de.wochenplan.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.widget.Toast
import kotlin.reflect.KClass

/** Asks the launcher to place a widget, or explains the manual way if it cannot. */
fun requestPinWidget(context: Context, provider: KClass<out AppWidgetProvider>) {
    val manager = AppWidgetManager.getInstance(context)
    val requested = manager != null && manager.isRequestPinAppWidgetSupported && runCatching {
        manager.requestPinAppWidget(ComponentName(context, provider.java), null, null)
    }.getOrDefault(false)
    if (!requested) {
        Toast.makeText(
            context,
            "Dein Launcher unterstützt das nicht. Halte den Startbildschirm gedrückt und wähle Widgets → Wochenplan.",
            Toast.LENGTH_LONG,
        ).show()
    }
}
