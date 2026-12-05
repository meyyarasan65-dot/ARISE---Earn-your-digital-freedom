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
class Migration5To6Test {

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AriseDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun migrate5To6_createsGoalsMilestonesAndSleepRoutineStepsTables() {
        helper.createDatabase(TEST_DB, 5).apply {
            close()
        }

        val migrated = helper.runMigrationsAndValidate(
            TEST_DB,
            6,
            true,
            AriseDatabase.MIGRATION_5_6
        )

        val goalId = migrated.insert(
            "goals",
            SQLiteDatabase.CONFLICT_ABORT,
            ContentValues().apply {
                put("title", "Read 12 books")
                put("description", "One technical book per month")
                put("category", "Study")
                put("isCompleted", 0)
                put("createdAtEpochMs", 1_000L)
                put("updatedAtEpochMs", 1_000L)
            }
        )
        assertEquals(true, goalId > 0L)

        val milestoneId = migrated.insert(
            "goal_milestones",
            SQLiteDatabase.CONFLICT_ABORT,
            ContentValues().apply {
                put("goalId", goalId)
                put("title", "Finish book 1")
                put("sortOrder", 0)
                put("isCompleted", 0)
            }
        )
        assertEquals(true, milestoneId > 0L)

        val stepId = migrated.insert(
            "sleep_routine_steps",
            SQLiteDatabase.CONFLICT_ABORT,
            ContentValues().apply {
                put("title", "No screens after 10pm")
                put("sortOrder", 0)
                put("createdAtEpochMs", 1_000L)
            }
        )
        assertEquals(true, stepId > 0L)

        migrated.close()
    }

    private companion object {
        const val TEST_DB = "arise-migration-5-6-test"
    }
}
