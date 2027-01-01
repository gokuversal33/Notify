package com.example.notify.data

import com.example.notify.domain.GroupMemberRole

data class Groups(
    val groupId: String = "",
    val memberCount: Long = 1,
    val groupName: String = "",
    val creatorEmail: String = "",
    val creatorUsername: String = "",
    val adminEmails: List<String> = emptyList(),
    val members: List<String> = emptyList(),
    val alarms: List<String> = emptyList(),
    val activeReminderCount: Int = 0,
    val description: String = ""
) {
    fun roleFor(userEmail: String?): GroupMemberRole {
        val normalized = userEmail?.trim().orEmpty()
        if (normalized.isEmpty()) return GroupMemberRole.MEMBER
        if (creatorEmail.equals(normalized, ignoreCase = true)) return GroupMemberRole.CREATOR
        if (adminEmails.any { it.equals(normalized, ignoreCase = true) }) return GroupMemberRole.ADMIN
        return GroupMemberRole.MEMBER
    }

    fun hasMember(userEmail: String?): Boolean {
        val normalized = userEmail?.trim().orEmpty()
        return normalized.isNotEmpty() && members.any { it.equals(normalized, ignoreCase = true) }
    }

    fun summaryDescription(): String {
        return description.ifBlank {
            "Academic group project tasks, shared deadlines, and completion tracking for $groupName."
        }
    }
}

fun generateUniqueId(): String {
    val timestamp = System.currentTimeMillis()
    val randomChars = ('0'..'9')
    val randomPart = (1..6).map { randomChars.random() }.joinToString("")
    return "$timestamp-$randomPart"
}
