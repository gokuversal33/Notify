package com.example.notify.domain

object FirestoreSchema {
    const val USERS = "users"
    const val GROUPS = "groups"
    const val ALARMS = "Alarms"
    const val HISTORY = "history"
    const val PERSONAL_REMINDERS = "personalReminders"

    const val FIELD_GROUP_ID = "groupId"
    const val FIELD_GROUP_NAME = "groupName"
    const val FIELD_MEMBER_COUNT = "memberCount"
    const val FIELD_CREATOR_EMAIL = "creatorEmail"
    const val FIELD_CREATOR_USERNAME = "creatorUsername"
    const val FIELD_ADMIN_EMAILS = "adminEmails"
    const val FIELD_MEMBERS = "members"
}

enum class GroupMemberRole(val label: String) {
    CREATOR("Creator"),
    ADMIN("Admin"),
    MEMBER("Member");

    val canManageReminders: Boolean
        get() = this == CREATOR || this == ADMIN

    val canManageMembers: Boolean
        get() = this == CREATOR
}

enum class TaskStatus(val label: String) {
    IN_PROGRESS("In progress"),
    TO_REVIEW("To review"),
    COMPLETED("Completed");

    companion object {
        fun fromWire(raw: String?): TaskStatus {
            if (raw.isNullOrBlank()) return IN_PROGRESS
            return entries.firstOrNull {
                it.name.equals(raw.trim(), ignoreCase = true) ||
                    it.label.equals(raw.trim(), ignoreCase = true)
            } ?: IN_PROGRESS
        }
    }
}

sealed class StatusTransitionCheck {
    data object Allowed : StatusTransitionCheck()
    data class Denied(val reason: String) : StatusTransitionCheck()
}

object StatusTransitionPolicy {
    fun validate(
        actorRole: GroupMemberRole,
        isPersonal: Boolean,
        isAssignedToActor: Boolean,
        current: TaskStatus,
        target: TaskStatus
    ): StatusTransitionCheck {
        if (isPersonal) return StatusTransitionCheck.Allowed
        if (actorRole.canManageReminders) return StatusTransitionCheck.Allowed

        if (!isAssignedToActor) {
            return StatusTransitionCheck.Denied("Only assigned members or the Creator/Admin can update this reminder's status.")
        }

        val memberAllowed = (current == TaskStatus.IN_PROGRESS && target == TaskStatus.TO_REVIEW) ||
            (current == TaskStatus.TO_REVIEW && target == TaskStatus.IN_PROGRESS) ||
            (current == target)

        return if (memberAllowed) {
            StatusTransitionCheck.Allowed
        } else {
            StatusTransitionCheck.Denied("Members can submit tasks for review; a Creator or Admin marks tasks Completed.")
        }
    }
}

enum class HistoryAction(val label: String) {
    CREATED("Created reminder"),
    STATUS_CHANGED("Updated status"),
    REMARK_ADDED("Added remark"),
    EDITED("Edited reminder")
}

data class TaskHistoryEntry(
    val entryId: String = "",
    val alarmId: String = "",
    val action: String = HistoryAction.CREATED.name,
    val actorEmail: String = "",
    val actorRole: String = GroupMemberRole.MEMBER.label,
    val previousStatus: String = "",
    val newStatus: String = TaskStatus.IN_PROGRESS.name,
    val remark: String = "",
    val timestampMillis: Long = 0L
)
