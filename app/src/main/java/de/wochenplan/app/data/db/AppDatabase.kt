package de.wochenplan.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        ChipEntity::class, DayChipEntity::class, DayNoteEntity::class, WeekTaskEntity::class,
        TemplateEntity::class, TemplateItemEntity::class, TimetableBlockEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): PlannerDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "wochenplan.db").build()
    }
}
