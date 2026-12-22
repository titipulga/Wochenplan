package de.wochenplan.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.wochenplan.app.R
import de.wochenplan.app.data.db.TimetableBlockEntity
import de.wochenplan.app.data.model.ChipPalette
import de.wochenplan.app.ui.components.AppSheet
import de.wochenplan.app.ui.components.AppTextField
import de.wochenplan.app.ui.components.ColorPicker
import de.wochenplan.app.ui.components.ConfirmDialog
import de.wochenplan.app.ui.components.EmptyState
import de.wochenplan.app.ui.components.PrimaryButton
import de.wochenplan.app.ui.components.ScreenTitle
import de.wochenplan.app.ui.components.SecondaryButton
import de.wochenplan.app.ui.components.SelectPill
import de.wochenplan.app.ui.components.TimeField
import de.wochenplan.app.ui.components.card
import de.wochenplan.app.ui.theme.AppColors
import de.wochenplan.app.ui.theme.parseHexColor
import de.wochenplan.app.util.DAY_LONG
import de.wochenplan.app.util.DAY_SHORT
import de.wochenplan.app.util.PlacedBlock
import de.wochenplan.app.util.formatMinute
import de.wochenplan.app.util.placeBlocks
import de.wochenplan.app.util.weekStart
import java.time.LocalDateTime

private val AXIS_WIDTH = 40.dp
private val GRID_PADDING = 8.dp
private val MIN_DP_PER_MINUTE = 1.05.dp

/** Block being edited; id 0 = new. */
private data class BlockDraft(val block: TimetableBlockEntity) {
    val isNew get() = block.id == 0L
}

private fun newDraft(day: Int, start: Int): BlockDraft {
    val end = (start + 90).coerceAtMost(23 * 60 + 59)
    return BlockDraft(TimetableBlockEntity(0, day, start.coerceAtMost(end - 1), end, "", colorHex = ChipPalette.default))
}

@Composable
fun TimetableScreen(now: LocalDateTime, viewModel: TimetableViewModel = viewModel(factory = TimetableViewModel.Factory)) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var draft by remember { mutableStateOf<BlockDraft?>(null) }
    val ui = state ?: return
    val settings = ui.settings
    val dayCount = if (settings.showWeekend) 7 else 5
    val visible = ui.blocks.filter { it.dayOfWeek <= dayCount }
    val hiddenWeekend = ui.blocks.size - visible.size
    // Never hide a block: the grid grows if one lies outside the configured range.
    val start = minOf(settings.gridStartMinute, visible.minOfOrNull { it.startMinute } ?: Int.MAX_VALUE)
    val end = maxOf(settings.gridEndMinute, visible.maxOfOrNull { it.endMinute } ?: 0)
    val today = now.dayOfWeek.value

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
            ScreenTitle("Stundenplan")
            VacationPill(settings.vacationMode, viewModel::setVacation)
            if (hiddenWeekend > 0) {
                Text(
                    "$hiddenWeekend am Wochenende ausgeblendet (siehe Einstellungen)",
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.TextMuted,
                    textAlign = TextAlign.Center,
                )
            }
            DayHeader(now, dayCount)
            TimetableGrid(
                blocks = visible,
                dayCount = dayCount,
                start = start,
                end = end,
                nowMinute = now.hour * 60 + now.minute,
                today = today,
                dimmed = settings.vacationMode,
                onSlotClick = { day, minute -> draft = newDraft(day, minute) },
                onBlockClick = { draft = BlockDraft(it) },
                modifier = Modifier.weight(1f),
            )
        }
        if (ui.blocks.isEmpty()) {
            Box(Modifier.align(Alignment.Center).padding(start = 50.dp, end = 20.dp).card()) {
                EmptyState(
                    "Noch kein Stundenplan",
                    "Tippe auf + oder direkt auf eine freie Stelle im Raster. Zeiten sind auf die Minute genau.",
                )
            }
        }
        FloatingActionButton(
            onClick = { draft = newDraft(today.coerceAtMost(dayCount), start) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            containerColor = AppColors.Done,
            contentColor = Color.Black,
        ) { Icon(Icons.Default.Add, "Block hinzufügen") }
    }

    draft?.let { current ->
        BlockSheet(
            draft = current,
            onSave = viewModel::save,
            onDelete = { viewModel.delete(current.block.id) },
            onDismiss = { draft = null },
        )
    }
}

