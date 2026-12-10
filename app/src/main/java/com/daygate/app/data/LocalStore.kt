package com.daygate.app.data

import android.content.Context
import com.daygate.app.model.DailyHistoryEntry
import com.daygate.app.model.GateBadgeState
import com.daygate.app.model.MissReason
import com.daygate.app.model.PodMember
import com.daygate.app.model.StreakStats
import com.daygate.app.model.TaskItem
import com.daygate.app.model.TaskStatus
import com.daygate.app.model.UserSession
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime

class LocalStore(context: Context) {
    private val prefs = context.getSharedPreferences("daygate_local_store", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_LOGGED_IN = "logged_in"
        private const val KEY_EMAIL = "user_email"
        private const val KEY_NAME = "user_name"
        private const val KEY_LAST_CLEARED_DATE = "last_cleared_date"
        private const val KEY_YESTERDAY_TASKS = "yesterday_tasks"
        private const val KEY_TODAY_TASKS = "today_tasks"
        private const val KEY_STREAKS = "streak_stats"
        private const val KEY_SNOOZE_UNTIL = "snooze_until"
        private const val KEY_GATED_PACKAGES = "gated_packages"
        private const val KEY_POD_MEMBERS = "pod_members"
        private const val KEY_POD_CODE = "pod_code"
        private const val KEY_HISTORY = "daily_history"
        private const val KEY_FORCE_SIMULATE = "force_simulate_gate"
        private const val KEY_ARMED_ALARM = "armed_for_next_alarm"
        private const val KEY_WINDOW_START_HOUR = "window_start_hour"
        private const val KEY_WINDOW_END_HOUR = "window_end_hour"

        val DEFAULT_GATED_APPS = mapOf(
            "com.google.android.youtube" to "YouTube",
            "com.instagram.android" to "Instagram",
            "com.twitter.android" to "X (Twitter)",
            "com.reddit.frontpage" to "Reddit",
            "com.android.chrome" to "Chrome"
        )
    }

    init {
        if (!prefs.contains(KEY_YESTERDAY_TASKS)) {
            seedDemoData()
        }
    }

    private fun seedDemoData() {
        val sampleYesterday = listOf(
            TaskItem(title = "Finish 25 physics MCQs", status = TaskStatus.PENDING),
            TaskItem(title = "30 min evening run", status = TaskStatus.PENDING),
            TaskItem(title = "Revise organic chemistry notes", status = TaskStatus.PENDING)
        )
        saveYesterdayTasks(sampleYesterday)
        saveTodayTasks(emptyList())
        saveStreaks(StreakStats(gateStreak = 4, executionStreak = 3, shields = 1, podCombo = 3))
        saveGatedPackages(DEFAULT_GATED_APPS.keys)
        prefs.edit()
            .putString(KEY_POD_CODE, "DG-742")
            .putBoolean(KEY_ARMED_ALARM, true)
            .apply()
        seedPodMembers()
        seedHistory()
    }

    private fun seedHistory() {
        val today = LocalDate.now()
        val entries = listOf(
            DailyHistoryEntry(today.minusDays(6).toString(), 3, 4, true, listOf(MissReason.OVERPLANNED)),
            DailyHistoryEntry(today.minusDays(5).toString(), 4, 4, true, emptyList()),
            DailyHistoryEntry(today.minusDays(4).toString(), 2, 5, true, listOf(MissReason.LOW_ENERGY, MissReason.OVERPLANNED)),
            DailyHistoryEntry(today.minusDays(3).toString(), 3, 3, true, emptyList()),
            DailyHistoryEntry(today.minusDays(2).toString(), 4, 5, true, listOf(MissReason.UNEXPECTED)),
            DailyHistoryEntry(today.minusDays(1).toString(), 3, 4, true, listOf(MissReason.LOW_ENERGY))
        )
        saveHistory(entries)
    }

    private fun seedPodMembers() {
        val members = listOf(
            PodMember(
                id = "aarav",
                name = "Aarav",
                initials = "AA",
                gateState = GateBadgeState.CLEARED,
                yesterdayPercent = 100,
                todayTasks = listOf(
                    TaskItem(title = "Solve 2 mock papers", status = TaskStatus.DONE),
                    TaskItem(title = "Gym push day", status = TaskStatus.PENDING),
                    TaskItem(title = "Journal before bed", status = TaskStatus.PENDING, isPrivate = true)
                )
            ),
            PodMember(
                id = "meera",
                name = "Meera",
                initials = "ME",
                gateState = GateBadgeState.LOCKED,
                yesterdayPercent = 67,
                todayTasks = emptyList()
            ),
            PodMember(
                id = "rohan",
                name = "Rohan",
                initials = "RO",
                gateState = GateBadgeState.SNOOZED,
                yesterdayPercent = 75,
                todayTasks = listOf(
                    TaskItem(title = "Read 20 pages", status = TaskStatus.PENDING)
                )
            )
        )
        savePodMembers(members)
    }

