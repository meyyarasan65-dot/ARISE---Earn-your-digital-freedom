package com.arise.app.domain.model

enum class FocusSessionStatus {
    RUNNING,
    COMPLETED,
    INTERRUPTED
}

enum class TaskPriority(val displayName: String, val sortRank: Int) {
    HIGH("High", 0),
    MEDIUM("Medium", 1),
    LOW("Low", 2)
}

data class FocusSession(
    val id: Long = 0L,
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long? = null,
    val targetDurationSeconds: Int,
    val actualDurationSeconds: Int = 0,
    val endElapsedRealtimeMs: Long? = null,
    val linkedTaskId: Long? = null,
    val linkedTaskTitle: String? = null,
    val subjectTag: String = "",
    val isStudyMode: Boolean = false,
    val studyBlockedPackages: Set<String> = emptySet(),
    val status: FocusSessionStatus = FocusSessionStatus.RUNNING,
    val localDate: String,
    val creditedSeconds: Int = 0
) {
    fun remainingSecondsAt(nowElapsedMs: Long): Int {
        if (status != FocusSessionStatus.RUNNING) return 0
        val end = endElapsedRealtimeMs ?: return 0
        val remainingMs = (end - nowElapsedMs).coerceAtLeast(0L)
        return ((remainingMs + 999L) / 1000L).toInt()
    }
}

data class FocusTask(
    val id: Long = 0L,
    val title: String,
    val notes: String = "",
    val category: String = "Study",
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val deadlineDate: String? = null,
    val isCompleted: Boolean = false,
    val completedAtEpochMs: Long? = null,
    val priorityForDate: String? = null,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
)

data class RestDay(
    val localDate: String,
    val note: String = "",
    val createdAtEpochMs: Long = 0L
)

data class DailyMissionsStatus(
    val workoutOrRestDone: Boolean,
    val isRestDayToday: Boolean,
    val focusSessionDone: Boolean,
    val prioritiesSelectedCount: Int,
    val prioritiesCompletedCount: Int,
    val threePrioritiesDone: Boolean
) {
    val completedMissionsCount: Int
        get() = listOf(workoutOrRestDone, focusSessionDone, threePrioritiesDone).count { it }
}
