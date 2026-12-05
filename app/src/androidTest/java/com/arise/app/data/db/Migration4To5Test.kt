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
class Migration4To5Test {

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AriseDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun migrate4To5_createsSleepReflectionsAndNotificationSettingsTables() {
        helper.createDatabase(TEST_DB, 4).apply {
            close()
        }

        val migrated = helper.runMigrationsAndValidate(
            TEST_DB,
            5,
            true,
            AriseDatabase.MIGRATION_4_5
        )

        val sleepRow = ContentValues().apply {
            put("localDate", "2026-12-05")
            put("completed", 1)
            put("updatedAtEpochMs", 1_000L)
        }
        val inserted = migrated.insert("sleep_logs", SQLiteDatabase.CONFLICT_ABORT, sleepRow)
        assertEquals(true, inserted > 0L)

        migrated.close()
    }

    private companion object {
        const val TEST_DB = "arise-migration-4-5-test"
    }
}
