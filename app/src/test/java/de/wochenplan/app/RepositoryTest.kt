package de.wochenplan.app

import androidx.test.core.app.ApplicationProvider
import de.wochenplan.app.data.db.TimetableBlockEntity
import de.wochenplan.app.data.model.AppSettings
import de.wochenplan.app.data.model.ChipStatus.DONE
import de.wochenplan.app.data.model.ChipStatus.OPEN
import de.wochenplan.app.data.model.ChipStatus.SKIPPED
import de.wochenplan.app.data.model.Progress
import de.wochenplan.app.data.model.TemplateSlot
import de.wochenplan.app.data.model.progress
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RepositoryTest {
    private val repo = ApplicationProvider.getApplicationContext<WochenplanApp>().container.repository
    private val monday = LocalDate.of(2026, 12, 21)
    private suspend fun week(start: LocalDate = monday) = repo.getDayChips(start, start.plusDays(6))
    private suspend fun chip(name: String, counts: Boolean = true) = repo.saveChip(null, name, "#38BDF8", counts)

    @Before fun reset() = runBlocking { repo.updateSettings { AppSettings() } }

    @Test fun startsEmpty() = runBlocking {
        assertTrue(repo.library.first().isEmpty() && repo.blocks.first().isEmpty() && repo.templates.first().isEmpty())
    }

    @Test fun statusCyclesAndProgressIgnoresFreeChips() = runBlocking {
        repo.toggleChip(monday, chip("A"))
        repo.toggleChip(monday, chip("Frei", counts = false))
        val (a, free) = week()
        repo.cycleStatus(a.id)
        repo.cycleStatus(free.id)
        assertEquals(Progress(1, 1), week().progress())
        repo.cycleStatus(a.id)
        assertEquals(SKIPPED, week().first().status)
        repo.cycleStatus(a.id)
        assertEquals(OPEN, week().first().status)
    }

    @Test fun reorderAndToggleOff() = runBlocking {
        val ids = listOf("A", "B", "C").map { chip(it) }
        ids.forEach { repo.toggleChip(monday, it) }
        repo.moveDayChip(week()[2].id, -1)
        assertEquals(listOf("A", "C", "B"), week().map { it.label })
        repo.toggleChip(monday, ids[2])
        assertEquals(listOf("A", "B"), week().map { it.label })
    }

    @Test fun deletedChipKeepsHistory() = runBlocking {
        val id = chip("A")
        repo.toggleChip(monday, id)
        repo.saveWeekAsTemplate("T", monday)
        repo.deleteChip(id)
        assertTrue(repo.library.first().isEmpty())
        assertTrue(repo.templates.first().single().items.isEmpty())
        assertEquals("A", week().single().label)
    }

    @Test fun applyTemplateWithCarryOver() = runBlocking {
        val (a, b, c) = listOf("A", "B", "C").map { chip(it) }
        val free = chip("Frei", counts = false)
        listOf(a, b, c, free).forEach { repo.toggleChip(monday, it) }
        repo.cycleStatus(week()[0].id) // A done
        repeat(2) { repo.cycleStatus(week()[1].id) } // B skipped
        assertEquals(listOf(DONE, SKIPPED, OPEN, OPEN), week().map { it.status })
        repo.saveTemplate(null, "T", listOf(TemplateSlot(1, a), TemplateSlot(1, b), TemplateSlot(7, a)))
        val next = monday.plusWeeks(1)
        repo.toggleChip(next, free)
        repo.applyTemplate(repo.templates.first().single().id, next, replaceExisting = true, carryOver = true)
        val result = week(next)
        assertEquals(listOf("A", "B", "C", "A"), result.map { it.label })
        assertEquals(next.plusDays(6), result.last().date)
        assertTrue(result.all { it.status == OPEN })
    }

    @Test fun backupRoundTripAndInvalidFileKeepsData() = runBlocking {
        repo.toggleChip(monday, chip("A"))
        repo.cycleStatus(week().single().id)
        repo.saveNote(monday, "Notiz")
        repo.addTask(monday, "Abgabe")
        repo.saveWeekAsTemplate("T", monday)
        repo.saveBlock(TimetableBlockEntity(0, 1, 535, 580, "X", "R1", "VL", "#38BDF8"))
        repo.updateSettings { it.copy(showWeekend = true, gridEndMinute = 1200) }
        val backup = repo.exportBackup()

        repo.clearWeek(monday)
        repo.saveNote(monday, "")
        repo.updateSettings { AppSettings() }
        repo.importBackup(backup)
        assertEquals(backup, repo.exportBackup())

        val orphan = backup.replaceFirst("\"chipId\": 1", "\"chipId\": 99")
        listOf("{}", "kein json", orphan, backup.replace("\"version\": 1", "\"version\": 99")).forEach {
            assertTrue("must be rejected: ${it.take(30)}", runCatching { repo.importBackup(it) }.isFailure)
        }
        assertEquals(backup, repo.exportBackup())
    }
}
