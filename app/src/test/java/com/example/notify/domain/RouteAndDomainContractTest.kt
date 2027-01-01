package com.example.notify.domain

import com.example.notify.data.Alarms
import com.example.notify.data.Groups
import com.example.notify.navigation.Screens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteAndDomainContractTest {

    @Test
    fun routeBuilders_matchRegisteredNavigationPatterns_andPreventLowercaseCrashes() {
        val groupRoute = Screens.groupInfoRoute("grp-101")
        assertEquals("GroupInfoScreen/grp-101", groupRoute)
        assertNotEquals("groupInfoScreen/grp-101", groupRoute)
        assertTrue(Screens.GROUP_INFO_PATTERN.startsWith(Screens.ScreenGroupInfoRoute.route))

        assertEquals("GroupScreen", Screens.ScreenGroupRoute.route)
        assertNotEquals("groupScreen", Screens.ScreenGroupRoute.route)

        val alarmRoute = Screens.alarmInfoRoute("grp-101", "alm-202")
        assertEquals("AlarmInfoScreen/currentGroupId/grp-101/alarmId/alm-202", alarmRoute)
        assertTrue(Screens.ALARM_INFO_PATTERN.startsWith(Screens.ScreenAlarmInfoRoute.route))
    }

    @Test
    fun groupRoleFor_resolvesCreatorAdminAndMemberDeterministically() {
        val group = Groups(
            groupId = "it120p-group-4",
            groupName = "IT120P Group 4",
            creatorEmail = "creator@mapua.edu.ph",
            adminEmails = listOf("creator@mapua.edu.ph", "admin@mapua.edu.ph"),
            members = listOf("creator@mapua.edu.ph", "admin@mapua.edu.ph", "member@mapua.edu.ph")
        )

        assertEquals(GroupMemberRole.CREATOR, group.roleFor("creator@mapua.edu.ph"))
        assertEquals(GroupMemberRole.CREATOR, group.roleFor("CREATOR@mapua.edu.ph"))
        assertEquals(GroupMemberRole.ADMIN, group.roleFor("admin@mapua.edu.ph"))
        assertEquals(GroupMemberRole.MEMBER, group.roleFor("member@mapua.edu.ph"))
        assertEquals(GroupMemberRole.MEMBER, group.roleFor(null))
    }

    @Test
    fun statusTransitionPolicy_enforcesPanelThreeStatePermissions() {
        assertEquals(
            StatusTransitionCheck.Allowed,
            StatusTransitionPolicy.validate(
                actorRole = GroupMemberRole.MEMBER,
                isPersonal = false,
                isAssignedToActor = true,
                current = TaskStatus.IN_PROGRESS,
                target = TaskStatus.TO_REVIEW
            )
        )

        val memberCompleteAttempt = StatusTransitionPolicy.validate(
            actorRole = GroupMemberRole.MEMBER,
            isPersonal = false,
            isAssignedToActor = true,
            current = TaskStatus.TO_REVIEW,
            target = TaskStatus.COMPLETED
        )
        assertTrue(memberCompleteAttempt is StatusTransitionCheck.Denied)

        val unassignedMemberAttempt = StatusTransitionPolicy.validate(
            actorRole = GroupMemberRole.MEMBER,
            isPersonal = false,
            isAssignedToActor = false,
            current = TaskStatus.IN_PROGRESS,
            target = TaskStatus.TO_REVIEW
        )
        assertTrue(unassignedMemberAttempt is StatusTransitionCheck.Denied)

        assertEquals(
            StatusTransitionCheck.Allowed,
            StatusTransitionPolicy.validate(
                actorRole = GroupMemberRole.CREATOR,
                isPersonal = false,
                isAssignedToActor = false,
                current = TaskStatus.TO_REVIEW,
                target = TaskStatus.COMPLETED
            )
        )

        assertEquals(
            StatusTransitionCheck.Allowed,
            StatusTransitionPolicy.validate(
                actorRole = GroupMemberRole.ADMIN,
                isPersonal = false,
                isAssignedToActor = false,
                current = TaskStatus.COMPLETED,
                target = TaskStatus.IN_PROGRESS
            )
        )

        assertEquals(
            StatusTransitionCheck.Allowed,
            StatusTransitionPolicy.validate(
                actorRole = GroupMemberRole.MEMBER,
                isPersonal = true,
                isAssignedToActor = true,
                current = TaskStatus.IN_PROGRESS,
                target = TaskStatus.COMPLETED
            )
        )
    }

    @Test
    fun alarmAssigneeAndStatusHelpers_respectSpecificAndGroupWideAssignments() {
        val allMembersTask = Alarms(alarmId = "a1", title = "Defense Deck", assignees = emptyList())
        assertTrue(allMembersTask.isAssignedTo("any@mapua.edu.ph"))
        assertEquals("All Members", allMembersTask.assigneeSummary())
        assertEquals(TaskStatus.IN_PROGRESS, allMembersTask.taskStatus)

        val targetedTask = Alarms(
            alarmId = "a2",
            title = "Firestore Rules",
            status = "To review",
            assignees = listOf("aniecon@mapua.edu.ph")
        )
        assertTrue(targetedTask.isAssignedTo("aniecon@mapua.edu.ph"))
        assertFalse(targetedTask.isAssignedTo("other@mapua.edu.ph"))
        assertEquals(TaskStatus.TO_REVIEW, targetedTask.taskStatus)
    }
}
