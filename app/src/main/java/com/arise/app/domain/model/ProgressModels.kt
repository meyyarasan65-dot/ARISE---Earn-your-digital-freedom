package com.arise.app.domain.model

enum class LevelMilestone(
    val level: Int,
    val title: String,
    val minXp: Int,
    val nextLevelXp: Int?
) {
    BEGINNER(1, "Beginner", 0, 500),
    CONSISTENT(2, "Consistent", 500, 1500),
    DISCIPLINED(3, "Disciplined", 1500, 3500),
    ADVANCED(4, "Advanced", 3500, 7000),
    ELITE(5, "Elite", 7000, null);

    companion object {
        fun fromXp(xp: Int): LevelMilestone {
            val safe = xp.coerceAtLeast(0)
            return entries.lastOrNull { safe >= it.minXp } ?: BEGINNER
        }
    }
}

data class DailyScoreBreakdown(
    val localDate: String,
    val workoutOrRestPoints: Int,
    val focusOrStudyPoints: Int,
    val threePrioritiesPoints: Int,
    val sleepRoutinePoints: Int
) {
    val totalScore: Int
        get() = workoutOrRestPoints + focusOrStudyPoints + threePrioritiesPoints + sleepRoutinePoints
}

data class XpSummary(
    val totalXp: Int = 0,
    val todayWorkoutXp: Int = 0,
    val todayTotalXp: Int = 0,
    val milestone: LevelMilestone = LevelMilestone.BEGINNER
) {
    val progressFraction: Float
        get() {
            val next = milestone.nextLevelXp ?: return 1f
            val span = (next - milestone.minXp).coerceAtLeast(1)
            return ((totalXp - milestone.minXp).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        }
}

data class NotificationPreferences(
    val workoutReminderEnabled: Boolean = false,
    val workoutHour: Int = 8,
    val workoutMinute: Int = 0,
    val restTimerEndEnabled: Boolean = true,
    val focusCompleteEnabled: Boolean = true,
    val studyReminderEnabled: Boolean = false,
    val studyHour: Int = 18,
    val studyMinute: Int = 0,
    val allowanceWarningsEnabled: Boolean = true,
    val pendingPriorityDeadlineEnabled: Boolean = false,
    val priorityHour: Int = 19,
    val priorityMinute: Int = 0,
    val bedtimeReminderEnabled: Boolean = false,
    val bedtimeHour: Int = 22,
    val bedtimeMinute: Int = 30,
    val wakeUpReminderEnabled: Boolean = false,
    val wakeHour: Int = 6,
    val wakeMinute: Int = 30,
    val dailyReflectionEnabled: Boolean = false,
    val reflectionHour: Int = 21,
    val reflectionMinute: Int = 0
)

enum class ReminderKind(
    val requestCode: Int,
    val channelId: String,
    val title: String,
    val defaultBody: String
) {
    WORKOUT(6001, "arise_reminders_channel", "Time to train", "Start a workout or mark a scheduled rest day."),
    STUDY(6002, "arise_reminders_channel", "Study check-in", "Start a focus session and stay locked in."),
    PENDING_PRIORITY(6003, "arise_reminders_channel", "Pending priorities", "You still have unfinished daily priorities or upcoming deadlines."),
    BEDTIME(6004, "arise_reminders_channel", "Bedtime routine", "Wind down for sleep and protect tomorrow's streak."),
    WAKE_UP(6005, "arise_reminders_channel", "Wake up", "New day — earn your digital freedom."),
    DAILY_REFLECTION(6006, "arise_reminders_channel", "Daily reflection", "Take a minute to log today's reflection in ARISE.")
}