    // --- Auth ---
    fun getSession(): UserSession {
        return UserSession(
            isLoggedIn = prefs.getBoolean(KEY_LOGGED_IN, false),
            email = prefs.getString(KEY_EMAIL, "") ?: "",
            displayName = prefs.getString(KEY_NAME, "") ?: ""
        )
    }

    fun login(email: String) {
        val cleanName = email.substringBefore("@")
            .replace(".", " ")
            .replace("_", " ")
            .split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
            .ifBlank { "You" }
        prefs.edit()
            .putBoolean(KEY_LOGGED_IN, true)
            .putString(KEY_EMAIL, email.trim())
            .putString(KEY_NAME, cleanName)
            .apply()
    }

    fun logout() {
        prefs.edit().putBoolean(KEY_LOGGED_IN, false).apply()
    }

    // --- Morning Window & Alarmy Arming ---
    fun getWindowStartHour(): Int = prefs.getInt(KEY_WINDOW_START_HOUR, 5)
    fun getWindowEndHour(): Int = prefs.getInt(KEY_WINDOW_END_HOUR, 13)

    fun setMorningWindow(startHour: Int, endHour: Int) {
        prefs.edit()
            .putInt(KEY_WINDOW_START_HOUR, startHour.coerceIn(0, 23))
            .putInt(KEY_WINDOW_END_HOUR, endHour.coerceIn(1, 23))
            .apply()
    }

    fun isArmedForNextAlarm(): Boolean = prefs.getBoolean(KEY_ARMED_ALARM, true)

    fun setArmedForNextAlarm(armed: Boolean) {
        prefs.edit().putBoolean(KEY_ARMED_ALARM, armed).apply()
        if (armed) {
            triggerSimulatedMorningGate()
        }
    }

    fun isWithinMorningWindow(): Boolean {
        if (prefs.getBoolean(KEY_FORCE_SIMULATE, false) || isArmedForNextAlarm()) return true
        val hour = LocalTime.now().hour
        val start = getWindowStartHour()
        val end = getWindowEndHour()
        return if (start <= end) hour in start..end else (hour >= start || hour <= end)
    }

    // --- Morning Gate State ---
    fun isMorningGateClearedToday(): Boolean {
        val today = LocalDate.now().toString()
        val cleared = prefs.getString(KEY_LAST_CLEARED_DATE, "") == today
        val forced = prefs.getBoolean(KEY_FORCE_SIMULATE, false)
        return cleared && !forced
    }

    fun isSnoozedNow(): Boolean {
        val until = prefs.getLong(KEY_SNOOZE_UNTIL, 0L)
        return System.currentTimeMillis() < until
    }

    fun getSnoozeRemainingMinutes(): Int {
        val diff = prefs.getLong(KEY_SNOOZE_UNTIL, 0L) - System.currentTimeMillis()
        return if (diff > 0) ((diff / 60000L) + 1).toInt() else 0
    }

    fun activateEmergencySnooze(): Boolean {
        val stats = getStreaks()
        if (stats.snoozesUsedThisWeek >= 1) return false
        val fifteenMinutes = 15 * 60 * 1000L
        prefs.edit()
            .putLong(KEY_SNOOZE_UNTIL, System.currentTimeMillis() + fifteenMinutes)
            .putBoolean(KEY_FORCE_SIMULATE, false)
            .putBoolean(KEY_ARMED_ALARM, false)
            .apply()
        saveStreaks(stats.copy(snoozesUsedThisWeek = stats.snoozesUsedThisWeek + 1))
        return true
    }

    fun triggerSimulatedMorningGate() {
        val currentToday = getTodayTasks()
        if (currentToday.isNotEmpty()) {
            saveYesterdayTasks(currentToday.map { it.copy(status = TaskStatus.PENDING, missReason = null) })
            saveTodayTasks(emptyList())
        } else if (getYesterdayTasks().all { it.status != TaskStatus.PENDING }) {
            saveYesterdayTasks(
                listOf(
                    TaskItem(title = "Finish 25 physics MCQs", status = TaskStatus.PENDING),
                    TaskItem(title = "30 min evening run", status = TaskStatus.PENDING),
                    TaskItem(title = "Revise organic chemistry notes", status = TaskStatus.PENDING)
                )
            )
        }
        prefs.edit()
            .putLong(KEY_SNOOZE_UNTIL, 0L)
            .putBoolean(KEY_FORCE_SIMULATE, true)
            .apply()
    }

