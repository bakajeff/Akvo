package com.probablyworks.Akvo.data.hydration

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AkvoDatabaseMigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AkvoDatabase::class.java,
    )

    @Test
    @Throws(IOException::class)
    fun migration1To2PreservesEntriesAndAddsReminderSource() {
        helper.createDatabase(DatabaseName, 1).apply {
            execSQL(
                """INSERT INTO hydration_entries (id, amountMl, consumedAtEpochMillis)
                    VALUES ('00000000-0000-0000-0000-000000000001', 300, 1786813200000)""",
            )
            close()
        }

        val database = Room.databaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AkvoDatabase::class.java,
            DatabaseName,
        ).addMigrations(Migration1To2).build()

        database.openHelper.writableDatabase.query(
            "SELECT amountMl, sourceReminderId FROM hydration_entries",
        ).use { cursor ->
            cursor.moveToFirst()
            assertEquals(300, cursor.getInt(0))
            assertEquals(true, cursor.isNull(1))
        }
        database.close()
    }

    private companion object {
        const val DatabaseName = "migration-test"
    }
}
