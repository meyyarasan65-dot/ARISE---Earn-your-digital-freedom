package com.arise.app.data.db

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Migration1To2Test {

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AriseDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun migrate1To2_preservesExercisesBackfillsRatesAndEnforcesUniqueLedgerRef() {
        helper.createDatabase(TEST_DB, 1).apply {
            val pushUps = ContentValues().apply {
                put("name", "Push-ups")
                put("category", "CHEST")
                put("trackingType", "REPS")
                put("targetSets", 3)
                put("targetRepsOrSeconds", 15)
                put("restSeconds", 60)
                put("notes", "")
                put("createdAtEpochMs", 1_000L)
                put("updatedAtEpochMs", 1_000L)
            }
            insert("exercises", SQLiteDatabase.CONFLICT_ABORT, pushUps)

            val plank = ContentValues().apply {
                put("name", "Plank")
                put("category", "CORE")
                put("trackingType", "DURATION_SECONDS")
                put("targetSets", 3)
                put("targetRepsOrSeconds", 45)
                put("restSeconds", 45)
                put("notes", "")
                put("createdAtEpochMs", 1_000L)
                put("updatedAtEpochMs", 1_000L)
            }
            insert("exercises", SQLiteDatabase.CONFLICT_ABORT, plank)
            close()
        }

        val migratedDb = helper.runMigrationsAndValidate(TEST_DB, 2, true, AriseDatabase.MIGRATION_1_2)

        migratedDb.query("SELECT name, creditSecondsPerUnit FROM exercises ORDER BY name").use { cursor ->
            val rates = mutableMapOf<String, Int>()
            while (cursor.moveToNext()) {
                rates[cursor.getString(0)] = cursor.getInt(1)
            }
            assertEquals(2, rates["Plank"])
            assertEquals(30, rates["Push-ups"])
        }

        // Verify unique referenceId index rejects duplicates cleanly when CONFLICT_IGNORE is used.
        val row1 = ContentValues().apply {
            put("referenceId", "workout:1")
            put("type", "EARN_WORKOUT")
            put("amountSeconds", 600)
            put("balanceAfterSeconds", 600)
            put("activityLabel", "Workout")
            put("localDate", "2026-12-05")
            put("createdAtEpochMs", 2_000L)
            put("note", "")
        }
        val firstId = migratedDb.insert("credit_ledger", SQLiteDatabase.CONFLICT_IGNORE, row1)
        val duplicateId = migratedDb.insert("credit_ledger", SQLiteDatabase.CONFLICT_IGNORE, row1)
        assertEquals(true, firstId > 0L)
        assertEquals(-1L, duplicateId)

        migratedDb.close()
    }

    private companion object {
        const val TEST_DB = "arise-migration-test"
    }
}
