package com.probablyworks.Akvo.data.hydration

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HydrationEntryDao {
    @Query(
        """SELECT * FROM hydration_entries
            WHERE consumedAtEpochMillis >= :startInclusiveEpochMillis
              AND consumedAtEpochMillis < :endExclusiveEpochMillis
            ORDER BY consumedAtEpochMillis ASC, id ASC""",
    )
    fun observeBetween(
        startInclusiveEpochMillis: Long,
        endExclusiveEpochMillis: Long,
    ): Flow<List<HydrationEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entry: HydrationEntryEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFromReminder(entry: HydrationEntryEntity): Long

    @Query("DELETE FROM hydration_entries WHERE id = :id")
    suspend fun deleteById(id: String)
}
