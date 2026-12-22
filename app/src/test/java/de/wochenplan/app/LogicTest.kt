package de.wochenplan.app

import de.wochenplan.app.data.db.TimetableBlockEntity
import de.wochenplan.app.util.isoWeek
import de.wochenplan.app.util.normalizeTimeDigits
import de.wochenplan.app.util.parseTimeDigits
import de.wochenplan.app.util.placeBlocks
import de.wochenplan.app.util.weekRangeLabel
import de.wochenplan.app.util.weekStart
import de.wochenplan.app.widget.RefreshScheduler
import de.wochenplan.app.widget.distributeLines
import de.wochenplan.app.widget.flowChips
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class LogicTest {
    private fun block(id: Long, start: Int, end: Int) =
        TimetableBlockEntity(id, 1, start, end, "B$id", colorHex = "#38BDF8")

    @Test fun weekLabels() {
        assertEquals("21. – 27. Dez 2026", weekRangeLabel(LocalDate.of(2026, 12, 21)))
        assertEquals("28. Dez – 3. Jan 2027", weekRangeLabel(LocalDate.of(2026, 12, 28)))
        assertEquals(53, LocalDate.of(2027, 1, 3).isoWeek)
        assertEquals(LocalDate.of(2026, 12, 28), LocalDate.of(2027, 1, 3).weekStart)
    }

    @Test fun timeInput() {
        assertEquals(8 * 60 + 55, parseTimeDigits(normalizeTimeDigits("855")))
        assertEquals(13 * 60 + 20, parseTimeDigits(normalizeTimeDigits("13:20")))
        assertNull(parseTimeDigits("2460"))
        assertNull(parseTimeDigits("12"))
    }

    @Test fun backToBackBlocksKeepFullWidth() {
        assertEquals(listOf(1, 1), placeBlocks(listOf(block(1, 535, 580), block(2, 580, 620))).map { it.laneCount })
    }

    @Test fun overlappingBlocksShareTheColumn() {
        val placed = placeBlocks(listOf(block(1, 480, 600), block(2, 540, 660), block(3, 610, 700), block(4, 700, 720)))
        assertEquals(listOf(0, 1, 0, 0), placed.map { it.lane })
        assertEquals(listOf(2, 2, 2, 1), placed.map { it.laneCount })
    }

    @Test fun chipFlow() {
        val w = listOf(40f, 40f, 40f, 40f)
        assertEquals(listOf(listOf(0, 1), listOf(2, 3)), flowChips(w, 90f, 2, 20f).lines)
        val cut = flowChips(w, 100f, 1, 20f)
        assertEquals(listOf(listOf(0, 1)), cut.lines)
        assertEquals(2, cut.hidden)
        assertEquals(listOf(1, 1, 3), distributeLines(listOf(2, 1, 3), 5, priority = 2))
    }

    @Test fun nextRefreshIsBlockBoundaryOrMidnight() {
        val now = LocalDateTime.of(2026, 12, 22, 9, 0)
        assertEquals(now.withHour(9).withMinute(40), RefreshScheduler.nextRefresh(now, listOf(block(1, 535, 580))))
        assertEquals(LocalDateTime.of(2026, 12, 23, 0, 1), RefreshScheduler.nextRefresh(now, listOf(block(1, 480, 540))))
    }
}
