package de.wochenplan.app.data.repository

import androidx.room.withTransaction
import de.wochenplan.app.data.db.AppDatabase
import de.wochenplan.app.data.db.ChipEntity
import de.wochenplan.app.data.db.DayChipEntity
import de.wochenplan.app.data.db.DayNoteEntity
import de.wochenplan.app.data.db.TemplateEntity
import de.wochenplan.app.data.db.TemplateItemEntity
import de.wochenplan.app.data.db.TimetableBlockEntity
import de.wochenplan.app.data.db.WeekTaskEntity
import de.wochenplan.app.data.model.AppSettings
import de.wochenplan.app.data.model.ChipStatus
import de.wochenplan.app.data.model.DayChip
import de.wochenplan.app.data.model.TemplateSlot
import de.wochenplan.app.data.model.WeekTemplate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate

/**
 * Only entry point for writes. Every mutation commits to Room (or DataStore) first and then
 * runs [onChanged], which redraws the homescreen widgets.
 */
class PlannerRepository(
    private val db: AppDatabase,
    private val settingsRepository: SettingsRepository,
    private val onChanged: suspend () -> Unit,
) {
    private val dao = db.dao()

    val settings: Flow<AppSettings> = settingsRepository.settings
    val library: Flow<List<ChipEntity>> = dao.observeLibrary()
    val blocks: Flow<List<TimetableBlockEntity>> = dao.observeBlocks()
    val templates: Flow<List<WeekTemplate>> =
        combine(dao.observeTemplates(), dao.observeTemplateChips()) { templates, chips ->
            val byTemplate = chips.groupBy { it.templateId }
            templates.map { WeekTemplate(it.id, it.name, byTemplate[it.id].orEmpty()) }
        }

    fun observeWeekChips(weekStart: LocalDate) = dao.observeDayChips(weekStart, weekStart.plusDays(6))
    fun observeWeekNotes(weekStart: LocalDate) = dao.observeNotes(weekStart, weekStart.plusDays(6))
    fun observeWeekTasks(weekStart: LocalDate) = dao.observeTasks(weekStart)

    // Snapshots for the widgets
    suspend fun getDayChips(from: LocalDate, to: LocalDate): List<DayChip> = dao.getDayChips(from, to)
    suspend fun getBlocksForDay(date: LocalDate) = dao.getBlocksForDay(date.dayOfWeek.value)
    suspend fun currentSettings(): AppSettings = settingsRepository.current()

    private suspend fun <T> mutate(block: suspend () -> T): T {
        val result = db.withTransaction { block() }
        onChanged()
        return result
    }

    // --- Day chips ---

    suspend fun cycleStatus(dayChipId: Long) = mutate { dao.cycleStatus(dayChipId) }

    suspend fun toggleChip(date: LocalDate, chipId: Long) = mutate {
        val day = dao.getRawDay(date)
        val existing = day.firstOrNull { it.chipId == chipId }
        if (existing != null) dao.deleteDayChip(existing.id) else append(date, day, listOf(chipId))
    }

    suspend fun removeDayChip(dayChipId: Long) = mutate { dao.deleteDayChip(dayChipId) }

    /** Moves a chip by [delta] positions within its day. */
    suspend fun moveDayChip(dayChipId: Long, delta: Int) = mutate {
        val chip = dao.getDayChip(dayChipId) ?: return@mutate
        val day = dao.getRawDay(chip.date).toMutableList()
        val from = day.indexOfFirst { it.id == dayChipId }
        val to = (from + delta).coerceIn(day.indices)
        if (from != to) {
            day.add(to, day.removeAt(from))
            dao.updateDayChips(day.mapIndexed { index, item -> item.copy(position = index) })
        }
    }

    suspend fun resetWeekStatus(weekStart: LocalDate) =
        mutate { dao.resetStatus(weekStart, weekStart.plusDays(6)) }

    suspend fun clearWeek(weekStart: LocalDate) =
        mutate { dao.clearDays(weekStart, weekStart.plusDays(6)) }

    private suspend fun append(date: LocalDate, day: List<DayChipEntity>, chipIds: List<Long>) {
        val first = (day.maxOfOrNull { it.position } ?: -1) + 1
        val present = day.map { it.chipId }.toSet()
        dao.insertDayChips(
            chipIds.distinct().filterNot { it in present }
                .mapIndexed { index, id -> DayChipEntity(date = date, chipId = id, position = first + index) },
        )
    }

    // --- Library ---

    suspend fun saveChip(id: Long?, label: String, colorHex: String, counts: Boolean): Long = mutate {
        if (id == null) {
            dao.insertChip(ChipEntity(label = label.trim(), colorHex = colorHex, countsTowardProgress = counts))
        } else {
            dao.updateChip(id, label.trim(), colorHex, counts)
            id
        }
    }

    suspend fun createChipOnDay(date: LocalDate, label: String, colorHex: String, counts: Boolean) = mutate {
        val id = dao.insertChip(ChipEntity(label = label.trim(), colorHex = colorHex, countsTowardProgress = counts))
        append(date, dao.getRawDay(date), listOf(id))
    }

    /** Removes the chip from library and templates; days that already use it keep their history. */
    suspend fun deleteChip(id: Long) = mutate {
        dao.removeChipFromTemplates(id)
        if (dao.countUsages(id) > 0) dao.archiveChip(id) else dao.deleteChip(id)
    }

    // --- Notes & one-off tasks ---

    suspend fun saveNote(date: LocalDate, text: String) = mutate {
        if (text.isBlank()) dao.deleteNote(date) else dao.upsertNote(DayNoteEntity(date, text.trim()))
    }

    suspend fun addTask(weekStart: LocalDate, title: String) =
        mutate { dao.insertTask(WeekTaskEntity(weekStart = weekStart, title = title.trim())) }

    suspend fun toggleTask(id: Long) = mutate { dao.toggleTask(id) }
    suspend fun deleteTask(id: Long) = mutate { dao.deleteTask(id) }

    // --- Templates ---

    suspend fun saveTemplate(id: Long?, name: String, slots: List<TemplateSlot>) = mutate {
        val templateId = if (id == null) {
            dao.insertTemplate(TemplateEntity(name = name.trim()))
        } else {
            dao.updateTemplate(TemplateEntity(id, name.trim()))
            dao.clearTemplate(id)
            id
        }
        dao.insertTemplateItems(
            slots.distinct().groupBy { it.dayOfWeek }.flatMap { (day, items) ->
                items.mapIndexed { index, slot ->
                    TemplateItemEntity(templateId = templateId, dayOfWeek = day, chipId = slot.chipId, position = index)
                }
            },
        )
    }

    suspend fun saveWeekAsTemplate(name: String, weekStart: LocalDate) = saveTemplate(
        id = null,
        name = name,
        slots = dao.getDayChips(weekStart, weekStart.plusDays(6))
            .filterNot { it.archived }
            .map { TemplateSlot(it.date.dayOfWeek.value, it.chipId) },
    )

    suspend fun deleteTemplate(id: Long) = mutate { dao.deleteTemplate(id) }

    /**
     * Applies a template to [weekStart]. With [carryOver], open and skipped tasks of the week before
     * are added on the same weekday as OPEN. Chips that do not count as a task are not carried over.
     */
    suspend fun applyTemplate(
        templateId: Long,
        weekStart: LocalDate,
        replaceExisting: Boolean,
        carryOver: Boolean,
    ) = mutate {
        val carried = if (!carryOver) emptyMap() else {
            dao.getDayChips(weekStart.minusDays(7), weekStart.minusDays(1))
                .filter { it.status != ChipStatus.DONE && it.countsTowardProgress && !it.archived }
                .groupBy({ it.date.plusDays(7) }, { it.chipId })
        }
        if (replaceExisting) dao.clearDays(weekStart, weekStart.plusDays(6))
        val items = dao.getTemplateItems(templateId).groupBy({ it.dayOfWeek }, { it.chipId })
        for (offset in 0L..6L) {
            val date = weekStart.plusDays(offset)
            append(date, dao.getRawDay(date), items[date.dayOfWeek.value].orEmpty() + carried[date].orEmpty())
        }
    }

    // --- Timetable ---

    suspend fun saveBlock(block: TimetableBlockEntity) {
        require(block.startMinute < block.endMinute)
        mutate { dao.upsertBlock(block) }
    }

    suspend fun deleteBlock(id: Long) = mutate { dao.deleteBlock(id) }

    // --- Settings ---

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        settingsRepository.update(transform)
        onChanged()
    }

    // --- Backup ---

    suspend fun exportBackup(): String {
        val settings = settingsRepository.current()
        return BackupData.encode(
            db.withTransaction {
                BackupData(
                    version = BackupData.CURRENT_VERSION,
                    chips = dao.allChips(),
                    dayChips = dao.allDayChips(),
                    dayNotes = dao.allNotes(),
                    weekTasks = dao.allTasks(),
                    templates = dao.allTemplates(),
                    templateItems = dao.allTemplateItems(),
                    timetableBlocks = dao.allBlocks(),
                    settings = settings,
                )
            },
        )
    }

    /** Replaces all data. Parsing or constraint errors throw and leave the current data untouched. */
    suspend fun importBackup(text: String) {
        val data = BackupData.decode(text)
        db.withTransaction {
            dao.deleteAllTemplates()
            dao.deleteAllChips() // cascades to day_chips
            dao.deleteAllNotes()
            dao.deleteAllTasks()
            dao.deleteAllBlocks()
            dao.insertChips(data.chips)
            dao.insertDayChips(data.dayChips)
            dao.insertNotes(data.dayNotes)
            dao.insertTasks(data.weekTasks)
            dao.insertTemplates(data.templates)
            dao.insertTemplateItems(data.templateItems)
            dao.insertBlocks(data.timetableBlocks)
        }
        settingsRepository.update { data.settings }
        onChanged()
    }
}
