package com.arise.app.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.arise.app.data.db.entity.ExerciseEntity
import com.arise.app.data.db.entity.WorkoutSessionEntity
import com.arise.app.data.db.entity.WorkoutSetEntity
import com.arise.app.domain.model.ExerciseCategory
import com.arise.app.domain.model.ExerciseTrackingType
import com.arise.app.domain.model.WorkoutSessionStatus
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AriseDatabaseTest {

    private lateinit var database: AriseDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AriseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun seederAndWorkoutRoundTripWork() = runBlocking {
        val seeder = AriseDatabaseSeeder(database)
        seeder.seedIfEmpty(nowEpochMs = 1_000L)

        val exercises = database.exerciseDao().getAll()
        assertEquals(8, exercises.size)

        val first = exercises.first()
        val sessionId = database.workoutDao().insertSession(
            WorkoutSessionEntity(
                title = "Test Session",
                routineId = null,
                status = WorkoutSessionStatus.COMPLETED,
                startedAtEpochMs = 2_000L,
                endedAtEpochMs = 2_600L,
                activeDurationSeconds = 600,
                lastResumedElapsedMs = null,
                accumulatedBeforeResumeSeconds = 600,
                notes = "Solid"
            )
        )
        database.workoutDao().insertSet(
            WorkoutSetEntity(
                sessionId = sessionId,
                exerciseId = first.id,
                exerciseNameSnapshot = first.name,
                categorySnapshot = first.category,
                trackingTypeSnapshot = ExerciseTrackingType.REPS,
                setOrder = 1,
                repsOrSeconds = 15,
                completedAtEpochMs = 2_300L
            )
        )

        val loaded = database.workoutDao().getSessionById(sessionId)
        assertNotNull(loaded)
        assertEquals(1, loaded!!.sets.size)
        assertEquals(ExerciseCategory.CHEST, loaded.sets.first().categorySnapshot)
    }
}
