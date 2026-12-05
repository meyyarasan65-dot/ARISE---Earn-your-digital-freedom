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
class Migration2To3Test {

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AriseDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun migrate2To3_createsEnforcementTablesAndBackfillsOverrideLimit() {
        helper.createDatabase(TEST_DB, 2).apply {
            val settings = ContentValues().apply {
                put("id", 1)
                put("dailyWorkoutCapSeconds", 5400)
                put("dailyFocusCapSeconds", 3600)
                put("dailyEntertainmentCapSeconds", 9000)
                put("perAppDailyCapSeconds", 0)
                put("expirationMode", "CAPPED_CARRY_OVER")
                put("maxCarryOverSeconds", 7200)
                put("lastReconciledDate", "2026-12-05")
            }
            insert("wallet_settings", SQLiteDatabase.CONFLICT_ABORT, settings)
            close()
        }

        val migrated = helper.runMigrationsAndValidate(
            TEST_DB,
            3,
            true,
            AriseDatabase.MIGRATION_2_3
        )

        migrated.query("SELECT dailyOverrideLimit FROM wallet_settings WHERE id = 1").use { c ->
            assertEquals(true, c.moveToFirst())
            assertEquals(2, c.getInt(0))
        }

        val restricted = ContentValues().apply {
            put("packageName", "com.google.android.youtube")
            put("appLabel", "YouTube")
            put("category", "VIDEO")
            put("perAppDailyCapSeconds", 1800)
            put("addedAtEpochMs", 1_000L)
        }
        val rowId = migrated.insert("restricted_apps", SQLiteDatabase.CONFLICT_ABORT, restricted)
        assertEquals(true, rowId > 0L)

        migrated.close()
    }

    private companion object {
        const val TEST_DB = "arise-migration-2-3-test"
    }
}
