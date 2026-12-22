package de.wochenplan.app.data.repository

import de.wochenplan.app.data.db.ChipEntity
import de.wochenplan.app.data.db.DayChipEntity
import de.wochenplan.app.data.db.DayNoteEntity
import de.wochenplan.app.data.db.TemplateEntity
import de.wochenplan.app.data.db.TemplateItemEntity
import de.wochenplan.app.data.db.TimetableBlockEntity
import de.wochenplan.app.data.db.WeekTaskEntity
import de.wochenplan.app.data.model.AppSettings
import de.wochenplan.app.data.model.ChipPalette
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class BackupData(
    /** No default on purpose: any JSON without it is not a Wochenplan backup. */
    val version: Int,
    val chips: List<ChipEntity>,
    val dayChips: List<DayChipEntity> = emptyList(),
    val dayNotes: List<DayNoteEntity> = emptyList(),
    val weekTasks: List<WeekTaskEntity> = emptyList(),
    val templates: List<TemplateEntity> = emptyList(),
    val templateItems: List<TemplateItemEntity> = emptyList(),
    val timetableBlocks: List<TimetableBlockEntity> = emptyList(),
    val settings: AppSettings = AppSettings(),
) {
    /** Throws [IllegalArgumentException] when the content would leave the app in a broken state. */
    fun validate() {
        require(version in 1..CURRENT_VERSION) { "Backup-Version $version wird nicht unterstützt" }
        require(chips.all { ChipPalette.isValid(it.colorHex) }) { "Ungültige Baustein-Farbe" }
        require(templateItems.all { it.dayOfWeek in 1..7 }) { "Ungültiger Wochentag in Vorlage" }
        require(
            timetableBlocks.all {
                it.dayOfWeek in 1..7 && it.startMinute in 0 until it.endMinute &&
                    it.endMinute <= 24 * 60 && ChipPalette.isValid(it.colorHex)
            },
        ) { "Ungültiger Stundenplan-Block" }
        require(
            settings.gridStartMinute >= 0 && settings.gridEndMinute <= 24 * 60 &&
                settings.gridEndMinute - settings.gridStartMinute >= 60,
        ) { "Ungültiger Stundenplan-Zeitraum" }
    }

    companion object {
        const val CURRENT_VERSION = 1

        private val json = Json {
            prettyPrint = true
            encodeDefaults = true
            ignoreUnknownKeys = true
        }

        fun encode(data: BackupData): String = json.encodeToString(serializer(), data)
        fun decode(text: String): BackupData =
            json.decodeFromString(serializer(), text.removePrefix("\uFEFF")).also { it.validate() }
    }
}