    fun completeMorningGate(reviewedYesterday: List<TaskItem>, committedToday: List<TaskItem>) {
        saveYesterdayTasks(reviewedYesterday)
        saveTodayTasks(committedToday)

        val doneCount = reviewedYesterday.count { it.status == TaskStatus.DONE }
        val totalCount = reviewedYesterday.size.coerceAtLeast(1)
        val pct = (doneCount * 100) / totalCount
        val reasons = reviewedYesterday.mapNotNull { it.missReason }

        val yesterdayDate = LocalDate.now().minusDays(1).toString()
        val history = getHistory().filterNot { it.date == yesterdayDate }.toMutableList()
        history.add(
            DailyHistoryEntry(
                date = yesterdayDate,
                doneCount = doneCount,
                totalCount = reviewedYesterday.size,
                gateCleared = true,
                missReasons = reasons
            )
        )
        saveHistory(history.takeLast(14))

        val prev = getStreaks()
        val newGateStreak = prev.gateStreak + 1
        val newExecStreak = if (pct >= 70) prev.executionStreak + 1 else 0
        val earnedShield = if (newGateStreak % 7 == 0 && prev.shields < 2) 1 else 0

        saveStreaks(
            prev.copy(
                gateStreak = newGateStreak,
                executionStreak = newExecStreak,
                shields = prev.shields + earnedShield
            )
        )

        prefs.edit()
            .putString(KEY_LAST_CLEARED_DATE, LocalDate.now().toString())
            .putLong(KEY_SNOOZE_UNTIL, 0L)
            .putBoolean(KEY_FORCE_SIMULATE, false)
            .putBoolean(KEY_ARMED_ALARM, false)
            .apply()
    }

    // --- Tasks ---
    fun getYesterdayTasks(): List<TaskItem> = decodeTasks(prefs.getString(KEY_YESTERDAY_TASKS, "[]") ?: "[]")

    fun saveYesterdayTasks(tasks: List<TaskItem>) {
        prefs.edit().putString(KEY_YESTERDAY_TASKS, encodeTasks(tasks)).apply()
    }

    fun getTodayTasks(): List<TaskItem> = decodeTasks(prefs.getString(KEY_TODAY_TASKS, "[]") ?: "[]")

    fun saveTodayTasks(tasks: List<TaskItem>) {
        prefs.edit().putString(KEY_TODAY_TASKS, encodeTasks(tasks)).apply()
    }

    fun addTodayTask(title: String) {
        val clean = title.trim()
        if (clean.isBlank()) return
        val list = getTodayTasks().toMutableList()
        list.add(TaskItem(title = clean))
        saveTodayTasks(list)
    }

