package de.wochenplan.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.wochenplan.app.R
import de.wochenplan.app.data.db.ChipEntity
import de.wochenplan.app.data.db.WeekTaskEntity
import de.wochenplan.app.data.model.DayChip
import de.wochenplan.app.data.model.Progress
import de.wochenplan.app.ui.components.ActionRow
import de.wochenplan.app.ui.components.AppCard
import de.wochenplan.app.ui.components.AppSheet
import de.wochenplan.app.ui.components.AppTextField
import de.wochenplan.app.ui.components.ApplyTemplateSheet
import de.wochenplan.app.ui.components.ChipForm
import de.wochenplan.app.ui.components.ChipPickerSheet
import de.wochenplan.app.ui.components.ConfirmDialog
import de.wochenplan.app.ui.components.PrimaryButton
import de.wochenplan.app.ui.components.SaveTemplateSheet
import de.wochenplan.app.ui.components.SecondaryButton
import de.wochenplan.app.ui.components.StatusChip
import de.wochenplan.app.ui.components.card
import de.wochenplan.app.ui.components.label
import de.wochenplan.app.ui.theme.AppColors
import de.wochenplan.app.util.dayLong
import de.wochenplan.app.util.dayShort
import de.wochenplan.app.util.isoWeek
import de.wochenplan.app.util.monthShort
import de.wochenplan.app.util.weekRangeLabel
import java.time.LocalDate

private sealed interface WeekSheet {
    data class Picker(val date: LocalDate) : WeekSheet
    data class Note(val date: LocalDate) : WeekSheet
    data class ChipOptions(val dayChipId: Long) : WeekSheet
    data object Apply : WeekSheet
    data object SaveTemplate : WeekSheet
    data object Reset : WeekSheet
}

