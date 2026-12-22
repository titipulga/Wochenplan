package de.wochenplan.app.ui

import androidx.annotation.DrawableRes
import de.wochenplan.app.R

/** Bottom navigation destinations; names are also used in the widgets' deep links. */
enum class AppTab(val title: String, @DrawableRes val icon: Int) {
    WEEK("Wochenplan", R.drawable.ic_week),
    TIMETABLE("Stundenplan", R.drawable.ic_timetable),
    TEMPLATES("Vorlagen", R.drawable.ic_templates),
    SETTINGS("Einstellungen", R.drawable.ic_settings),
}
