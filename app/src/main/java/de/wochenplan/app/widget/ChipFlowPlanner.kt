package de.wochenplan.app.widget

/** Result of flowing chips into lines: indices per line plus the number that did not fit. */
data class ChipFlow(val lines: List<List<Int>>, val hidden: Int)

/**
 * RemoteViews has no flow layout, so line breaks are computed up front from measured widths.
 * When not everything fits into [maxLines], room for the "+n" label is kept on the last line.
 */
fun flowChips(widths: List<Float>, available: Float, maxLines: Int, moreWidth: Float): ChipFlow {
    fun flow(count: Int, reserveOnLast: Float): List<List<Int>>? {
        val lines = mutableListOf(mutableListOf<Int>())
        var used = 0f
        for (index in 0 until count) {
            if (used + widths[index] > available && lines.last().isNotEmpty()) {
                lines.add(mutableListOf())
                used = 0f
            }
            lines.last().add(index)
            used += widths[index]
        }
        val fits = lines.size < maxLines || (lines.size == maxLines && used + reserveOnLast <= available)
        return lines.takeIf { fits }
    }
    if (widths.isEmpty()) return ChipFlow(emptyList(), 0)
    flow(widths.size, 0f)?.let { return ChipFlow(it, 0) }
    for (count in widths.size - 1 downTo 1) {
        flow(count, moreWidth)?.let { return ChipFlow(it, widths.size - count) }
    }
    return ChipFlow(listOf(emptyList()), widths.size)
}

/**
 * Distributes [totalLines] over the days: everybody gets one line, spare lines go to days that need
 * more, [priority] (today) first, then from top to bottom.
 */
fun distributeLines(needed: List<Int>, totalLines: Int, priority: Int): List<Int> {
    val result = MutableList(needed.size) { 1 }
    var spare = totalLines - needed.size
    val order = listOf(priority).filter { it in needed.indices } + needed.indices.filter { it != priority }
    for (index in order) {
        val extra = (needed[index] - 1).coerceIn(0, spare.coerceAtLeast(0))
        result[index] += extra
        spare -= extra
    }
    return result
}