@Composable
private fun VacationPill(active: Boolean, onChange: (Boolean) -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    val color = if (active) AppColors.TextPrimary else AppColors.TextSecondary
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (active) AppColors.Elevated else AppColors.Surface)
            .border(1.dp, AppColors.Border, shape)
            .toggleable(active, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 40.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            painterResource(R.drawable.ic_vacation),
            null,
            Modifier.size(18.dp),
            tint = if (active) AppColors.Link else AppColors.TextMuted,
        )
        Text(
            if (active) "Ferien-Modus aktiv – im Widget ausgeblendet" else "Ferien-Modus",
            Modifier.weight(1f),
            style = MaterialTheme.typography.labelMedium,
            color = color,
        )
        Text(if (active) "An" else "Aus", style = MaterialTheme.typography.labelMedium, color = if (active) AppColors.Link else AppColors.TextMuted)
    }
}

@Composable
private fun DayHeader(now: LocalDateTime, dayCount: Int) {
    val monday = now.toLocalDate().weekStart
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp)) {
        Spacer(Modifier.width(AXIS_WIDTH))
        repeat(dayCount) { index ->
            val date = monday.plusDays(index.toLong())
            val isToday = date == now.toLocalDate()
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    DAY_SHORT[index],
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isToday) AppColors.TextPrimary else AppColors.TextSecondary,
                )
                Text(
                    "${date.dayOfMonth}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isToday) AppColors.Done else AppColors.TextMuted,
                )
            }
        }
    }
}

@Composable
private fun TimetableGrid(
    blocks: List<TimetableBlockEntity>,
    dayCount: Int,
    start: Int,
    end: Int,
    nowMinute: Int,
    today: Int,
    dimmed: Boolean,
    onSlotClick: (day: Int, minute: Int) -> Unit,
    onBlockClick: (TimetableBlockEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val total = end - start
        val perMinute = maxOf((maxHeight - GRID_PADDING * 2) / total, MIN_DP_PER_MINUTE)
        val columnWidth = (maxWidth - AXIS_WIDTH) / dayCount
        val labelStep = if (perMinute * 15 >= 24.dp) 15 else 30
        val firstLine = (start + 14) / 15 * 15
        fun y(minute: Int): Dp = GRID_PADDING + perMinute * (minute - start)

        Box(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                // Room below the grid, so the button never covers the last block.
                .padding(bottom = 76.dp)
                .height(perMinute * total + GRID_PADDING * 2)
                .drawBehind {
                    val left = AXIS_WIDTH.toPx()
                    for (minute in firstLine..end step 15) {
                        val alpha = when {
                            minute % 60 == 0 -> 1f
                            minute % 30 == 0 -> 0.65f
                            else -> 0.32f
                        }
                        val lineY = y(minute).toPx()
                        drawLine(AppColors.Border.copy(alpha = alpha), Offset(left, lineY), Offset(size.width, lineY), 1.dp.toPx())
                    }
                    for (column in 0..dayCount) {
                        val x = left + columnWidth.toPx() * column
                        drawLine(AppColors.Border.copy(alpha = 0.5f), Offset(x, y(start).toPx()), Offset(x, y(end).toPx()), 1.dp.toPx())
                    }
                },
        ) {
            val regularLabels = (firstLine..end step 15).filter { it % labelStep == 0 }
            // The end of the grid (e.g. 19:15) gets a label too, if there is room for it.
            val endLabel = listOf(end).filter { perMinute * (end - (regularLabels.lastOrNull() ?: start)) >= 13.dp }
            for (minute in regularLabels + endLabel) {
                Text(
                    formatMinute(minute),
                    Modifier.offset(y = y(minute) - 7.dp).width(AXIS_WIDTH - 6.dp),
                    style = gridText(10, if (minute % 60 == 0) FontWeight.SemiBold else FontWeight.Normal),
                    color = if (minute % 60 == 0) AppColors.TextSecondary else AppColors.TextMuted,
                    textAlign = TextAlign.End,
                )
            }
            repeat(dayCount) { index ->
                val day = index + 1
                val currentClick by rememberUpdatedState(onSlotClick)
                Box(
                    Modifier
                        .offset(x = AXIS_WIDTH + columnWidth * index)
                        .width(columnWidth)
                        .fillMaxHeight()
                        .pointerInput(start, end, perMinute) {
                            detectTapGestures { tap ->
                                val minute = start + ((tap.y.toDp() - GRID_PADDING) / perMinute).toInt()
                                // Only the suggestion for the form; the time stays freely editable.
                                currentClick(day, (minute / 15 * 15).coerceIn(start, end - 15))
                            }
                        },
                )
                val placed = remember(blocks) { placeBlocks(blocks.filter { it.dayOfWeek == day }) }
                placed.forEach { item ->
                    val laneWidth = (columnWidth - 2.dp) / item.laneCount
                    BlockCard(
                        placed = item,
                        width = laneWidth - 1.dp,
                        height = perMinute * (item.block.endMinute - item.block.startMinute),
                        dimmed = dimmed,
                        onClick = { onBlockClick(item.block) },
                        modifier = Modifier.offset(
                            x = AXIS_WIDTH + columnWidth * index + 1.5.dp + laneWidth * item.lane,
                            y = y(item.block.startMinute),
                        ),
                    )
                }
            }
            if (today <= dayCount && nowMinute in start..end) {
                NowLine(Modifier.offset(x = AXIS_WIDTH + columnWidth * (today - 1), y = y(nowMinute) - 6.dp).width(columnWidth))
            }
        }
    }
}

