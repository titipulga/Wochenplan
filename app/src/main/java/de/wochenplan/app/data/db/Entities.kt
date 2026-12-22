package de.wochenplan.app.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import de.wochenplan.app.data.model.ChipStatus
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.LocalDate

object LocalDateSerializer : KSerializer<LocalDate> {
    override val descriptor = PrimitiveSerialDescriptor("LocalDate", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalDate) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalDate = LocalDate.parse(decoder.decodeString())
}

/** ISO-8601 text sorts chronologically, so range queries work directly on the column. */
class Converters {
    @TypeConverter fun dateToString(date: LocalDate): String = date.toString()
    @TypeConverter fun stringToDate(value: String): LocalDate = LocalDate.parse(value)
}

/** Reusable chip. `archived` chips are gone from the library but still used by past weeks. */
@Serializable
@Entity(tableName = "chips")
data class ChipEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val colorHex: String,
    val countsTowardProgress: Boolean = true,
    val archived: Boolean = false,
)

@Serializable
@Entity(
    tableName = "day_chips",
    foreignKeys = [ForeignKey(ChipEntity::class, ["id"], ["chipId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("chipId"), Index(value = ["date", "chipId"], unique = true)],
)
data class DayChipEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @Serializable(LocalDateSerializer::class) val date: LocalDate,
    val chipId: Long,
    val status: ChipStatus = ChipStatus.OPEN,
    val position: Int = 0,
)

@Serializable
@Entity(tableName = "day_notes")
data class DayNoteEntity(
    @PrimaryKey @Serializable(LocalDateSerializer::class) val date: LocalDate,
    val text: String,
)

/** One-off deadline/appointment of the "Diese Woche" strip. `weekStart` is always a Monday. */
@Serializable
@Entity(tableName = "week_tasks", indices = [Index("weekStart")])
data class WeekTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @Serializable(LocalDateSerializer::class) val weekStart: LocalDate,
    val title: String,
    val done: Boolean = false,
)

@Serializable
@Entity(tableName = "templates")
data class TemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
)

@Serializable
@Entity(
    tableName = "template_items",
    foreignKeys = [
        ForeignKey(TemplateEntity::class, ["id"], ["templateId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ChipEntity::class, ["id"], ["chipId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("chipId"), Index(value = ["templateId", "dayOfWeek", "chipId"], unique = true)],
)
data class TemplateItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val templateId: Long,
    /** ISO: 1 = Monday … 7 = Sunday */
    val dayOfWeek: Int,
    val chipId: Long,
    val position: Int = 0,
)

@Serializable
@Entity(tableName = "timetable_blocks", indices = [Index("dayOfWeek")])
data class TimetableBlockEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** ISO: 1 = Monday … 7 = Sunday */
    val dayOfWeek: Int,
    /** Exact minute of the day, never rounded. */
    val startMinute: Int,
    val endMinute: Int,
    val title: String,
    val room: String = "",
    val type: String = "",
    val colorHex: String,
)
