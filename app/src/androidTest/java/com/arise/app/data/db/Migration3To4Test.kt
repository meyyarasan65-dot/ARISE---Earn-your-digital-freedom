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
class Migration3To4Test {

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AriseDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun migrate3To4_addsFocusTablesTasksRestDaysAndRewardRates() {
        helper.createDatabase(TEST_DB, 3).apply {
            val settings = ContentValues().apply {
                put("id", 1)
                put("dailyWorkoutCapSeconds", 5400)
                put("dailyFocusCapSeconds", 3600)
                put("dailyEntertainmentCapSeconds", 9000)
                put("perAppDailyCapSeconds", 0)
                put("expirationMode", "CAPPED_CARRY_OVER")
                put("maxCarryOverSeconds", 7200)
                put("dailyOverrideLimit", 2)
                put("lastReconciledDate", "2026-12-05")
            }
            insert("wallet_settings", SQLiteDatabase.CONFLICT_ABORT, settings)
            close()
        }

        val migrated = helper.runMigrationsAndValidate(
            TEST_DB,
            4,
            true,
            AriseDatabase.MIGRATION_3_4
        )

        migrated.query(
            "SELECT focusReward25MinSeconds, focusReward50MinSeconds, focusReward90MinSeconds FROM wallet_settings WHERE id = 1"
        ).use { c ->
            assertEquals(true, c.moveToFirst())
            assertEquals(300, c.getInt(0))
            assertEquals(720, c.getInt(1))
            assertEquals(1500, c.getInt(2))
        }

        migrated.close()
    }

    private companion object {
        const val TEST_DB = "arise-migration-3-4-test"
    }
}
