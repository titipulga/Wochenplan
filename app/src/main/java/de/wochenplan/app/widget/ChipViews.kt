package de.wochenplan.app.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.core.graphics.ColorUtils
import de.wochenplan.app.MainActivity
import de.wochenplan.app.R
import de.wochenplan.app.data.model.ChipStatus
import de.wochenplan.app.data.model.DayChip
import de.wochenplan.app.ui.AppTab

/** Text size and padding of widget chips, in dp. Sizes follow the widget, not the system font scale. */
data class ChipDensity(val textDp: Float, val paddingV: Int, val paddingH: Int) {
    /** Text line (Roboto: ~1.18 em) + inner padding + the 1dp outer padding at top and bottom. */
    val lineHeight: Float get() = textDp * 1.2f + 2 * paddingV + 2
}

object ChipViews {
    private const val ICON_DP = 12f // 9dp icon + 3dp margin
    private const val GAP_DP = 4f
    const val MORE_DP = 22f

    private val surface = Color.parseColor("#0F1624")
    private val done = Color.parseColor("#22C55E")
    private val skipped = Color.parseColor("#EF4444")
    private val textPrimary = Color.parseColor("#F8FAFC")
    private val textSecondary = Color.parseColor("#94A3B8")
    private val textMuted = Color.parseColor("#64748B")

    private fun paint(density: ChipDensity) = TextPaint().apply {
        textSize = density.textDp // measured in dp units
        typeface = Typeface.DEFAULT
    }

    fun displayLabel(chip: DayChip, density: ChipDensity, maxWidth: Float): String {
        val room = maxWidth - ICON_DP - GAP_DP - 2 * density.paddingH
        return TextUtils.ellipsize(chip.label, paint(density), room.coerceAtLeast(10f), TextUtils.TruncateAt.END).toString()
    }

    /**
     * Outer width in dp. The status icon is always included, so that tapping a chip can never push
     * another one out of the line.
     */
    fun width(chip: DayChip, density: ChipDensity, maxWidth: Float): Float =
        paint(density).measureText(displayLabel(chip, density, maxWidth)) + ICON_DP + GAP_DP + 2 * density.paddingH + 1f

    /** Fills [containerId] of [parent] with the flowed chips. */
    fun addLines(
        context: Context,
        parent: RemoteViews,
        containerId: Int,
        chips: List<DayChip>,
        flow: ChipFlow,
        density: ChipDensity,
        maxWidth: Float,
        source: String,
    ) {
        flow.lines.forEachIndexed { index, line ->
            val row = RemoteViews(context.packageName, R.layout.widget_chip_line)
            row.removeAllViews(R.id.widget_chip_line)
            line.forEach { row.addView(R.id.widget_chip_line, chipView(context, chips[it], density, maxWidth, source)) }
            if (index == flow.lines.lastIndex && flow.hidden > 0) {
                val more = RemoteViews(context.packageName, R.layout.widget_more)
                more.setTextViewText(R.id.widget_more, "+${flow.hidden}")
                row.addView(R.id.widget_chip_line, more)
            }
            parent.addView(containerId, row)
        }
    }

    private fun chipView(context: Context, chip: DayChip, density: ChipDensity, maxWidth: Float, source: String): RemoteViews {
        val accent = runCatching { Color.parseColor(chip.colorHex) }.getOrDefault(textSecondary)
        val view = RemoteViews(context.packageName, R.layout.widget_chip)
        val fill: Int
        val border: Int
        val text: Int
        when (chip.status) {
            ChipStatus.OPEN -> {
                fill = ColorUtils.blendARGB(surface, accent, 0.20f)
                border = ColorUtils.blendARGB(surface, accent, 0.75f)
                text = textPrimary
            }
            ChipStatus.DONE -> {
                fill = ColorUtils.blendARGB(surface, done, 0.10f)
                border = ColorUtils.blendARGB(surface, done, 0.35f)
                text = textSecondary
            }
            ChipStatus.SKIPPED -> {
                fill = ColorUtils.blendARGB(surface, skipped, 0.08f)
                border = ColorUtils.blendARGB(surface, skipped, 0.35f)
                text = textMuted
            }
        }
        view.setInt(R.id.widget_chip_fill, "setColorFilter", fill)
        view.setInt(R.id.widget_chip_border, "setColorFilter", border)
        view.setTextViewText(R.id.widget_chip_label, displayLabel(chip, density, maxWidth))
        view.setTextColor(R.id.widget_chip_label, text)
        view.setTextViewTextSize(R.id.widget_chip_label, TypedValue.COMPLEX_UNIT_DIP, density.textDp)

        val scale = context.resources.displayMetrics.density
        val horizontal = (density.paddingH * scale).toInt()
        val vertical = (density.paddingV * scale).toInt()
        view.setViewPadding(R.id.widget_chip_content, horizontal, vertical, horizontal, vertical)

        val statusLabel = when (chip.status) {
            ChipStatus.OPEN -> "offen"
            ChipStatus.DONE -> "erledigt"
            ChipStatus.SKIPPED -> "ausgelassen"
        }
        view.setContentDescription(R.id.widget_chip, "${chip.label}, $statusLabel")
        if (chip.status != ChipStatus.OPEN) {
            val isDone = chip.status == ChipStatus.DONE
            view.setViewVisibility(R.id.widget_chip_icon, View.VISIBLE)
            view.setImageViewResource(
                R.id.widget_chip_icon,
                if (isDone) R.drawable.ic_status_done else R.drawable.ic_status_skipped,
            )
            view.setInt(R.id.widget_chip_icon, "setColorFilter", if (isDone) done else skipped)
        }
        view.setOnClickPendingIntent(R.id.widget_chip, cycleIntent(context, chip.id, source))
        return view
    }

    /**
     * Extras are not part of PendingIntent identity. The id is therefore in the data Uri (and in the
     * request code), which makes every chip's intent distinct – a tap can never hit another chip.
     */
    fun cycleIntent(context: Context, dayChipId: Long, source: String): PendingIntent {
        val intent = Intent(context, WidgetActionReceiver::class.java)
            .setAction(WidgetActionReceiver.ACTION_CYCLE)
            .setData(Uri.parse("wochenplan://$source/chip/$dayChipId"))
            .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
        return PendingIntent.getBroadcast(
            context,
            dayChipId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun openAppIntent(context: Context, tab: AppTab): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .setData(Uri.parse("wochenplan://tab/${tab.name}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(
            context,
            tab.ordinal,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