@Composable
fun WeekScreen(viewModel: WeekViewModel = viewModel(factory = WeekViewModel.Factory)) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var sheet by remember { mutableStateOf<WeekSheet?>(null) }
    val ui = state ?: return // first Room emission arrives within a frame or two

    val gap = if (ui.settings.compactMode) 4.dp else 6.dp
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp)
            .padding(bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        WeekSwitcher(ui.weekStart, ui.isCurrentWeek, viewModel::shiftWeek, viewModel::goToCurrentWeek)
        SummaryCard(ui.progress, { sheet = WeekSheet.Apply }, { sheet = WeekSheet.Reset })
        ui.days.forEach { day ->
            DayRow(
                day = day,
                isToday = day.date == ui.today,
                compact = ui.settings.compactMode,
                onChipClick = { viewModel.cycle(it.id) },
                onChipLongClick = { sheet = WeekSheet.ChipOptions(it.id) },
                onAdd = { sheet = WeekSheet.Picker(day.date) },
                onNote = { sheet = WeekSheet.Note(day.date) },
            )
        }
        if (ui.library.isEmpty() && ui.days.all { it.chips.isEmpty() }) {
            Text(
                "Tippe auf + bei einem Tag, um deinen ersten Baustein anzulegen. Lange auf einen Tag drücken fügt eine Notiz hinzu.",
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
        key(ui.weekStart) {
            WeekTasks(ui.tasks, viewModel::addTask, viewModel::toggleTask, viewModel::deleteTask)
        }
    }

    val close = { sheet = null }
    when (val current = sheet) {
        null -> Unit
        is WeekSheet.Picker -> ChipPickerSheet(
            title = current.date.longLabel(),
            library = ui.library,
            selectedIds = ui.days.firstOrNull { it.date == current.date }?.chips.orEmpty().map { it.chipId }.toSet(),
            onToggle = { viewModel.toggleChip(current.date, it) },
            onCreate = { label, color, counts -> viewModel.createChip(current.date, label, color, counts) },
            onDismiss = close,
        )
        is WeekSheet.Note -> NoteSheet(
            date = current.date,
            initial = ui.days.firstOrNull { it.date == current.date }?.note.orEmpty(),
            onSave = { viewModel.saveNote(current.date, it) },
            onDismiss = close,
        )
        is WeekSheet.ChipOptions -> {
            val day = ui.days.firstOrNull { day -> day.chips.any { it.id == current.dayChipId } }
            val chip = day?.chips?.firstOrNull { it.id == current.dayChipId }
            if (day != null && chip != null) {
                ChipOptionsSheet(
                    chip = chip,
                    index = day.chips.indexOf(chip),
                    count = day.chips.size,
                    onMove = { viewModel.moveChip(chip.id, it) },
                    onEdit = { label, color, counts -> viewModel.editChip(chip.chipId, label, color, counts) },
                    onRemove = { viewModel.removeChip(chip.id) },
                    onDismiss = close,
                )
            }
        }
        WeekSheet.Apply -> ApplyTemplateSheet(
            templates = ui.templates,
            baseWeek = ui.weekStart,
            preselected = null,
            onApply = viewModel::applyTemplate,
            onSaveCurrent = if (ui.days.any { it.chips.isNotEmpty() }) ({ sheet = WeekSheet.SaveTemplate }) else null,
            onDismiss = close,
        )
        WeekSheet.SaveTemplate -> SaveTemplateSheet(ui.weekStart, viewModel::saveAsTemplate, close)
        WeekSheet.Reset -> ResetSheet(ui.weekStart, viewModel::resetStatus, viewModel::clearWeek, close)
    }
}

private fun LocalDate.longLabel() = "$dayLong, $dayOfMonth. $monthShort"

@Composable
private fun WeekSwitcher(weekStart: LocalDate, isCurrent: Boolean, onShift: (Long) -> Unit, onToday: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton({ onShift(-1) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Vorherige Woche", tint = AppColors.TextSecondary)
        }
        Column(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .clickable(enabled = !isCurrent, onClickLabel = "Zur aktuellen Woche", onClick = onToday)
                .padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "KW ${weekStart.isoWeek} · ${weekRangeLabel(weekStart)}",
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!isCurrent) {
                Text("Zur aktuellen Woche", style = MaterialTheme.typography.labelSmall, color = AppColors.Link)
            }
        }
        IconButton({ onShift(1) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Nächste Woche", tint = AppColors.TextSecondary)
        }
    }
}

@Composable
private fun SummaryCard(progress: Progress, onApply: () -> Unit, onReset: () -> Unit) {
    val fraction by animateFloatAsState(progress.fraction, label = "progress")
    Row(
        Modifier.fillMaxWidth().card().padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "${progress.done} / ${progress.total} erledigt",
                style = MaterialTheme.typography.titleSmall,
                color = AppColors.TextPrimary,
            )
            Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(AppColors.Elevated)) {
                Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(CircleShape).background(AppColors.Done))
            }
        }
        IconButton(onApply) {
            Icon(painterResource(R.drawable.ic_templates), "Vorlage laden", Modifier.size(20.dp), tint = AppColors.Link)
        }
        IconButton(onReset) {
            Icon(Icons.Default.Refresh, "Woche zurücksetzen", Modifier.size(20.dp), tint = AppColors.TextSecondary)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun DayRow(
    day: DayUi,
    isToday: Boolean,
    compact: Boolean,
    onChipClick: (DayChip) -> Unit,
    onChipLongClick: (DayChip) -> Unit,
    onAdd: () -> Unit,
    onNote: () -> Unit,
) {
    val labelColor = if (isToday) AppColors.TextPrimary else AppColors.TextSecondary
    Row(
        Modifier
            .fillMaxWidth()
            .card(
                borderColor = if (isToday) AppColors.TodayBorder else AppColors.Border,
                borderWidth = if (isToday) 1.2.dp else 1.dp,
            )
            .combinedClickable(
                onClick = {},
                onClickLabel = null,
                onLongClick = onNote,
                onLongClickLabel = "Notiz bearbeiten",
            )
            .heightIn(min = if (compact) 40.dp else 52.dp)
            .padding(start = 12.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.width(if (compact) 52.dp else 40.dp), verticalAlignment = Alignment.CenterVertically) {
            if (compact) {
                Text(day.date.dayShort.uppercase(), style = MaterialTheme.typography.titleSmall, color = labelColor)
                Spacer(Modifier.width(4.dp))
                Text("${day.date.dayOfMonth}", style = MaterialTheme.typography.labelMedium, color = AppColors.TextMuted)
            } else {
                Column {
                    Text(day.date.dayShort.uppercase(), style = MaterialTheme.typography.titleSmall, color = labelColor)
                    Text("${day.date.dayOfMonth}", style = MaterialTheme.typography.labelMedium, color = AppColors.TextMuted)
                }
            }
            if (day.note != null) {
                Box(
                    Modifier
                        .padding(start = 4.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(AppColors.Link)
                        .semantics { contentDescription = "Notiz vorhanden" },
                )
            }
        }
        FlowRow(
            Modifier.weight(1f).padding(horizontal = 6.dp, vertical = if (compact) 4.dp else 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
        ) {
            day.chips.forEach { chip ->
                key(chip.id) { StatusChip(chip, compact, { onChipClick(chip) }, { onChipLongClick(chip) }) }
            }
        }
        IconButton(onAdd, Modifier.size(if (compact) 38.dp else 44.dp)) {
            Icon(Icons.Default.Add, "Baustein für ${day.date.dayLong} hinzufügen", Modifier.size(20.dp), tint = AppColors.TextSecondary)
        }
    }
}

@Composable
private fun WeekTasks(
    tasks: List<WeekTaskEntity>,
    onAdd: (String) -> Unit,
    onToggle: (Long) -> Unit,
    onDelete: (Long) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    AppCard {
        ActionRow(onClick = { expanded = !expanded }) {
            Text("Diese Woche", Modifier.padding(start = 14.dp), style = MaterialTheme.typography.titleSmall)
            Text(
                if (tasks.isEmpty()) "Termine & Fristen" else "${tasks.count { it.done }} / ${tasks.size}",
                Modifier.weight(1f).padding(start = 10.dp),
                style = MaterialTheme.typography.labelMedium,
                color = AppColors.TextMuted,
            )
            Icon(
                if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                if (expanded) "Einklappen" else "Ausklappen",
                Modifier.padding(end = 12.dp),
                tint = AppColors.TextSecondary,
            )
        }
        AnimatedVisibility(expanded) {
            Column {
                tasks.forEach { task ->
                    key(task.id) {
                        HorizontalDivider(color = AppColors.Border)
                        TaskRow(task, { onToggle(task.id) }, { onDelete(task.id) })
                    }
                }
                HorizontalDivider(color = AppColors.Border)
                QuickAdd(onAdd)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskRow(task: WeekTaskEntity, onToggle: () -> Unit, onDelete: () -> Unit) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value != SwipeToDismissBoxValue.Settled) onDelete()
            true
        },
    )
    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = { Box(Modifier.fillMaxSize().background(AppColors.Skipped.copy(alpha = 0.2f))) },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(AppColors.Surface)
                .toggleable(task.done, role = Role.Checkbox) { onToggle() }
                .heightIn(min = 44.dp)
                .padding(start = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(18.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (task.done) AppColors.Done else AppColors.Elevated),
                contentAlignment = Alignment.Center,
            ) {
                if (task.done) Icon(Icons.Default.Check, null, Modifier.size(14.dp), tint = Color.Black)
            }
            Text(
                task.title,
                Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = if (task.done) AppColors.TextMuted else AppColors.TextPrimary,
                textDecoration = if (task.done) TextDecoration.LineThrough else null,
            )
            IconButton(onDelete) {
                Icon(Icons.Default.Close, "${task.title} löschen", Modifier.size(18.dp), tint = AppColors.TextMuted)
            }
        }
    }
}

@Composable
private fun QuickAdd(onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val submit = {
        if (text.isNotBlank()) onAdd(text)
        text = ""
    }
    Row(Modifier.fillMaxWidth().padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(
            value = text,
            onValueChange = { text = it.take(80) },
            modifier = Modifier.weight(1f).heightIn(min = 44.dp).semantics { contentDescription = "Neuer Termin" },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = AppColors.TextPrimary),
            cursorBrush = SolidColor(AppColors.Link),
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            decorationBox = { field ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (text.isEmpty()) {
                        Text("Termin oder Frist, z. B. Abgabe Fr 12:00", style = MaterialTheme.typography.bodyMedium, color = AppColors.TextMuted)
                    }
                    field()
                }
            },
        )
        IconButton(submit, enabled = text.isNotBlank()) {
            Icon(
                Icons.Default.Add,
                "Termin hinzufügen",
                Modifier.size(20.dp),
                tint = if (text.isNotBlank()) AppColors.Link else AppColors.TextMuted,
            )
        }
    }
}

