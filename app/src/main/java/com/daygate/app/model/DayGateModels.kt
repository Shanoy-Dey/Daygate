package com.daygate.app.model

import java.util.UUID

enum class TaskStatus {
    PENDING,
    DONE,
    CARRIED_OVER,
    MISSED
}

enum class MissReason(val label: String) {
    OVERPLANNED("Overplanned"),
    LOW_ENERGY("Low Energy"),
    UNEXPECTED("Unexpected")
}

enum class GateBadgeState(val label: String) {
    CLEARED("Gate Cleared"),
    SNOOZED("Snoozed"),
    LOCKED("Still Locked")
}

enum class AlarmIntegrationMode {
    ALARMY_SECOND,
    SYSTEM_CLOCK
}

data class TaskItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val status: TaskStatus = TaskStatus.PENDING,
    val missReason: MissReason? = null,
    val isPrivate: Boolean = false
)

data class DailyHistoryEntry(
    val date: String,
    val doneCount: Int,
    val totalCount: Int,
    val gateCleared: Boolean,
    val missReasons: List<MissReason> = emptyList()
) {
    val completionPercent: Int
        get() = if (totalCount <= 0) 100 else (doneCount * 100) / totalCount
}

data class PodMember(
    val id: String,
    val name: String,
    val initials: String,
    val gateState: GateBadgeState,
    val yesterdayPercent: Int,
    val todayTasks: List<TaskItem>,
    val nudgedToday: Boolean = false,
    val propsGiven: Boolean = false,
    val isCurrentUser: Boolean = false
)

data class StreakStats(
    val gateStreak: Int = 4,
    val executionStreak: Int = 3,
    val shields: Int = 1,
    val podCombo: Int = 3,
    val snoozesUsedThisWeek: Int = 0
)

data class UserSession(
    val isLoggedIn: Boolean = false,
    val email: String = "",
    val displayName: String = ""
)

data class InstalledAppInfo(
    val packageName: String,
    val appName: String
)
