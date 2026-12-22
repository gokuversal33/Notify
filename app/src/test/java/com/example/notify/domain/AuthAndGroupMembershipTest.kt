package com.example.notify.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthAndGroupMembershipTest {

    @Test
    fun authValidator_rejectsMalformedEmailsShortPasswordsAndMismatchedConfirm() {
        assertNotNull(AuthInputValidator.validateLogin("qatester01gmail.com", "Pass@1234"))
        assertNotNull(AuthInputValidator.validateLogin("qa.tester01@gmail.com", ""))
        assertNull(AuthInputValidator.validateLogin("qa.tester01@gmail.com", "Pass@1234"))

        assertNotNull(
            AuthInputValidator.validateSignup("A", "new@mapua.edu.ph", "Pass@1234", "Pass@1234")
        )
        assertNotNull(
            AuthInputValidator.validateSignup("Ranzel", "new@mapua.edu.ph", "short77", "short77")
        )
        assertNotNull(
            AuthInputValidator.validateSignup("Ranzel", "new@mapua.edu.ph", "Pass@1234", "Mismatch1")
        )
        assertNull(
            AuthInputValidator.validateSignup("Ranzel", "new@mapua.edu.ph", "Pass@1234", "Pass@1234")
        )
    }

    @Test
    fun createGroup_rejectsWhitespaceOnlyNames_andInitializesCreatorMembership() {
        val blankErr = runCatching {
            GroupMembershipRulesEngine.buildNewGroup("g-1", "   ", "creator@mapua.edu.ph", "Ace")
        }.exceptionOrNull()
        assertTrue(blankErr is GroupOperationException.Validation)

        val created = GroupMembershipRulesEngine.buildNewGroup(
            groupId = "g-1",
            rawName = "  IT120P Group 4  ",
            creatorEmail = "creator@mapua.edu.ph",
            creatorUsername = "Ace"
        )
        assertEquals("IT120P Group 4", created.groupName)
        assertEquals(1L, created.memberCount)
        assertEquals(listOf("creator@mapua.edu.ph"), created.members)
        assertEquals(listOf("creator@mapua.edu.ph"), created.adminEmails)
        assertEquals(GroupMemberRole.CREATOR, created.roleFor("creator@mapua.edu.ph"))
    }

    @Test
    fun joinGroup_enforcesGroupNotFoundAlreadyMember_andIncrementsMemberCount() {
        val missingErr = runCatching {
            GroupMembershipRulesEngine.planJoinGroup(null, "INVALID-999", "m2@mapua.edu.ph")
        }.exceptionOrNull()
        assertTrue(missingErr is GroupOperationException.GroupNotFound)

        val base = GroupMembershipRulesEngine.buildNewGroup(
            groupId = "grp-4",
            rawName = "IT120P Group 4",
            creatorEmail = "m1@mapua.edu.ph",
            creatorUsername = "Ace"
        )
        val afterJoin = GroupMembershipRulesEngine.planJoinGroup(base, "grp-4", "m2@mapua.edu.ph")
        assertEquals(2L, afterJoin.memberCount)
        assertEquals(listOf("m1@mapua.edu.ph", "m2@mapua.edu.ph"), afterJoin.members)

        val dupErr = runCatching {
            GroupMembershipRulesEngine.planJoinGroup(afterJoin, "grp-4", "m2@mapua.edu.ph")
        }.exceptionOrNull()
        assertTrue(dupErr is GroupOperationException.AlreadyMember)
    }

    @Test
    fun leaveGroup_transfersCreatorToEarliestJoinedMember_andDeletesWhenSolo() {
        val g1 = GroupMembershipRulesEngine.buildNewGroup(
            groupId = "succ-1",
            rawName = "Succession Test",
            creatorEmail = "qa.tester01@mapua.edu.ph",
            creatorUsername = "Tester 1"
        )
        val g2 = GroupMembershipRulesEngine.planJoinGroup(g1, "succ-1", "qa.tester02@mapua.edu.ph")
        val g3 = GroupMembershipRulesEngine.planJoinGroup(g2, "succ-1", "qa.tester03@mapua.edu.ph")

        val successionPlan = GroupMembershipRulesEngine.planLeaveGroup(g3, "qa.tester01@mapua.edu.ph")
        assertTrue(successionPlan is LeaveGroupPlan.UpdateGroup)
        val updated = (successionPlan as LeaveGroupPlan.UpdateGroup).updatedGroup
        assertEquals(2L, updated.memberCount)
        assertEquals("qa.tester02@mapua.edu.ph", updated.creatorEmail)
        assertTrue(updated.adminEmails.contains("qa.tester02@mapua.edu.ph"))
        assertEquals(GroupMemberRole.CREATOR, updated.roleFor("qa.tester02@mapua.edu.ph"))
        assertEquals(GroupMemberRole.MEMBER, updated.roleFor("qa.tester03@mapua.edu.ph"))

        val soloGroup = GroupMembershipRulesEngine.buildNewGroup(
            groupId = "solo-1",
            rawName = "Solo Test",
            creatorEmail = "qa.tester01@mapua.edu.ph",
            creatorUsername = "Tester 1"
        )
        val soloLeave = GroupMembershipRulesEngine.planLeaveGroup(soloGroup, "qa.tester01@mapua.edu.ph")
        assertEquals(LeaveGroupPlan.DeleteEntireGroup("solo-1"), soloLeave)
    }

    @Test
    fun adminPromotionAndRemoval_restrictedStrictlyToCreator() {
        val g1 = GroupMembershipRulesEngine.buildNewGroup(
            groupId = "rbac-1",
            rawName = "RBAC Group",
            creatorEmail = "creator@mapua.edu.ph",
            creatorUsername = "Creator"
        )
        val g2 = GroupMembershipRulesEngine.planJoinGroup(g1, "rbac-1", "coofficer@mapua.edu.ph")
        val g3 = GroupMembershipRulesEngine.planJoinGroup(g2, "rbac-1", "member@mapua.edu.ph")

        val nonCreatorErr = runCatching {
            GroupMembershipRulesEngine.planSetAdminRole(g3, "member@mapua.edu.ph", "coofficer@mapua.edu.ph", true)
        }.exceptionOrNull()
        assertTrue(nonCreatorErr is GroupOperationException.PermissionDenied)

        val promoted = GroupMembershipRulesEngine.planSetAdminRole(
            existing = g3,
            actorEmail = "creator@mapua.edu.ph",
            targetEmail = "coofficer@mapua.edu.ph",
            makeAdmin = true
        )
        assertEquals(GroupMemberRole.ADMIN, promoted.roleFor("coofficer@mapua.edu.ph"))

        val afterRemove = GroupMembershipRulesEngine.planRemoveMember(
            existing = promoted,
            actorEmail = "creator@mapua.edu.ph",
            targetEmail = "member@mapua.edu.ph"
        )
        assertEquals(2L, afterRemove.memberCount)
        assertTrue(afterRemove.members.none { it == "member@mapua.edu.ph" })
    }
}
