package de.wochenplan.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.wochenplan.app.data.db.ChipEntity
import de.wochenplan.app.data.model.TemplateSlot
import de.wochenplan.app.data.model.WeekTemplate
import de.wochenplan.app.ui.components.AppCard
import de.wochenplan.app.ui.components.AppSheet
import de.wochenplan.app.ui.components.AppTextField
import de.wochenplan.app.ui.components.ApplyTemplateSheet
import de.wochenplan.app.ui.components.ChipForm
import de.wochenplan.app.ui.components.ChipPickerSheet
import de.wochenplan.app.ui.components.ConfirmDialog
import de.wochenplan.app.ui.components.EmptyState
import de.wochenplan.app.ui.components.LinkButton
import de.wochenplan.app.ui.components.MiniChip
import de.wochenplan.app.ui.components.PrimaryButton
import de.wochenplan.app.ui.components.SaveTemplateSheet
import de.wochenplan.app.ui.components.ScreenTitle
import de.wochenplan.app.ui.components.SecondaryButton
import de.wochenplan.app.ui.components.SectionLabel
import de.wochenplan.app.ui.components.chipCount
import de.wochenplan.app.ui.theme.AppColors
import de.wochenplan.app.ui.theme.parseHexColor
import de.wochenplan.app.util.DAY_LONG
import de.wochenplan.app.util.DAY_SHORT
import de.wochenplan.app.util.isoWeek

private sealed interface TemplatesSheet {
    data class EditChip(val chip: ChipEntity?) : TemplatesSheet
    data class DeleteChip(val chip: ChipEntity) : TemplatesSheet
    data class Apply(val template: WeekTemplate) : TemplatesSheet
    data class DeleteTemplate(val template: WeekTemplate) : TemplatesSheet
    data object SaveWeek : TemplatesSheet
}

/** Template being edited; null template = new one. */
private data class EditorTarget(val template: WeekTemplate?)

@Composable
fun TemplatesScreen(viewModel: TemplatesViewModel = viewModel(factory = TemplatesViewModel.Factory)) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var sheet by remember { mutableStateOf<TemplatesSheet?>(null) }
    var editor by remember { mutableStateOf<EditorTarget?>(null) }
    val ui = state ?: return

    editor?.let { target ->
        TemplateEditor(
            template = target.template,
            library = ui.library,
            onCreateChip = { label, color, counts, onSaved -> viewModel.saveChip(null, label, color, counts, onSaved) },
            onSave = { name, slots -> viewModel.saveTemplate(target.template?.id, name, slots) },
            onClose = { editor = null },
        )
        return
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp).padding(bottom = 20.dp),
    ) {
        ScreenTitle("Vorlagen")
        SectionLabel("Baustein-Bibliothek")
        AppCard {
            if (ui.library.isEmpty()) {
                EmptyState(
                    "Noch keine Bausteine",
                    "Lege wiederverwendbare Bausteine an, z. B. für Fächer, Training oder Schichten, und verteile sie auf deine Woche.",
                )
            }
            ui.library.forEach { chip ->
                LibraryRow(chip, { sheet = TemplatesSheet.EditChip(chip) }, { sheet = TemplatesSheet.DeleteChip(chip) })
                HorizontalDivider(color = AppColors.Border)
            }
            LinkButton("+ Neuer Baustein", { sheet = TemplatesSheet.EditChip(null) }, Modifier.fillMaxWidth())
        }

        SectionLabel("Wochen-Vorlagen", Modifier.padding(top = 8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (ui.templates.isEmpty()) {
                AppCard {
                    EmptyState(
                        "Noch keine Vorlagen",
                        "Speichere deine geplante Woche oder baue eine Vorlage direkt, z. B. für Semester, Ferien oder Prüfungsphase.",
                    )
                }
            }
            ui.templates.forEach { template ->
                TemplateCard(
                    template,
                    onApply = { sheet = TemplatesSheet.Apply(template) },
                    onEdit = { editor = EditorTarget(template) },
                    onDelete = { sheet = TemplatesSheet.DeleteTemplate(template) },
                )
            }
            SecondaryButton(
                "Aktuelle Woche speichern (KW ${ui.currentWeek.isoWeek})",
                { sheet = TemplatesSheet.SaveWeek },
                Modifier.fillMaxWidth(),
            )
            SecondaryButton("+ Neue Vorlage", { editor = EditorTarget(null) }, Modifier.fillMaxWidth(), color = AppColors.Link)
        }
    }

    val close = { sheet = null }
    when (val current = sheet) {
        null -> Unit
        is TemplatesSheet.EditChip -> AppSheet(if (current.chip == null) "Neuer Baustein" else "Baustein bearbeiten", close) {
            ChipForm(
                initial = current.chip,
                submitLabel = "Speichern",
                onSubmit = { label, color, counts ->
                    viewModel.saveChip(current.chip?.id, label, color, counts)
                    close()
                },
            )
        }
        is TemplatesSheet.DeleteChip -> ConfirmDialog(
            title = "Baustein löschen?",
            text = "„${current.chip.label}“ verschwindet aus Bibliothek und Vorlagen. Bereits geplante Tage bleiben erhalten.",
            confirmLabel = "Löschen",
            onConfirm = { viewModel.deleteChip(current.chip.id) },
            onDismiss = close,
        )
        is TemplatesSheet.Apply -> ApplyTemplateSheet(
            templates = ui.templates,
            baseWeek = ui.currentWeek,
            preselected = current.template.id,
            onApply = viewModel::apply,
            onSaveCurrent = null,
            onDismiss = close,
        )
        is TemplatesSheet.DeleteTemplate -> ConfirmDialog(
            title = "Vorlage löschen?",
            text = "„${current.template.name}“ wird gelöscht. Bereits geplante Wochen bleiben erhalten.",
            confirmLabel = "Löschen",
            onConfirm = { viewModel.deleteTemplate(current.template.id) },
            onDismiss = close,
        )
        TemplatesSheet.SaveWeek -> SaveTemplateSheet(ui.currentWeek, viewModel::saveCurrentWeek, close)
    }
}

