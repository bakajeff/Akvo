package com.probablyworks.Akvo.data.hydration

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [HydrationEntryEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AkvoDatabase : RoomDatabase() {
    abstract fun hydrationEntryDao(): HydrationEntryDao
}
