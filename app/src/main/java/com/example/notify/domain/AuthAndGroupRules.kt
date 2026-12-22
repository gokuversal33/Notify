package com.example.notify.domain

import com.example.notify.data.Groups

object AuthInputValidator {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun validateEmail(rawEmail: String): String? {
        val trimmed = rawEmail.trim()
        if (trimmed.isEmpty()) return "Email is required."
        if (!EMAIL_REGEX.matches(trimmed)) return "Please enter a valid email address."
        return null
    }

    fun validateLogin(email: String, password: String): String? {
        validateEmail(email)?.let { return it }
        if (password.isBlank()) return "Password is required."
        if (password.length < 6) return "Password must be at least 6 characters."
        return null
    }

    fun validateSignup(
        username: String,
        email: String,
        password: String,
        confirmPassword: String
    ): String? {
        val cleanName = username.trim()
        if (cleanName.isEmpty()) return "Username is required."
        if (cleanName.length < 2 || cleanName.length > 80) {
            return "Username must be between 2 and 80 characters."
        }
        validateEmail(email)?.let { return it }
        if (password.length < 8) return "Password must be at least 8 characters."
        if (password != confirmPassword) return "Confirm Password must match Password."
        return null
    }
}

sealed class GroupOperationException(message: String) : IllegalStateException(message) {
    class Validation(message: String) : GroupOperationException(message)
    class GroupNotFound(inviteCode: String) :
        GroupOperationException("Group not found for Invite Code: $inviteCode")
    class AlreadyMember :
        GroupOperationException("You are already a member of this group.")
    class PermissionDenied(message: String) : GroupOperationException(message)
    class Unauthenticated : GroupOperationException("User is not signed in.")
}

sealed class LeaveGroupPlan {
    data class UpdateGroup(val updatedGroup: Groups) : LeaveGroupPlan()
    data class DeleteEntireGroup(val groupId: String) : LeaveGroupPlan()
}

object GroupMembershipRulesEngine {

    fun validateGroupName(rawName: String): String {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) {
            throw GroupOperationException.Validation("Group name cannot be blank.")
        }
        if (trimmed.length < 3 || trimmed.length > 60) {
            throw GroupOperationException.Validation("Group name must be 3 to 60 characters.")
        }
        return trimmed
    }

    fun buildNewGroup(
        groupId: String,
        rawName: String,
        creatorEmail: String,
        creatorUsername: String,
        rawDescription: String = ""
    ): Groups {
        val cleanEmail = creatorEmail.trim()
        if (cleanEmail.isEmpty()) throw GroupOperationException.Unauthenticated()
        val cleanName = validateGroupName(rawName)
        return Groups(
            groupId = groupId,
            groupName = cleanName,
            memberCount = 1L,
            creatorEmail = cleanEmail,
            creatorUsername = creatorUsername.trim().ifBlank { cleanEmail.substringBefore("@") },
            adminEmails = listOf(cleanEmail),
            members = listOf(cleanEmail),
            description = rawDescription.trim()
        )
    }

    fun planJoinGroup(existing: Groups?, rawInviteCode: String, joiningEmail: String): Groups {
        val code = rawInviteCode.trim()
        if (code.isEmpty()) {
            throw GroupOperationException.Validation("Please enter a Group Invite Code.")
        }
        val cleanEmail = joiningEmail.trim()
        if (cleanEmail.isEmpty()) throw GroupOperationException.Unauthenticated()
        val group = existing ?: throw GroupOperationException.GroupNotFound(code)

        if (group.members.any { it.equals(cleanEmail, ignoreCase = true) }) {
            throw GroupOperationException.AlreadyMember()
        }

        val updatedMembers = group.members + cleanEmail
        return group.copy(
            members = updatedMembers,
            memberCount = updatedMembers.size.toLong()
        )
    }

    fun planLeaveGroup(existing: Groups?, leavingEmail: String): LeaveGroupPlan {
        val cleanEmail = leavingEmail.trim()
        if (cleanEmail.isEmpty()) throw GroupOperationException.Unauthenticated()
        val group = existing ?: throw GroupOperationException.GroupNotFound("")

        if (group.members.none { it.equals(cleanEmail, ignoreCase = true) }) {
            throw GroupOperationException.PermissionDenied("You are not a member of this group.")
        }

        val updatedMembers = group.members.filterNot { it.equals(cleanEmail, ignoreCase = true) }
        if (updatedMembers.isEmpty()) {
            return LeaveGroupPlan.DeleteEntireGroup(group.groupId)
        }

        val wasCreator = group.creatorEmail.equals(cleanEmail, ignoreCase = true)
        val nextCreator = if (wasCreator) updatedMembers.first() else group.creatorEmail
        val remainingAdmins = group.adminEmails
            .filterNot { it.equals(cleanEmail, ignoreCase = true) }
            .toMutableList()
        if (remainingAdmins.none { it.equals(nextCreator, ignoreCase = true) }) {
            remainingAdmins.add(0, nextCreator)
        }

        return LeaveGroupPlan.UpdateGroup(
            group.copy(
                members = updatedMembers,
                memberCount = updatedMembers.size.toLong(),
                creatorEmail = nextCreator,
                adminEmails = remainingAdmins.distinct()
            )
        )
    }

    fun planSetAdminRole(
        existing: Groups,
        actorEmail: String,
        targetEmail: String,
        makeAdmin: Boolean
    ): Groups {
        if (existing.roleFor(actorEmail) != GroupMemberRole.CREATOR) {
            throw GroupOperationException.PermissionDenied("Only the group Creator can change Admin roles.")
        }
        if (existing.creatorEmail.equals(targetEmail, ignoreCase = true)) {
            throw GroupOperationException.Validation("The group Creator already holds full privileges.")
        }
        if (existing.members.none { it.equals(targetEmail, ignoreCase = true) }) {
            throw GroupOperationException.Validation("Target user is not a member of this group.")
        }

        val updatedAdmins = if (makeAdmin) {
            (existing.adminEmails + targetEmail.trim()).distinct()
        } else {
            existing.adminEmails.filterNot { it.equals(targetEmail, ignoreCase = true) }
        }
        return existing.copy(adminEmails = updatedAdmins)
    }

    fun planRemoveMember(
        existing: Groups,
        actorEmail: String,
        targetEmail: String
    ): Groups {
        if (existing.roleFor(actorEmail) != GroupMemberRole.CREATOR) {
            throw GroupOperationException.PermissionDenied("Only the group Creator can remove members.")
        }
        if (existing.creatorEmail.equals(targetEmail, ignoreCase = true)) {
            throw GroupOperationException.Validation("Use Leave Group to leave as the Creator.")
        }
        val updatedMembers = existing.members.filterNot { it.equals(targetEmail, ignoreCase = true) }
        val updatedAdmins = existing.adminEmails.filterNot { it.equals(targetEmail, ignoreCase = true) }
        return existing.copy(
            members = updatedMembers,
            memberCount = updatedMembers.size.toLong(),
            adminEmails = updatedAdmins
        )
    }
}
