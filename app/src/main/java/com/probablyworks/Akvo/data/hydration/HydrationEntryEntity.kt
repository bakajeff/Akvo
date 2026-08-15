package com.probablyworks.Akvo.data.hydration

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "hydration_entries",
    indices = [
        Index(value = ["consumedAtEpochMillis"]),
        Index(value = ["sourceReminderId"], unique = true),
    ],
)
data class HydrationEntryEntity(
    @PrimaryKey val id: String,
    val amountMl: Int,
    val consumedAtEpochMillis: Long,
    val sourceReminderId: String?,
)
