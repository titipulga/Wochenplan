package de.wochenplan.app.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.wochenplan.app.BuildConfig
import de.wochenplan.app.R
import de.wochenplan.app.data.model.AppSettings
import de.wochenplan.app.ui.components.ActionRow
import de.wochenplan.app.ui.components.AppCard
import de.wochenplan.app.ui.components.AppSheet
import de.wochenplan.app.ui.components.ConfirmDialog
import de.wochenplan.app.ui.components.PrimaryButton
import de.wochenplan.app.ui.components.ScreenTitle
import de.wochenplan.app.ui.components.SecondaryButton
import de.wochenplan.app.ui.components.SectionLabel
import de.wochenplan.app.ui.components.SwitchRow
import de.wochenplan.app.ui.components.TimeField
import de.wochenplan.app.ui.theme.AppColors
import de.wochenplan.app.util.formatMinute
import de.wochenplan.app.widget.TodayWidgetProvider
import de.wochenplan.app.widget.WeekWidgetProvider
import de.wochenplan.app.widget.requestPinWidget
import java.time.LocalDate

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)) {
    val context = LocalContext.current
    val loaded by viewModel.settings.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var editRange by remember { mutableStateOf(false) }
    var confirmImport by remember { mutableStateOf(false) }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.export(context.contentResolver, uri)
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.import(context.contentResolver, uri)
    }
    LaunchedEffect(message) {
        message?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            viewModel.message.value = null
        }
    }
    val settings = loaded ?: return

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp).padding(bottom = 20.dp),
    ) {
        ScreenTitle("Einstellungen")

        SectionLabel("Modus & Anzeige")
        AppCard {
            val row = Modifier.padding(horizontal = 14.dp)
            SwitchRow(
                "Ferien-Modus",
                settings.vacationMode,
                { on -> viewModel.update { it.copy(vacationMode = on) } },
                row,
                "Blendet den Stundenplan im Heute-Widget aus. Es wird nichts gelöscht.",
            )
            HorizontalDivider(color = AppColors.Border)
            SwitchRow(
                "Wochenende im Stundenplan anzeigen",
                settings.showWeekend,
                { on -> viewModel.update { it.copy(showWeekend = on) } },
                row,
                if (settings.showWeekend) "Mo–So" else "Mo–Fr",
            )
            HorizontalDivider(color = AppColors.Border)
            ActionRow(onClick = { editRange = true }) {
                Text("Stundenplan-Zeitraum", Modifier.weight(1f).padding(start = 14.dp), style = MaterialTheme.typography.bodyMedium)
                Text(
                    "${formatMinute(settings.gridStartMinute)} – ${formatMinute(settings.gridEndMinute)}",
                    Modifier.padding(end = 14.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = AppColors.Link,
                )
            }
            HorizontalDivider(color = AppColors.Border)
            SwitchRow(
                "Kompakt-Modus",
                settings.compactMode,
                { on -> viewModel.update { it.copy(compactMode = on) } },
                row,
                "Niedrigere Zeilen, damit die ganze Woche auf den Bildschirm passt.",
            )
        }

        SectionLabel("Homescreen-Widgets", Modifier.padding(top = 8.dp))
        AppCard {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Bausteine lassen sich direkt auf dem Startbildschirm abhaken.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.TextSecondary,
                )
                SecondaryButton(
                    "Wochenkarte-Widget hinzufügen",
                    { requestPinWidget(context, WeekWidgetProvider::class) },
                    Modifier.fillMaxWidth(),
                    painterResource(R.drawable.ic_week),
                )
                SecondaryButton(
                    "Heute-Widget hinzufügen",
                    { requestPinWidget(context, TodayWidgetProvider::class) },
                    Modifier.fillMaxWidth(),
                    painterResource(R.drawable.ic_clock),
                )
            }
        }

        SectionLabel("Daten & Backup", Modifier.padding(top = 8.dp))
        AppCard {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Alle Daten liegen nur auf diesem Gerät. Ein Backup enthält Bausteine, Wochen, Notizen, Vorlagen, Stundenplan und Einstellungen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.TextSecondary,
                )
                SecondaryButton(
                    "JSON-Backup exportieren",
                    { exporter.launch("wochenplan-backup-${LocalDate.now()}.json") },
                    Modifier.fillMaxWidth(),
                    painterResource(R.drawable.ic_export),
                )
                SecondaryButton(
                    "Backup wiederherstellen",
                    { confirmImport = true },
                    Modifier.fillMaxWidth(),
                    painterResource(R.drawable.ic_import),
                )
            }
        }
        Text(
            "Wochenplan ${BuildConfig.VERSION_NAME}",
            Modifier.fillMaxWidth().padding(top = 18.dp),
            style = MaterialTheme.typography.bodySmall,
            color = AppColors.TextMuted,
            textAlign = TextAlign.Center,
        )
    }

    if (editRange) {
        RangeSheet(settings, { from, to -> viewModel.update { it.copy(gridStartMinute = from, gridEndMinute = to) } }) { editRange = false }
    }
    if (confirmImport) {
        ConfirmDialog(
            title = "Backup wiederherstellen?",
            text = "Alle aktuellen Daten werden durch den Inhalt des Backups ersetzt.",
            confirmLabel = "Datei wählen",
            // Many file managers report .json as text/plain or octet-stream.
            onConfirm = { importer.launch(arrayOf("application/json", "text/*", "application/octet-stream")) },
            onDismiss = { confirmImport = false },
        )
    }
}

@Composable
private fun RangeSheet(settings: AppSettings, onSave: (Int, Int) -> Unit, onDismiss: () -> Unit) {
    var start by remember { mutableStateOf<Int?>(settings.gridStartMinute) }
    var end by remember { mutableStateOf<Int?>(settings.gridEndMinute) }
    val from = start
    val to = end
    val valid = from != null && to != null && to - from >= 60
    AppSheet("Stundenplan-Zeitraum", onDismiss) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            TimeField("Beginn", settings.gridStartMinute, { start = it }, Modifier.weight(1f))
            TimeField("Ende", settings.gridEndMinute, { end = it }, Modifier.weight(1f))
        }
        Text(
            if (valid) "Blöcke außerhalb des Zeitraums erweitern das Raster automatisch." else "Der Zeitraum muss mindestens eine Stunde umfassen.",
            style = MaterialTheme.typography.bodySmall,
            color = if (valid) AppColors.TextMuted else AppColors.Skipped,
        )
        PrimaryButton(
            "Speichern",
            { if (from != null && to != null) onSave(from, to); onDismiss() },
            Modifier.fillMaxWidth(),
            enabled = valid,
        )
    }
}
