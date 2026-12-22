package de.wochenplan.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.wochenplan.app.ui.AppRoot
import de.wochenplan.app.ui.AppTab
import de.wochenplan.app.ui.theme.WochenplanTheme

class MainActivity : ComponentActivity() {
    private var tab by mutableStateOf(AppTab.WEEK)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val restored = savedInstanceState?.getString(KEY_TAB)
        tab = AppTab.entries.firstOrNull { it.name == restored } ?: intent.requestedTab() ?: AppTab.WEEK
        setContent {
            WochenplanTheme {
                AppRoot(tab = tab, onTabSelected = { tab = it })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.requestedTab()?.let { tab = it }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_TAB, tab.name)
    }

    private fun Intent.requestedTab(): AppTab? =
        data?.takeIf { it.scheme == "wochenplan" && it.host == "tab" }
            ?.lastPathSegment?.let { name -> AppTab.entries.firstOrNull { it.name == name } }

    private companion object {
        const val KEY_TAB = "tab"
    }
}
