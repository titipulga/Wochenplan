package de.wochenplan.app.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.wochenplan.app.data.db.ChipEntity
import de.wochenplan.app.data.model.ChipPalette
import de.wochenplan.app.data.model.ChipStatus
import de.wochenplan.app.data.model.DayChip
import de.wochenplan.app.ui.theme.AppColors
import de.wochenplan.app.ui.theme.parseHexColor

const val CHIP_LABEL_MAX = 24
private val chipShape = RoundedCornerShape(8.dp)

val ChipStatus.label: String
    get() = when (this) {
        ChipStatus.OPEN -> "Offen"
        ChipStatus.DONE -> "Erledigt"
        ChipStatus.SKIPPED -> "Ausgelassen"
    }

/** Day chip: tap cycles OPEN → DONE → SKIPPED, long-press opens the options. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StatusChip(chip: DayChip, compact: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    val view = LocalView.current
    val accent = parseHexColor(chip.colorHex)
    val (tint, fillAlpha, borderAlpha, textColor) = when (chip.status) {
        ChipStatus.OPEN -> ChipLook(accent, 0.18f, 0.75f, AppColors.TextPrimary)
        ChipStatus.DONE -> ChipLook(AppColors.Done, 0.08f, 0.35f, AppColors.TextSecondary)
        ChipStatus.SKIPPED -> ChipLook(AppColors.Skipped, 0.07f, 0.35f, AppColors.TextMuted)
    }
    Row(
        Modifier
            .clip(chipShape)
            .background(tint.copy(alpha = fillAlpha).compositeOver(AppColors.Surface))
            .border(1.dp, tint.copy(alpha = borderAlpha), chipShape)
            .combinedClickable(
                role = Role.Button,
                onClickLabel = "Status wechseln",
                onLongClickLabel = "Optionen",
                onLongClick = onLongClick,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onClick()
                },
            )
            .semantics { stateDescription = chip.status.label }
            .heightIn(min = if (compact) 27.dp else 32.dp)
            .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (chip.status) {
            ChipStatus.OPEN -> Unit
            ChipStatus.DONE -> Icon(Icons.Default.Check, null, Modifier.size(14.dp), tint = AppColors.Done)
            ChipStatus.SKIPPED -> Icon(Icons.Default.Close, null, Modifier.size(14.dp), tint = AppColors.Skipped)
        }
        Text(
            chip.label,
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private data class ChipLook(val tint: Color, val fillAlpha: Float, val borderAlpha: Float, val text: Color)

/** Library chip that can be toggled on/off for a day. */
@Composable
fun TogglePill(label: String, colorHex: String, selected: Boolean, onToggle: () -> Unit) {
    val accent = parseHexColor(colorHex)
    Row(
        Modifier
            .clip(chipShape)
            .background(if (selected) accent.copy(alpha = 0.24f).compositeOver(AppColors.Surface) else AppColors.Elevated)
            .border(1.dp, if (selected) accent else accent.copy(alpha = 0.35f), chipShape)
            .toggleable(selected, role = Role.Checkbox) { onToggle() }
            .heightIn(min = 40.dp)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) Icon(Icons.Default.Check, null, Modifier.size(15.dp), tint = accent)
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) AppColors.TextPrimary else AppColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Small non-interactive chip for previews. */
@Composable
fun MiniChip(label: String, colorHex: String, modifier: Modifier = Modifier) {
    val accent = parseHexColor(colorHex)
    Text(
        label,
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(accent.copy(alpha = 0.18f).compositeOver(AppColors.Surface))
            .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp),
        style = MaterialTheme.typography.labelSmall,
        color = AppColors.TextPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Fields for creating or editing a chip. */
@Composable
fun ChipForm(
    initial: ChipEntity?,
    submitLabel: String,
    onSubmit: (label: String, colorHex: String, counts: Boolean) -> Unit,
    onCancel: (() -> Unit)? = null,
) {
    var label by remember { mutableStateOf(initial?.label.orEmpty()) }
    var color by remember { mutableStateOf(initial?.colorHex ?: ChipPalette.default) }
    var counts by remember { mutableStateOf(initial?.countsTowardProgress ?: true) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppTextField(label, { label = it }, "Name oder Kürzel", maxLength = CHIP_LABEL_MAX)
        ColorPicker(color, { color = it })
        SwitchRow(
            title = "Zählt als Aufgabe",
            subtitle = "Aus für freie Tage oder Pausen: zählt dann nicht im Fortschritt.",
            checked = counts,
            onCheckedChange = { counts = it },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (onCancel != null) SecondaryButton("Abbrechen", onCancel, Modifier.weight(1f))
            PrimaryButton(submitLabel, { onSubmit(label, color, counts) }, Modifier.weight(1f), enabled = label.isNotBlank())
        }
    }
}

/** Toggle pills of the whole library plus inline creation; shared by day picker and template editor. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipPickerSheet(
    title: String,
    library: List<ChipEntity>,
    selectedIds: Set<Long>,
    onToggle: (Long) -> Unit,
    onCreate: (label: String, colorHex: String, counts: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var creating by remember { mutableStateOf(false) }
    AppSheet(title, onDismiss) {
        if (creating) {
            ChipForm(
                initial = null,
                submitLabel = "Hinzufügen",
                onSubmit = { label, color, counts ->
                    onCreate(label, color, counts)
                    creating = false
                },
                onCancel = { creating = false },
            )
        } else {
            if (library.isEmpty()) {
                EmptyState(
                    "Noch keine Bausteine",
                    "Bausteine sind wiederverwendbare Kärtchen, z. B. für Fächer, Training oder Schichten.",
                )
            }
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                library.forEach { chip ->
                    TogglePill(chip.label, chip.colorHex, chip.id in selectedIds) { onToggle(chip.id) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SecondaryButton("+ Neuer Baustein", { creating = true }, Modifier.weight(1.6f), color = AppColors.Link)
                PrimaryButton("Fertig", onDismiss, Modifier.weight(1f))
            }
        }
    }
}
