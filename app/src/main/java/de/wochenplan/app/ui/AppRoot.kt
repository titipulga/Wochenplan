package de.wochenplan.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Column
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import de.wochenplan.app.appContainer
import de.wochenplan.app.ui.screens.SettingsScreen
import de.wochenplan.app.ui.screens.TemplatesScreen
import de.wochenplan.app.ui.screens.TimetableScreen
import de.wochenplan.app.ui.screens.WeekScreen
import de.wochenplan.app.ui.theme.AppColors
import kotlinx.coroutines.delay
import java.time.LocalDateTime

@Composable
fun AppRoot(tab: AppTab, onTabSelected: (AppTab) -> Unit) {
    val container = LocalContext.current.appContainer
    val now by rememberNow()
    val today = now.toLocalDate()
    LaunchedEffect(today) { container.today.value = today }

    BackHandler(enabled = tab != AppTab.WEEK) { onTabSelected(AppTab.WEEK) }

    Scaffold(
        containerColor = AppColors.Background,
        bottomBar = { BottomBar(tab, onTabSelected) },
    ) { padding ->
        val stateHolder = rememberSaveableStateHolder()
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding(),
        ) {
            stateHolder.SaveableStateProvider(tab.name) {
                when (tab) {
                    AppTab.WEEK -> WeekScreen()
                    AppTab.TIMETABLE -> TimetableScreen(now)
                    AppTab.TEMPLATES -> TemplatesScreen()
                    AppTab.SETTINGS -> SettingsScreen()
                }
            }
        }
    }
}

@Composable
private fun BottomBar(selected: AppTab, onSelect: (AppTab) -> Unit) {
    Column(Modifier.background(AppColors.Background)) {
        HorizontalDivider(color = AppColors.Border)
        NavigationBar(containerColor = AppColors.Background, tonalElevation = 0.dp) {
            AppTab.entries.forEach { tab ->
                NavigationBarItem(
                    selected = tab == selected,
                    onClick = { onSelect(tab) },
                    icon = { Icon(painterResource(tab.icon), contentDescription = null, Modifier.size(22.dp)) },
                    label = {
                        Text(tab.title, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = AppColors.Done,
                        selectedTextColor = AppColors.Done,
                        indicatorColor = AppColors.DoneContainer,
                        unselectedIconColor = AppColors.TextMuted,
                        unselectedTextColor = AppColors.TextMuted,
                    ),
                )
            }
        }
    }
}

/** Wall clock that ticks on the minute and refreshes immediately when the app comes back. */
@Composable
private fun rememberNow() = LocalLifecycleOwner.current.let { owner ->
    produceState(LocalDateTime.now(), owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = LocalDateTime.now()
                value = now
                delay(60_000L - now.second * 1000L - now.nano / 1_000_000L)
            }
        }
    }
}