    // --- History ---
    fun getHistory(): List<DailyHistoryEntry> {
        val raw = prefs.getString(KEY_HISTORY, "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                val reasonsArr = obj.optJSONArray("missReasons") ?: JSONArray()
                val reasons = (0 until reasonsArr.length()).mapNotNull { idx ->
                    runCatching { MissReason.valueOf(reasonsArr.getString(idx)) }.getOrNull()
                }
                DailyHistoryEntry(
                    date = obj.getString("date"),
                    doneCount = obj.getInt("doneCount"),
                    totalCount = obj.getInt("totalCount"),
                    gateCleared = obj.optBoolean("gateCleared", true),
                    missReasons = reasons
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveHistory(entries: List<DailyHistoryEntry>) {
        val arr = JSONArray()
        entries.forEach { e ->
            val rArr = JSONArray()
            e.missReasons.forEach { rArr.put(it.name) }
            arr.put(JSONObject().apply {
                put("date", e.date)
                put("doneCount", e.doneCount)
                put("totalCount", e.totalCount)
                put("gateCleared", e.gateCleared)
                put("missReasons", rArr)
            })
        }
        prefs.edit().putString(KEY_HISTORY, arr.toString()).apply()
    }

    // --- Streaks ---
    fun getStreaks(): StreakStats {
        val raw = prefs.getString(KEY_STREAKS, null) ?: return StreakStats()
        return try {
            val obj = JSONObject(raw)
            StreakStats(
                gateStreak = obj.optInt("gateStreak", 4),
                executionStreak = obj.optInt("executionStreak", 3),
                shields = obj.optInt("shields", 1),
                podCombo = obj.optInt("podCombo", 3),
                snoozesUsedThisWeek = obj.optInt("snoozesUsedThisWeek", 0)
            )
        } catch (_: Exception) {
            StreakStats()
        }
    }

    fun saveStreaks(stats: StreakStats) {
        val obj = JSONObject().apply {
            put("gateStreak", stats.gateStreak)
            put("executionStreak", stats.executionStreak)
            put("shields", stats.shields)
            put("podCombo", stats.podCombo)
            put("snoozesUsedThisWeek", stats.snoozesUsedThisWeek)
        }
        prefs.edit().putString(KEY_STREAKS, obj.toString()).apply()
    }

    // --- Gated Apps ---
    fun getGatedPackages(): Set<String> {
        return prefs.getStringSet(KEY_GATED_PACKAGES, DEFAULT_GATED_APPS.keys) ?: DEFAULT_GATED_APPS.keys
    }

    fun saveGatedPackages(packages: Set<String>) {
        prefs.edit().putStringSet(KEY_GATED_PACKAGES, packages).apply()
    }

    // --- Pod ---
    fun getPodCode(): String = prefs.getString(KEY_POD_CODE, "DG-742") ?: "DG-742"

    fun getPodMembersWithSelf(): List<PodMember> {
        val session = getSession()
        val selfName = session.displayName.ifBlank { "You" }
        val initials = selfName.split(" ").filter { it.isNotBlank() }.take(2)
            .joinToString("") { it.first().uppercase() }.ifBlank { "YO" }

        val yesterday = getYesterdayTasks()
        val yPct = if (yesterday.isEmpty()) 100 else {
            (yesterday.count { it.status == TaskStatus.DONE } * 100) / yesterday.size
        }

        val selfState = when {
            isMorningGateClearedToday() -> GateBadgeState.CLEARED
            isSnoozedNow() -> GateBadgeState.SNOOZED
            else -> GateBadgeState.LOCKED
        }

        val selfMember = PodMember(
            id = "self",
            name = "$selfName (You)",
            initials = initials,
            gateState = selfState,
            yesterdayPercent = yPct,
            todayTasks = getTodayTasks(),
            isCurrentUser = true
        )

        val others = decodePodMembers(prefs.getString(KEY_POD_MEMBERS, "[]") ?: "[]")
        return listOf(selfMember) + others
    }

    fun addLocalPodMember(name: String) {
        val clean = name.trim()
        if (clean.isBlank()) return
        val initials = clean.split(" ").filter { it.isNotBlank() }.take(2)
            .joinToString("") { it.first().uppercase() }.ifBlank { "TM" }
        val others = decodePodMembers(prefs.getString(KEY_POD_MEMBERS, "[]") ?: "[]").toMutableList()
        others.add(
            PodMember(
                id = "member_${System.currentTimeMillis()}",
                name = clean,
                initials = initials,
                gateState = GateBadgeState.LOCKED,
                yesterdayPercent = 80,
                todayTasks = emptyList()
            )
        )
        savePodMembers(others)
    }

    fun nudgePodMember(memberId: String) {
        val others = decodePodMembers(prefs.getString(KEY_POD_MEMBERS, "[]") ?: "[]").map {
            if (it.id == memberId) it.copy(nudgedToday = true) else it
        }
        savePodMembers(others)
    }

    fun givePropsPodMember(memberId: String) {
        val others = decodePodMembers(prefs.getString(KEY_POD_MEMBERS, "[]") ?: "[]").map {
            if (it.id == memberId) it.copy(propsGiven = true) else it
        }
        savePodMembers(others)
    }

    private fun savePodMembers(members: List<PodMember>) {
        val arr = JSONArray()
        members.forEach { m ->
            val obj = JSONObject().apply {
                put("id", m.id)
                put("name", m.name)
                put("initials", m.initials)
                put("gateState", m.gateState.name)
                put("yesterdayPercent", m.yesterdayPercent)
                put("todayTasks", JSONArray(encodeTasks(m.todayTasks)))
                put("nudgedToday", m.nudgedToday)
                put("propsGiven", m.propsGiven)
            }
            arr.put(obj)
        }
        prefs.edit().putString(KEY_POD_MEMBERS, arr.toString()).apply()
    }

    private fun decodePodMembers(raw: String): List<PodMember> {
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                PodMember(
                    id = obj.getString("id"),
                    name = obj.getString("name"),
                    initials = obj.getString("initials"),
                    gateState = GateBadgeState.valueOf(obj.getString("gateState")),
                    yesterdayPercent = obj.getInt("yesterdayPercent"),
                    todayTasks = decodeTasks(obj.getJSONArray("todayTasks").toString()),
                    nudgedToday = obj.optBoolean("nudgedToday", false),
                    propsGiven = obj.optBoolean("propsGiven", false)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeTasks(tasks: List<TaskItem>): String {
        val arr = JSONArray()
        tasks.forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("title", t.title)
                put("status", t.status.name)
                put("missReason", t.missReason?.name ?: "")
                put("isPrivate", t.isPrivate)
            })
        }
        return arr.toString()
    }

    private fun decodeTasks(raw: String): List<TaskItem> {
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                val reasonStr = obj.optString("missReason", "")
                TaskItem(
                    id = obj.getString("id"),
                    title = obj.getString("title"),
                    status = TaskStatus.valueOf(obj.getString("status")),
                    missReason = if (reasonStr.isNotBlank()) MissReason.valueOf(reasonStr) else null,
                    isPrivate = obj.optBoolean("isPrivate", false)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