@Composable
private fun NoteSheet(date: LocalDate, initial: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AppSheet("Notiz · ${date.longLabel()}", onDismiss) {
        AppTextField(text, { text = it }, "Kurze Notiz", maxLength = 300, singleLine = false, minLines = 3)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (initial.isNotEmpty()) {
                SecondaryButton("Löschen", { onSave(""); onDismiss() }, Modifier.weight(1f), color = AppColors.Skipped)
            }
            PrimaryButton("Speichern", { onSave(text); onDismiss() }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ChipOptionsSheet(
    chip: DayChip,
    index: Int,
    count: Int,
    onMove: (Int) -> Unit,
    onEdit: (String, String, Boolean) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    var editing by remember { mutableStateOf(false) }
    AppSheet(if (editing) "Baustein bearbeiten" else chip.label, onDismiss) {
        if (editing) {
            Text(
                "Änderungen gelten überall, wo dieser Baustein verwendet wird.",
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.TextSecondary,
            )
            ChipForm(
                initial = ChipEntity(chip.chipId, chip.label, chip.colorHex, chip.countsTowardProgress),
                submitLabel = "Speichern",
                onSubmit = { label, color, counts -> onEdit(label, color, counts); onDismiss() },
                onCancel = { editing = false },
            )
        } else {
            Text(
                "${chip.date.longLabel()} · ${chip.status.label}",
                Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall,
                color = AppColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
            if (count > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SecondaryButton("← Nach vorne", { onMove(-1) }, Modifier.weight(1f), enabled = index > 0)
                    SecondaryButton("Nach hinten →", { onMove(1) }, Modifier.weight(1f), enabled = index < count - 1)
                }
            }
            Column {
                ActionRow(onClick = { editing = true }) {
                    Icon(Icons.Default.Edit, null, Modifier.size(20.dp), tint = AppColors.Link)
                    Text("Baustein bearbeiten", Modifier.padding(start = 14.dp), style = MaterialTheme.typography.bodyLarge)
                }
                HorizontalDivider(color = AppColors.Border)
                ActionRow(onClick = { onRemove(); onDismiss() }) {
                    Icon(Icons.Default.Delete, null, Modifier.size(20.dp), tint = AppColors.Skipped)
                    Text("Von diesem Tag entfernen", Modifier.padding(start = 14.dp), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
private fun ResetSheet(weekStart: LocalDate, onResetStatus: () -> Unit, onClear: () -> Unit, onDismiss: () -> Unit) {
    var confirmClear by remember { mutableStateOf(false) }
    AppSheet("KW ${weekStart.isoWeek} zurücksetzen", onDismiss) {
        SecondaryButton("Alle Bausteine auf offen setzen", { onResetStatus(); onDismiss() }, Modifier.fillMaxWidth())
        SecondaryButton("Alle Bausteine entfernen", { confirmClear = true }, Modifier.fillMaxWidth(), color = AppColors.Skipped)
        Text(
            "Notizen und Termine dieser Woche bleiben erhalten.",
            Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodySmall,
            color = AppColors.TextMuted,
            textAlign = TextAlign.Center,
        )
    }
    if (confirmClear) {
        ConfirmDialog(
            title = "Woche leeren?",
            text = "Alle Bausteine und ihr Status in KW ${weekStart.isoWeek} werden entfernt.",
            confirmLabel = "Entfernen",
            onConfirm = { onClear(); onDismiss() },
            onDismiss = { confirmClear = false },
        )
    }
}
