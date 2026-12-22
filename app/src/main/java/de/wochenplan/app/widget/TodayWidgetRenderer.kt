package de.wochenplan.app.widget

import android.content.Context
import android.graphics.Color
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import de.wochenplan.app.R
import de.wochenplan.app.data.db.TimetableBlockEntity
import de.wochenplan.app.data.model.DayChip
import de.wochenplan.app.data.model.progress
import de.wochenplan.app.ui.AppTab
import de.wochenplan.app.util.dayShort
import de.wochenplan.app.util.formatMinute
import de.wochenplan.app.util.monthShort
import java.time.LocalDateTime

object TodayWidgetRenderer {
    private const val BLOCK_HEIGHT = 35f
    private const val MORE_HEIGHT = 13f
    private const val CHIP_BOX_HORIZONTAL = 13f
    private const val CHIP_BOX_VERTICAL = 9f

    private val densities = listOf(ChipDensity(13f, 5, 9), ChipDensity(12f, 4, 8), ChipDensity(11f, 3, 7), ChipDensity(10f, 2, 6))
    private val emerald = Color.parseColor("#22C55E")

    /** [blocks] are all blocks of today, or null when the timetable is hidden (Ferien-Modus). */
    fun render(
        context: Context,
        size: SizeF,
        now: LocalDateTime,
        chips: List<DayChip>,
        blocks: List<TimetableBlockEntity>?,
    ): RemoteViews {
        val wide = size.width >= 230f
        val views = RemoteViews(
            context.packageName,
            if (wide) R.layout.widget_today_wide else R.layout.widget_today_narrow,
        )
        val today = now.toLocalDate()
        val progress = chips.progress()
        views.setTextViewText(R.id.widget_title, "${today.dayShort.uppercase()} · ${today.dayOfMonth}. ${today.monthShort}")
        views.setTextViewText(R.id.widget_progress, if (progress.total == 0) "" else "${progress.done} / ${progress.total}")
        views.setOnClickPendingIntent(R.id.widget_header, ChipViews.openAppIntent(context, AppTab.WEEK))
        views.setOnClickPendingIntent(android.R.id.background, ChipViews.openAppIntent(context, AppTab.WEEK))

        val header = 12f * context.resources.configuration.fontScale * 1.2f + 5f
        var width = size.width - 16f
        var height = size.height - 14f - header
        if (blocks != null) {
            if (wide) width = (width - 6f) / 2 else height = (height - 6f) / 2
        }

        views.removeAllViews(R.id.widget_blocks)
        if (blocks == null) {
            views.setViewVisibility(R.id.widget_blocks, View.GONE)
        } else {
            views.setViewVisibility(R.id.widget_blocks, View.VISIBLE)
            views.setOnClickPendingIntent(R.id.widget_blocks, ChipViews.openAppIntent(context, AppTab.TIMETABLE))
            addBlocks(context, views, blocks, now.hour * 60 + now.minute, height)
        }

        views.removeAllViews(R.id.widget_today_chips)
        if (chips.isEmpty()) {
            views.addView(R.id.widget_today_chips, empty(context, R.string.widget_no_chips))
        } else {
            val chipWidth = width - CHIP_BOX_HORIZONTAL
            val (density, flow) = densities.map { density ->
                val lines = ((height - CHIP_BOX_VERTICAL) / density.lineHeight).toInt().coerceAtLeast(1)
                density to flowChips(chips.map { ChipViews.width(it, density, chipWidth) }, chipWidth, lines, ChipViews.MORE_DP)
            }.minBy { (_, flow) -> flow.hidden }
            ChipViews.addLines(context, views, R.id.widget_today_chips, chips, flow, density, chipWidth, "today")
        }
        return views
    }

    private fun addBlocks(
        context: Context,
        views: RemoteViews,
        blocks: List<TimetableBlockEntity>,
        nowMinute: Int,
        height: Float,
    ) {
        val remaining = blocks.filter { it.endMinute > nowMinute }
        if (remaining.isEmpty()) {
            views.addView(R.id.widget_blocks, empty(context, R.string.widget_no_blocks))
            return
        }
        // The last block's bottom margin may be cut off, hence the +3.
        val fitAll = ((height + 3f) / BLOCK_HEIGHT).toInt()
        val visible = if (remaining.size <= fitAll) remaining.size else {
            ((height - MORE_HEIGHT) / BLOCK_HEIGHT).toInt().coerceAtLeast(1)
        }
        remaining.take(visible).forEach { block ->
            val row = RemoteViews(context.packageName, R.layout.widget_block)
            row.setInt(
                R.id.widget_block_bar,
                "setColorFilter",
                runCatching { Color.parseColor(block.colorHex) }.getOrDefault(Color.GRAY),
            )
            row.setTextViewText(R.id.widget_block_title, block.title)
            row.setTextViewText(
                R.id.widget_block_time,
                listOf("${formatMinute(block.startMinute)}–${formatMinute(block.endMinute)}", block.room, block.type)
                    .filter { it.isNotBlank() }.joinToString(" · "),
            )
            if (block.startMinute <= nowMinute) row.setTextColor(R.id.widget_block_time, emerald)
            views.addView(R.id.widget_blocks, row)
        }
        if (remaining.size > visible) {
            val more = RemoteViews(context.packageName, R.layout.widget_more)
            more.setTextViewText(R.id.widget_more, "+${remaining.size - visible} weitere")
            views.addView(R.id.widget_blocks, more)
        }
    }

    private fun empty(context: Context, text: Int) = RemoteViews(context.packageName, R.layout.widget_empty).apply {
        setTextViewText(R.id.widget_empty, context.getString(text))
    }
}
