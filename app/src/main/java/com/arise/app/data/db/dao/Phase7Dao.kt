package com.arise.app.data.db.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import com.arise.app.data.db.entity.GoalEntity
import com.arise.app.data.db.entity.GoalMilestoneEntity
import com.arise.app.data.db.entity.SleepRoutineStepEntity
import kotlinx.coroutines.flow.Flow

data class GoalWithMilestones(
    @Embedded val goal: GoalEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "goalId"
    )
    val milestones: List<GoalMilestoneEntity>
)

@Dao
interface Phase7Dao {
    @Transaction
    @Query("SELECT * FROM goals ORDER BY isCompleted ASC, updatedAtEpochMs DESC")
    fun observeGoalsWithMilestones(): Flow<List<GoalWithMilestones>>

    @Transaction
    @Query("SELECT * FROM goals WHERE id = :goalId LIMIT 1")
    suspend fun getGoalWithMilestones(goalId: Long): GoalWithMilestones?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoal(goal: GoalEntity): Long

    @Update
    suspend fun updateGoal(goal: GoalEntity)

    @Query("DELETE FROM goals WHERE id = :goalId")
    suspend fun deleteGoal(goalId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMilestones(items: List<GoalMilestoneEntity>)

    @Query("SELECT * FROM goal_milestones WHERE id = :milestoneId LIMIT 1")
    suspend fun getMilestoneById(milestoneId: Long): GoalMilestoneEntity?

    @Update
    suspend fun updateMilestone(item: GoalMilestoneEntity)

    @Query("DELETE FROM goal_milestones WHERE goalId = :goalId")
    suspend fun deleteMilestonesForGoal(goalId: Long)

    @Query("SELECT * FROM sleep_routine_steps ORDER BY sortOrder ASC, id ASC")
    fun observeSleepRoutineSteps(): Flow<List<SleepRoutineStepEntity>>

    @Query("SELECT COUNT(*) FROM sleep_routine_steps")
    suspend fun countSleepRoutineSteps(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSleepRoutineStep(step: SleepRoutineStepEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSleepRoutineSteps(steps: List<SleepRoutineStepEntity>)

    @Update
    suspend fun updateSleepRoutineStep(step: SleepRoutineStepEntity)

    @Query("DELETE FROM sleep_routine_steps WHERE id = :stepId")
    suspend fun deleteSleepRoutineStep(stepId: Long)
}