private fun gridText(size: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontSize = size.sp, lineHeight = (size + 2).sp, fontWeight = weight, fontFeatureSettings = "tnum")

@Composable
private fun BlockCard(
    placed: PlacedBlock,
    width: Dp,
    height: Dp,
    dimmed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val block = placed.block
    val accent = parseHexColor(block.colorHex)
    val shape = RoundedCornerShape(7.dp)
    val range = "${formatMinute(block.startMinute)}–${formatMinute(block.endMinute)}"
    Row(
        modifier
            .size(width, height)
            .alpha(if (dimmed) 0.5f else 1f)
            .clip(shape)
            .background(accent.copy(alpha = 0.16f).compositeOver(AppColors.Surface))
            .border(1.dp, accent.copy(alpha = 0.3f), shape)
            .clickable(onClickLabel = "Bearbeiten", role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "${DAY_LONG[block.dayOfWeek - 1]}, $range"
            },
    ) {
        Box(Modifier.width(3.dp).fillMaxHeight().background(accent))
        Column(Modifier.padding(horizontal = if (width < 40.dp) 2.dp else 4.dp, vertical = if (height < 34.dp) 1.dp else 3.dp)) {
            if (height >= 26.dp) {
                // Narrow columns (weekend view, overlaps) get the range on two lines if the height allows.
                val time = when {
                    width >= 54.dp -> range
                    height >= 48.dp -> range.replace("–", "–\n")
                    else -> formatMinute(block.startMinute)
                }
                Text(
                    time,
                    style = gridText(if (width < 40.dp) 7 else 8).copy(letterSpacing = (-0.2).sp),
                    color = AppColors.TextSecondary,
                    maxLines = 2,
                    softWrap = false,
                )
            }
            Text(
                block.title,
                Modifier.weight(1f, fill = false),
                style = gridText(if (height < 20.dp || width < 50.dp) 9 else 11, FontWeight.Bold)
                    .copy(hyphens = Hyphens.Auto, lineBreak = LineBreak.Paragraph, localeList = LocaleList("de")),
                color = AppColors.TextPrimary,
                overflow = TextOverflow.Ellipsis,
            )
            if (block.room.isNotBlank() && height >= 42.dp) {
                Text(block.room, style = gridText(9), color = AppColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (block.type.isNotBlank() && height >= 58.dp) {
                Text(
                    block.type,
                    Modifier
                        .padding(top = 2.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(accent.copy(alpha = 0.22f))
                        .padding(horizontal = 4.dp),
                    style = gridText(8, FontWeight.SemiBold),
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 12dp tall, with the line exactly in the middle. */
@Composable
private fun NowLine(modifier: Modifier) {
    Box(
        modifier.height(12.dp).drawBehind {
            val y = size.height / 2
            val from = Offset(0f, y)
            val to = Offset(size.width, y)
            drawLine(AppColors.Done.copy(alpha = 0.10f), from, to, 10.dp.toPx())
            drawLine(AppColors.Done.copy(alpha = 0.25f), from, to, 5.dp.toPx())
            drawLine(AppColors.Done, from, to, 1.5.dp.toPx())
            drawCircle(AppColors.Done, 3.dp.toPx(), from)
        },
    )
}

private val TYPE_SUGGESTIONS = listOf("VL", "Übung", "HÜ", "Tutorium", "Labor")

@Composable
private fun BlockSheet(
    draft: BlockDraft,
    onSave: (TimetableBlockEntity) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val initial = draft.block
    var title by remember { mutableStateOf(initial.title) }
    var day by remember { mutableStateOf(initial.dayOfWeek) }
    var start by remember { mutableStateOf<Int?>(initial.startMinute) }
    var end by remember { mutableStateOf<Int?>(initial.endMinute) }
    var room by remember { mutableStateOf(initial.room) }
    var type by remember { mutableStateOf(initial.type) }
    var color by remember { mutableStateOf(initial.colorHex) }
    var confirmDelete by remember { mutableStateOf(false) }

    val from = start
    val to = end
    val timeError = when {
        from == null || to == null -> "Uhrzeit als HH:MM eingeben, z. B. 08:55."
        from >= to -> "Das Ende muss nach dem Beginn liegen."
        else -> null
    }

    AppSheet(if (draft.isNew) "Neuer Block" else "Block bearbeiten", onDismiss) {
        AppTextField(title, { title = it }, "Titel / Fach")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            DAY_SHORT.forEachIndexed { index, name ->
                SelectPill(name, day == index + 1, { day = index + 1 }, Modifier.weight(1f))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TimeField("Beginn", initial.startMinute, { start = it }, Modifier.weight(1f))
                TimeField("Ende", initial.endMinute, { end = it }, Modifier.weight(1f))
            }
            if (timeError != null) {
                Text(timeError, style = MaterialTheme.typography.bodySmall, color = AppColors.Skipped)
            }
        }
        AppTextField(room, { room = it }, "Raum (optional)", maxLength = 30)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTextField(type, { type = it }, "Art (optional)", maxLength = 16)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TYPE_SUGGESTIONS.forEach { option ->
                    SelectPill(option, type == option, { type = if (type == option) "" else option }, Modifier.weight(option.length + 3f))
                }
            }
        }
        ColorPicker(color, { color = it })
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!draft.isNew) {
                SecondaryButton("Löschen", { confirmDelete = true }, Modifier.weight(1f), color = AppColors.Skipped)
            }
            PrimaryButton(
                "Speichern",
                {
                    if (from != null && to != null) {
                        onSave(TimetableBlockEntity(initial.id, day, from, to, title.trim(), room.trim(), type.trim(), color))
                        onDismiss()
                    }
                },
                Modifier.weight(1f),
                enabled = title.isNotBlank() && timeError == null,
            )
        }
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = "Block löschen?",
            text = "„${initial.title}“ wird aus dem Stundenplan entfernt.",
            confirmLabel = "Löschen",
            onConfirm = { onDelete(); onDismiss() },
            onDismiss = { confirmDelete = false },
        )
    }
}
