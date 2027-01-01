package com.example.notify.data

import com.example.notify.domain.TaskStatus

data class Alarms(
    val alarmId: String = "",
    val title: String = "",
    val description: String = "",
    val hour: Int = 0,
    val minute: Int = 0,
    val endHour: Int = 0,
    val endMinute: Int = 0,
    val dateDisplay: String = "",
    val endDateDisplay: String = "",
    val dInMillis: Long = 0L,
    val endDInMillis: Long = 0L,
    val groupDisp: String = "",
    val currentGroupId: String = "",
    val intervalDays: Int = 0,
    val intervalHours: Int = 0,
    val intervalMinutes: Int = 0,
    val intervalInMillis: Long = 0L,
    val startTimeInMillis: Long = 0L,
    val endTimeInMillis: Long = 0L,
    val status: String = TaskStatus.IN_PROGRESS.name,
    val assignees: List<String> = emptyList(),
    val latestRemark: String = "",
    val latestRemarkAuthor: String = "",
    val latestRemarkTimeMillis: Long = 0L,
    val createdByEmail: String = "",
    val createdAtMillis: Long = 0L,
    val isPersonal: Boolean = false
) {
    val taskStatus: TaskStatus
        get() = TaskStatus.fromWire(status)

    fun isAssignedTo(userEmail: String?): Boolean {
        if (isPersonal) return true
        if (userEmail.isNullOrBlank()) return false
        return assignees.isEmpty() || assignees.any { it.equals(userEmail.trim(), ignoreCase = true) }
    }

    fun assigneeSummary(): String {
        if (isPersonal) return "Personal (Only you)"
        return if (assignees.isEmpty()) "All Members" else assignees.joinToString(", ")
    }
}
