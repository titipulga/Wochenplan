package de.wochenplan.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import de.wochenplan.app.data.model.DayChip
import de.wochenplan.app.data.model.TemplateChip
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

private const val DAY_CHIP_SELECT = """
    SELECT d.id, d.date, d.chipId, d.status, d.position,
           c.label, c.colorHex, c.countsTowardProgress, c.archived
    FROM day_chips d JOIN chips c ON c.id = d.chipId"""

@Dao
interface PlannerDao {
    // Library
    @Query("SELECT * FROM chips WHERE archived = 0 ORDER BY id")
    fun observeLibrary(): Flow<List<ChipEntity>>

    @Insert suspend fun insertChip(chip: ChipEntity): Long

    @Query("UPDATE chips SET label = :label, colorHex = :colorHex, countsTowardProgress = :counts WHERE id = :id")
    suspend fun updateChip(id: Long, label: String, colorHex: String, counts: Boolean)

    @Query("UPDATE chips SET archived = 1 WHERE id = :id")
    suspend fun archiveChip(id: Long)

    @Query("DELETE FROM chips WHERE id = :id")
    suspend fun deleteChip(id: Long)

    @Query("SELECT COUNT(*) FROM day_chips WHERE chipId = :chipId")
    suspend fun countUsages(chipId: Long): Int

    // Days
    @Query("$DAY_CHIP_SELECT WHERE d.date BETWEEN :from AND :to ORDER BY d.date, d.position, d.id")
    fun observeDayChips(from: LocalDate, to: LocalDate): Flow<List<DayChip>>

    @Query("$DAY_CHIP_SELECT WHERE d.date BETWEEN :from AND :to ORDER BY d.date, d.position, d.id")
    suspend fun getDayChips(from: LocalDate, to: LocalDate): List<DayChip>

    @Query("SELECT * FROM day_chips WHERE id = :id")
    suspend fun getDayChip(id: Long): DayChipEntity?

    @Query("SELECT * FROM day_chips WHERE date = :date ORDER BY position, id")
    suspend fun getRawDay(date: LocalDate): List<DayChipEntity>

    @Insert suspend fun insertDayChips(chips: List<DayChipEntity>)
    @Update suspend fun updateDayChips(chips: List<DayChipEntity>)

    @Query("DELETE FROM day_chips WHERE id = :id")
    suspend fun deleteDayChip(id: Long)

    @Query("DELETE FROM day_chips WHERE date BETWEEN :from AND :to")
    suspend fun clearDays(from: LocalDate, to: LocalDate)

    /** Atomic, so rapid taps from app and widget can never lose a step. */
    @Query(
        """UPDATE day_chips SET status = CASE status
           WHEN 'OPEN' THEN 'DONE' WHEN 'DONE' THEN 'SKIPPED' ELSE 'OPEN' END
           WHERE id = :id""",
    )
    suspend fun cycleStatus(id: Long)

    @Query("UPDATE day_chips SET status = 'OPEN' WHERE date BETWEEN :from AND :to")
    suspend fun resetStatus(from: LocalDate, to: LocalDate)

    // Notes
    @Query("SELECT * FROM day_notes WHERE date BETWEEN :from AND :to")
    fun observeNotes(from: LocalDate, to: LocalDate): Flow<List<DayNoteEntity>>

    @Upsert suspend fun upsertNote(note: DayNoteEntity)

    @Query("DELETE FROM day_notes WHERE date = :date")
    suspend fun deleteNote(date: LocalDate)

    // "Diese Woche"
    @Query("SELECT * FROM week_tasks WHERE weekStart = :weekStart ORDER BY id")
    fun observeTasks(weekStart: LocalDate): Flow<List<WeekTaskEntity>>

    @Insert suspend fun insertTask(task: WeekTaskEntity)

    @Query("UPDATE week_tasks SET done = NOT done WHERE id = :id")
    suspend fun toggleTask(id: Long)

    @Query("DELETE FROM week_tasks WHERE id = :id")
    suspend fun deleteTask(id: Long)

    // Templates
    @Query("SELECT * FROM templates ORDER BY id")
    fun observeTemplates(): Flow<List<TemplateEntity>>

    @Query(
        """SELECT t.id, t.templateId, t.dayOfWeek, t.chipId, t.position, c.label, c.colorHex
           FROM template_items t JOIN chips c ON c.id = t.chipId
           ORDER BY t.dayOfWeek, t.position, t.id""",
    )
    fun observeTemplateChips(): Flow<List<TemplateChip>>

    @Query("SELECT * FROM template_items WHERE templateId = :templateId ORDER BY dayOfWeek, position, id")
    suspend fun getTemplateItems(templateId: Long): List<TemplateItemEntity>

    @Insert suspend fun insertTemplate(template: TemplateEntity): Long
    @Update suspend fun updateTemplate(template: TemplateEntity)
    @Insert suspend fun insertTemplateItems(items: List<TemplateItemEntity>)

    @Query("DELETE FROM template_items WHERE templateId = :templateId")
    suspend fun clearTemplate(templateId: Long)

    @Query("DELETE FROM template_items WHERE chipId = :chipId")
    suspend fun removeChipFromTemplates(chipId: Long)

    @Query("DELETE FROM templates WHERE id = :id")
    suspend fun deleteTemplate(id: Long)

    // Timetable
    @Query("SELECT * FROM timetable_blocks ORDER BY dayOfWeek, startMinute, id")
    fun observeBlocks(): Flow<List<TimetableBlockEntity>>

    @Query("SELECT * FROM timetable_blocks WHERE dayOfWeek = :dayOfWeek ORDER BY startMinute, id")
    suspend fun getBlocksForDay(dayOfWeek: Int): List<TimetableBlockEntity>

    @Upsert suspend fun upsertBlock(block: TimetableBlockEntity)

    @Query("DELETE FROM timetable_blocks WHERE id = :id")
    suspend fun deleteBlock(id: Long)

    // Backup
    @Query("SELECT * FROM chips ORDER BY id") suspend fun allChips(): List<ChipEntity>
    @Query("SELECT * FROM day_chips ORDER BY id") suspend fun allDayChips(): List<DayChipEntity>
    @Query("SELECT * FROM day_notes ORDER BY date") suspend fun allNotes(): List<DayNoteEntity>
    @Query("SELECT * FROM week_tasks ORDER BY id") suspend fun allTasks(): List<WeekTaskEntity>
    @Query("SELECT * FROM templates ORDER BY id") suspend fun allTemplates(): List<TemplateEntity>
    @Query("SELECT * FROM template_items ORDER BY id") suspend fun allTemplateItems(): List<TemplateItemEntity>
    @Query("SELECT * FROM timetable_blocks ORDER BY id") suspend fun allBlocks(): List<TimetableBlockEntity>

    @Query("DELETE FROM chips") suspend fun deleteAllChips()
    @Query("DELETE FROM day_notes") suspend fun deleteAllNotes()
    @Query("DELETE FROM week_tasks") suspend fun deleteAllTasks()
    @Query("DELETE FROM templates") suspend fun deleteAllTemplates()
    @Query("DELETE FROM timetable_blocks") suspend fun deleteAllBlocks()

    @Insert suspend fun insertChips(items: List<ChipEntity>)
    @Insert suspend fun insertNotes(items: List<DayNoteEntity>)
    @Insert suspend fun insertTasks(items: List<WeekTaskEntity>)
    @Insert suspend fun insertTemplates(items: List<TemplateEntity>)
    @Insert suspend fun insertBlocks(items: List<TimetableBlockEntity>)
}
