package de.wochenplan.app.data.model

import kotlinx.serialization.Serializable
import java.time.LocalDate

/** Three-state status of a chip on a specific day. Persisted by name. */
@Serializable
enum class ChipStatus {
    OPEN, DONE, SKIPPED;

    fun next(): ChipStatus = when (this) {
        OPEN -> DONE
        DONE -> SKIPPED
        SKIPPED -> OPEN
    }
}

/** A chip placed on a day, joined with its library definition. */
data class DayChip(
    val id: Long,
    val date: LocalDate,
    val chipId: Long,
    val status: ChipStatus,
    val position: Int,
    val label: String,
    val colorHex: String,
    val countsTowardProgress: Boolean,
    val archived: Boolean,
)

/** A chip inside a template, joined with its library definition. */
data class TemplateChip(
    val id: Long,
    val templateId: Long,
    val dayOfWeek: Int,
    val chipId: Long,
    val position: Int,
    val label: String,
    val colorHex: String,
)

data class WeekTemplate(val id: Long, val name: String, val items: List<TemplateChip>)

/** Requested content of a template day slot; order in the list defines the position. */
data class TemplateSlot(val dayOfWeek: Int, val chipId: Long)

data class Progress(val done: Int, val total: Int) {
    val fraction: Float get() = if (total == 0) 0f else done.toFloat() / total
}

/** Chips with `countsTowardProgress = false` (rest days etc.) never affect progress. */
fun List<DayChip>.progress(): Progress {
    val relevant = filter { it.countsTowardProgress }
    return Progress(relevant.count { it.status == ChipStatus.DONE }, relevant.size)
}

@Serializable
data class AppSettings(
    val vacationMode: Boolean = false,
    val showWeekend: Boolean = false,
    val gridStartMinute: Int = 8 * 60,
    val gridEndMinute: Int = 19 * 60 + 15,
    val compactMode: Boolean = false,
)

/** Ten curated accent colors that stay legible on the near-black surfaces. */
object ChipPalette {
    val colors: List<String> = listOf(
        "#38BDF8", "#60A5FA", "#818CF8", "#A78BFA", "#F472B6",
        "#FB923C", "#FBBF24", "#A3E635", "#2DD4BF", "#94A3B8",
    )
    val default: String get() = colors.first()

    private val hexPattern = Regex("^#[0-9A-Fa-f]{6}$")
    fun isValid(hex: String): Boolean = hexPattern.matches(hex)
}
