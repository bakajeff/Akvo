package com.probablyworks.Akvo.data.hydration

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [HydrationEntryEntity::class],
    version = 2,
    exportSchema = true,
)
abstract class AkvoDatabase : RoomDatabase() {
    abstract fun hydrationEntryDao(): HydrationEntryDao
}

val Migration1To2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE hydration_entries ADD COLUMN sourceReminderId TEXT")
        db.execSQL(
            """CREATE UNIQUE INDEX IF NOT EXISTS
                index_hydration_entries_sourceReminderId
                ON hydration_entries(sourceReminderId)""",
        )
    }
}
