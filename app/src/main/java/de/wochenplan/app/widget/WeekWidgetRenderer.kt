package de.wochenplan.app.widget

import android.content.Context
import android.util.SizeF
import android.widget.RemoteViews
import de.wochenplan.app.R
import de.wochenplan.app.data.model.DayChip
import de.wochenplan.app.data.model.progress
import de.wochenplan.app.ui.AppTab
import de.wochenplan.app.util.dayShort
import de.wochenplan.app.util.isoWeek
import de.wochenplan.app.util.weekRangeLabel
import de.wochenplan.app.util.weekStart
import java.time.LocalDate

object WeekWidgetRenderer {
    // Everything around the chips, in dp; must match the widget_week / widget_day_row layouts.
    private const val HORIZONTAL_CHROME = 16f + 10f + 42f + 2f
    private const val VERTICAL_CHROME = 11f + 5f
    private const val ROW_GAP = 2f

    private val densities = listOf(
        ChipDensity(12f, 4, 8),
        ChipDensity(11f, 3, 7),
        ChipDensity(10f, 2, 6),
        ChipDensity(9.5f, 1, 5),
        ChipDensity(9f, 0, 4),
        ChipDensity(8f, 0, 4),
    )

    fun render(context: Context, size: SizeF, today: LocalDate, chips: List<DayChip>): RemoteViews {
        val start = today.weekStart
        val byDate = chips.groupBy { it.date }
        val days = (0L..6L).map { byDate[start.plusDays(it)].orEmpty() }
        val todayIndex = today.dayOfWeek.value - 1
        val headerHeight = 12f * context.resources.configuration.fontScale * 1.2f
        val width = size.width - HORIZONTAL_CHROME
        val height = size.height - VERTICAL_CHROME - headerHeight

        // Largest density that shows every chip; otherwise the one that hides the fewest.
        val (density, flows) = densities
            .map { it to layoutWeek(days, it, width, height, todayIndex) }
            .let { options ->
                val fitting = options.filter { (density, _) -> 7 * (density.lineHeight + ROW_GAP) <= height }
                    .ifEmpty { listOf(options.last()) }
                fitting.minBy { (_, flows) -> flows.sumOf { it.hidden } } // first minimum = largest text
            }

        val views = RemoteViews(context.packageName, R.layout.widget_week)
        val progress = chips.progress()
        views.setTextViewText(R.id.widget_title, "KW ${start.isoWeek} · ${weekRangeLabel(start)}")
        views.setTextViewText(R.id.widget_progress, if (progress.total == 0) "" else "${progress.done} / ${progress.total}")
        views.setOnClickPendingIntent(R.id.widget_header, ChipViews.openAppIntent(context, AppTab.WEEK))
        views.setOnClickPendingIntent(android.R.id.background, ChipViews.openAppIntent(context, AppTab.WEEK))
        views.removeAllViews(R.id.widget_rows)
        days.forEachIndexed { index, dayChips ->
            val date = start.plusDays(index.toLong())
            val layout = if (index == todayIndex) R.layout.widget_day_row_today else R.layout.widget_day_row
            val row = RemoteViews(context.packageName, layout)
            row.setTextViewText(R.id.widget_day_label, "${date.dayShort.uppercase()} ${date.dayOfMonth}")
            row.removeAllViews(R.id.widget_chip_lines)
            ChipViews.addLines(context, row, R.id.widget_chip_lines, dayChips, flows[index], density, width, "week")
            views.addView(R.id.widget_rows, row)
        }
        return views
    }

    private fun layoutWeek(
        days: List<List<DayChip>>,
        density: ChipDensity,
        width: Float,
        height: Float,
        todayIndex: Int,
    ): List<ChipFlow> {
        val widths = days.map { day -> day.map { ChipViews.width(it, density, width) } }
        val needed = widths.map { flowChips(it, width, Int.MAX_VALUE, 0f).lines.size.coerceAtLeast(1) }
        val totalLines = ((height - 7 * ROW_GAP) / density.lineHeight).toInt().coerceAtLeast(7)
        val lines = distributeLines(needed, totalLines, todayIndex)
        return widths.mapIndexed { index, day -> flowChips(day, width, lines[index], ChipViews.MORE_DP) }
    }
}