@Composable
private fun LibraryRow(chip: ChipEntity, onEdit: () -> Unit, onDelete: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(parseHexColor(chip.colorHex)))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(chip.label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!chip.countsTowardProgress) {
                Text("Zählt nicht als Aufgabe", style = MaterialTheme.typography.bodySmall, color = AppColors.TextMuted)
            }
        }
        IconButton(onEdit) {
            Icon(Icons.Default.Edit, "${chip.label} bearbeiten", Modifier.size(18.dp), tint = AppColors.TextSecondary)
        }
        IconButton(onDelete) {
            Icon(Icons.Default.Delete, "${chip.label} löschen", Modifier.size(18.dp), tint = AppColors.TextMuted)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemplateCard(template: WeekTemplate, onApply: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    AppCard {
        Row(Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(template.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(chipCount(template.items.size), style = MaterialTheme.typography.bodySmall, color = AppColors.TextSecondary)
            }
            IconButton(onEdit) {
                Icon(Icons.Default.Edit, "${template.name} bearbeiten", Modifier.size(18.dp), tint = AppColors.TextSecondary)
            }
            IconButton(onDelete) {
                Icon(Icons.Default.Delete, "${template.name} löschen", Modifier.size(18.dp), tint = AppColors.TextMuted)
            }
        }
        Column(Modifier.padding(horizontal = 14.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            template.items.groupBy { it.dayOfWeek }.forEach { (day, items) ->
                Row {
                    Text(
                        DAY_SHORT[day - 1],
                        Modifier.width(28.dp).padding(top = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = AppColors.TextMuted,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) { items.forEach { MiniChip(it.label, it.colorHex) } }
                }
            }
        }
        LinkButton("Vorlage laden", onApply, Modifier.fillMaxWidth())
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemplateEditor(
    template: WeekTemplate?,
    library: List<ChipEntity>,
    onCreateChip: (String, String, Boolean, (Long) -> Unit) -> Unit,
    onSave: (String, List<TemplateSlot>) -> Unit,
    onClose: () -> Unit,
) {
    var name by remember { mutableStateOf(template?.name.orEmpty()) }
    var slots by remember { mutableStateOf(template?.items.orEmpty().map { TemplateSlot(it.dayOfWeek, it.chipId) }) }
    var pickerDay by remember { mutableStateOf<Int?>(null) }
    val chips = library.associateBy { it.id }
    BackHandler(onBack = onClose)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp).padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ScreenTitle(if (template == null) "Neue Vorlage" else "Vorlage bearbeiten")
        AppTextField(name, { name = it }, "Name der Vorlage", Modifier.padding(bottom = 6.dp), maxLength = 40)
        (1..7).forEach { day ->
            AppCard {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(start = 12.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        DAY_SHORT[day - 1].uppercase(),
                        Modifier.width(34.dp),
                        style = MaterialTheme.typography.titleSmall,
                        color = AppColors.TextSecondary,
                    )
                    FlowRow(
                        Modifier.weight(1f).padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        slots.filter { it.dayOfWeek == day }.mapNotNull { chips[it.chipId] }.forEach { MiniChip(it.label, it.colorHex) }
                    }
                    IconButton({ pickerDay = day }) {
                        Icon(
                            Icons.Default.Add,
                            "Bausteine für ${DAY_LONG[day - 1]} wählen",
                            Modifier.size(20.dp),
                            tint = AppColors.TextSecondary,
                        )
                    }
                }
            }
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Abbrechen", onClose, Modifier.weight(1f))
            PrimaryButton(
                "Speichern",
                { onSave(name, slots.filter { it.chipId in chips }); onClose() },
                Modifier.weight(1f),
                enabled = name.isNotBlank(),
            )
        }
    }

    pickerDay?.let { day ->
        ChipPickerSheet(
            title = DAY_LONG[day - 1],
            library = library,
            selectedIds = slots.filter { it.dayOfWeek == day }.map { it.chipId }.toSet(),
            onToggle = { id ->
                val slot = TemplateSlot(day, id)
                slots = if (slot in slots) slots - slot else slots + slot
            },
            onCreate = { label, color, counts -> onCreateChip(label, color, counts) { slots = slots + TemplateSlot(day, it) } },
            onDismiss = { pickerDay = null },
        )
    }
}
