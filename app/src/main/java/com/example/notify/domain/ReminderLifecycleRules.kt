package com.example.notify.domain

import com.example.notify.data.Alarms
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class WeeklyLoadBucket(
    val weekLabel: String,
    val weekStartMillis: Long,
    val totalTasks: Int,
    val completedTasks: Int
)

data class GroupInsightsSummary(
    val scopeLabel: String,
    val totalCount: Int,
    val inProgressCount: Int,
    val toReviewCount: Int,
    val completedCount: Int,
    val overdueOpenCount: Int,
    val completionRatePercent: Int,
    val weeklyLoadBuckets: List<WeeklyLoadBucket>
)

data class StatusUpdatePlan(
    val updatedAlarm: Alarms,
    val historyEntry: TaskHistoryEntry
)

object ReminderLifecycleRulesEngine {

    fun validateDraft(
        title: String,
        startTimeInMillis: Long,
        endTimeInMillis: Long,
        intervalInMillis: Long,
        isPersonal: Boolean,
        selectedGroupId: String
    ): String? {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return "Reminder title is required."
        if (cleanTitle.length < 2 || cleanTitle.length > 120) {
            return "Reminder title must be between 2 and 120 characters."
        }
        if (!isPersonal && selectedGroupId.trim().isEmpty()) {
            return "Please select a group for this group reminder."
        }
        if (endTimeInMillis <= startTimeInMillis) {
            return "End date and time must be after the start date and time."
        }
        if (intervalInMillis < 0L) {
            return "Alert interval cannot be negative."
        }
        return null
    }

    fun validateNewDeadline(endTimeInMillis: Long, nowMillis: Long): String? {
        if (endTimeInMillis <= nowMillis) {
            return "This deadline has already passed. Please choose a later date or time."
        }
        return null
    }

    fun buildCreationHistoryEntry(
        entryId: String,
        alarm: Alarms,
        actorEmail: String,
        actorRole: GroupMemberRole,
        nowMillis: Long
    ): TaskHistoryEntry {
        val roleLabel = if (alarm.isPersonal) "Personal" else actorRole.label
        val assigneeNote = "Assigned to: ${alarm.assigneeSummary()}"
        return TaskHistoryEntry(
            entryId = entryId,
            alarmId = alarm.alarmId,
            action = HistoryAction.CREATED.name,
            actorEmail = actorEmail.trim(),
            actorRole = roleLabel,
            previousStatus = "",
            newStatus = alarm.taskStatus.name,
            remark = assigneeNote,
            timestampMillis = nowMillis
        )
    }

    fun planStatusAndRemarkUpdate(
        existing: Alarms,
        actorEmail: String,
        actorRole: GroupMemberRole,
        targetStatus: TaskStatus,
        rawRemark: String,
        entryId: String,
        nowMillis: Long
    ): StatusUpdatePlan {
        val cleanActor = actorEmail.trim()
        if (cleanActor.isEmpty()) throw GroupOperationException.Unauthenticated()

        val check = StatusTransitionPolicy.validate(
            actorRole = actorRole,
            isPersonal = existing.isPersonal,
            isAssignedToActor = existing.isAssignedTo(cleanActor),
            current = existing.taskStatus,
            target = targetStatus
        )
        if (check is StatusTransitionCheck.Denied) {
            throw GroupOperationException.PermissionDenied(check.reason)
        }

        val cleanRemark = rawRemark.trim()
        val canAttachLeaderRemark = existing.isPersonal || actorRole.canManageReminders
        if (cleanRemark.isNotEmpty() && !canAttachLeaderRemark && targetStatus == existing.taskStatus) {
            throw GroupOperationException.PermissionDenied("Only a Creator or Admin can post leader remarks on group reminders.")
        }

        val nextRemark = when {
            cleanRemark.isNotEmpty() && canAttachLeaderRemark -> cleanRemark
            else -> existing.latestRemark
        }
        val nextRemarkAuthor = when {
            cleanRemark.isNotEmpty() && canAttachLeaderRemark -> cleanActor
            else -> existing.latestRemarkAuthor
        }
        val nextRemarkTime = when {
            cleanRemark.isNotEmpty() && canAttachLeaderRemark -> nowMillis
            else -> existing.latestRemarkTimeMillis
        }

        val action = if (targetStatus != existing.taskStatus) {
            HistoryAction.STATUS_CHANGED
        } else {
            HistoryAction.REMARK_ADDED
        }

        val updatedAlarm = existing.copy(
            status = targetStatus.name,
            latestRemark = nextRemark,
            latestRemarkAuthor = nextRemarkAuthor,
            latestRemarkTimeMillis = nextRemarkTime
        )

        val historyEntry = TaskHistoryEntry(
            entryId = entryId,
            alarmId = existing.alarmId,
            action = action.name,
            actorEmail = cleanActor,
            actorRole = if (existing.isPersonal) "Personal" else actorRole.label,
            previousStatus = existing.taskStatus.name,
            newStatus = targetStatus.name,
            remark = cleanRemark,
            timestampMillis = nowMillis
        )

        return StatusUpdatePlan(updatedAlarm = updatedAlarm, historyEntry = historyEntry)
    }

    fun computeGroupInsights(
        scopeLabel: String,
        reminders: List<Alarms>,
        nowMillis: Long
    ): GroupInsightsSummary {
        val groupOnly = reminders.filterNot { it.isPersonal }
        val total = groupOnly.size
        val inProgress = groupOnly.count { it.taskStatus == TaskStatus.IN_PROGRESS }
        val toReview = groupOnly.count { it.taskStatus == TaskStatus.TO_REVIEW }
        val completed = groupOnly.count { it.taskStatus == TaskStatus.COMPLETED }
        val overdueOpen = groupOnly.count {
            it.taskStatus != TaskStatus.COMPLETED && it.endTimeInMillis in 1 until nowMillis
        }
        val completionPct = if (total == 0) 0 else ((completed * 100.0) / total).toInt()

        val formatter = SimpleDateFormat("MMM d", Locale.US)
        val bucketsMap = linkedMapOf<Long, MutableList<Alarms>>()
        groupOnly.sortedBy { it.endTimeInMillis }.forEach { item ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = item.endTimeInMillis
                firstDayOfWeek = Calendar.MONDAY
                set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val weekStart = cal.timeInMillis
            bucketsMap.getOrPut(weekStart) { mutableListOf() }.add(item)
        }

        val buckets = bucketsMap.entries.map { (weekStart, list) ->
            val weekEnd = weekStart + (6L * 24L * 60L * 60L * 1000L)
            val label = "${formatter.format(Date(weekStart))} – ${formatter.format(Date(weekEnd))}"
            WeeklyLoadBucket(
                weekLabel = label,
                weekStartMillis = weekStart,
                totalTasks = list.size,
                completedTasks = list.count { it.taskStatus == TaskStatus.COMPLETED }
            )
        }

        return GroupInsightsSummary(
            scopeLabel = scopeLabel,
            totalCount = total,
            inProgressCount = inProgress,
            toReviewCount = toReview,
            completedCount = completed,
            overdueOpenCount = overdueOpen,
            completionRatePercent = completionPct,
            weeklyLoadBuckets = buckets
        )
    }
}
