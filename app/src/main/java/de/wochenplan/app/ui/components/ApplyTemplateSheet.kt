package de.wochenplan.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import de.wochenplan.app.data.model.WeekTemplate
import de.wochenplan.app.ui.theme.AppColors
import de.wochenplan.app.util.isoWeek
import java.time.LocalDate

data class ApplyRequest(val templateId: Long, val weekStart: LocalDate, val replace: Boolean, val carryOver: Boolean)

/** Applies a template to [baseWeek] or the week after it. */
@Composable
fun ApplyTemplateSheet(
    templates: List<WeekTemplate>,
    baseWeek: LocalDate,
    preselected: Long?,
    onApply: (ApplyRequest) -> Unit,
    onSaveCurrent: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    var selected by remember { mutableStateOf(preselected) }
    var nextWeek by remember { mutableStateOf(false) }
    var replace by remember { mutableStateOf(true) }
    var carryOver by remember { mutableStateOf(false) }
    // A single template needs no extra tap.
    val templateId = selected ?: templates.singleOrNull()?.id

    AppSheet("Vorlage laden", onDismiss) {
        if (templates.isEmpty()) {
            EmptyState(
                "Noch keine Vorlagen",
                "Speichere eine geplante Woche als Vorlage und lade sie später mit einem Tipp.",
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                templates.forEach { template -> TemplateOption(template, template.id == templateId) { selected = template.id } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(false, true).forEach { next ->
                    val week = if (next) baseWeek.plusWeeks(1) else baseWeek
                    val name = if (next) "Folgewoche" else "Diese Woche"
                    SelectPill("$name · KW ${week.isoWeek}", nextWeek == next, { nextWeek = next }, Modifier.weight(1f))
                }
            }
            Column {
                SwitchRow(
                    title = "Vorhandene Bausteine ersetzen",
                    subtitle = if (replace) "Bausteine und Status der Zielwoche werden überschrieben." else "Fehlende Bausteine werden ergänzt.",
                    checked = replace,
                    onCheckedChange = { replace = it },
                )
                SwitchRow(
                    title = "Offene/übersprungene Bausteine aus letzter Woche übernehmen",
                    subtitle = "Aus KW ${(if (nextWeek) baseWeek else baseWeek.minusWeeks(1)).isoWeek}, nur was als Aufgabe zählt.",
                    checked = carryOver,
                    onCheckedChange = { carryOver = it },
                )
            }
            PrimaryButton(
                "Vorlage laden",
                {
                    templateId?.let {
                        onApply(ApplyRequest(it, if (nextWeek) baseWeek.plusWeeks(1) else baseWeek, replace, carryOver))
                        onDismiss()
                    }
                },
                Modifier.fillMaxWidth(),
                enabled = templateId != null,
            )
        }
        if (onSaveCurrent != null) {
            SecondaryButton("KW ${baseWeek.isoWeek} als Vorlage speichern", onSaveCurrent, Modifier.fillMaxWidth(), color = AppColors.Link)
        }
    }
}

@Composable
private fun TemplateOption(template: WeekTemplate, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) AppColors.DoneContainer else AppColors.Elevated)
            .border(1.dp, if (selected) AppColors.Done.copy(alpha = 0.6f) else AppColors.Border, shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(template.name, style = MaterialTheme.typography.titleMedium)
        Text(chipCount(template.items.size), style = MaterialTheme.typography.bodySmall, color = AppColors.TextSecondary)
    }
}

fun chipCount(count: Int): String = if (count == 1) "1 Baustein" else "$count Bausteine"

@Composable
fun SaveTemplateSheet(weekStart: LocalDate, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    AppSheet("KW ${weekStart.isoWeek} als Vorlage", onDismiss) {
        AppTextField(name, { name = it }, "Name der Vorlage", maxLength = 40)
        PrimaryButton("Speichern", { onSave(name); onDismiss() }, Modifier.fillMaxWidth(), enabled = name.isNotBlank())
    }
}
