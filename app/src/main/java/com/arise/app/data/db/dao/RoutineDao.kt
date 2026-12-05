package com.arise.app.data.db.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import com.arise.app.data.db.entity.ExerciseEntity
import com.arise.app.data.db.entity.RoutineEntity
import com.arise.app.data.db.entity.RoutineExerciseEntity
import kotlinx.coroutines.flow.Flow

data class RoutineExerciseWithDetails(
    @Embedded val routineExercise: RoutineExerciseEntity,
    @Relation(
        parentColumn = "exerciseId",
        entityColumn = "id"
    )
    val exercise: ExerciseEntity
)

data class RoutineWithItemsRelation(
    @Embedded val routine: RoutineEntity,
    @Relation(
        entity = RoutineExerciseEntity::class,
        parentColumn = "id",
        entityColumn = "routineId"
    )
    val items: List<RoutineExerciseWithDetails>
)

@Dao
interface RoutineDao {
    @Transaction
    @Query("SELECT * FROM routines ORDER BY updatedAtEpochMs DESC, name ASC")
    fun observeRoutinesWithItems(): Flow<List<RoutineWithItemsRelation>>

    @Transaction
    @Query("SELECT * FROM routines WHERE id = :routineId")
    suspend fun getRoutineWithItems(routineId: Long): RoutineWithItemsRelation?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutine(entity: RoutineEntity): Long

    @Update
    suspend fun updateRoutine(entity: RoutineEntity)

    @Query("DELETE FROM routines WHERE id = :routineId")
    suspend fun deleteRoutineById(routineId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutineExercises(items: List<RoutineExerciseEntity>)

    @Query("DELETE FROM routine_exercises WHERE routineId = :routineId")
    suspend fun deleteExercisesForRoutine(routineId: Long)

    @Transaction
    suspend fun replaceRoutineExercises(
        routineId: Long,
        items: List<RoutineExerciseEntity>
    ) {
        deleteExercisesForRoutine(routineId)
        if (items.isNotEmpty()) {
            insertRoutineExercises(items)
        }
    }
}
