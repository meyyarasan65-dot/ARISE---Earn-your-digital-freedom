package com.arise.app.domain.model

data class DailyReflection(
    val localDate: String,
    val content: String,
    val updatedAtEpochMs: Long
)

data class SleepLogRecord(
    val localDate: String,
    val completed: Boolean,
    val updatedAtEpochMs: Long
)

data class SleepRoutineStep(
    val id: Long = 0L,
    val title: String,
    val sortOrder: Int,
    val isCompletedToday: Boolean
)

data class GoalMilestone(
    val id: Long = 0L,
    val goalId: Long,
    val title: String,
    val sortOrder: Int,
    val isCompleted: Boolean = false,
    val completedAtEpochMs: Long? = null
)

data class Goal(
    val id: Long = 0L,
    val title: String,
    val description: String = "",
    val category: String = "Discipline",
    val targetDate: String? = null,
    val isCompleted: Boolean = false,
    val completedAtEpochMs: Long? = null,
    val milestones: List<GoalMilestone> = emptyList()
) {
    val completedMilestonesCount: Int
        get() = milestones.count { it.isCompleted }

    val progressFraction: Float
        get() = when {
            milestones.isNotEmpty() -> completedMilestonesCount.toFloat() / milestones.size.toFloat()
            isCompleted -> 1f
            else -> 0f
        }
}
