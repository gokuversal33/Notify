package com.example.notify.domain

import com.example.notify.data.Alarms
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderLifecycleRulesTest {

    @Test
    fun validateDraft_rejectsBlankTitleSameTimestamp_andMissingGroupOnGroupTasks() {
        assertNotNull(
            ReminderLifecycleRulesEngine.validateDraft(
                title = "   ",
                startTimeInMillis = 1_000L,
                endTimeInMillis = 5_000L,
                intervalInMillis = 0L,
                isPersonal = false,
                selectedGroupId = "grp-1"
            )
        )
        assertNotNull(
            ReminderLifecycleRulesEngine.validateDraft(
                title = "Final Demo",
                startTimeInMillis = 5_000L,
                endTimeInMillis = 5_000L,
                intervalInMillis = 0L,
                isPersonal = false,
                selectedGroupId = "grp-1"
            )
        )
        assertNotNull(
            ReminderLifecycleRulesEngine.validateDraft(
                title = "Final Demo",
                startTimeInMillis = 1_000L,
                endTimeInMillis = 5_000L,
                intervalInMillis = 0L,
                isPersonal = false,
                selectedGroupId = ""
            )
        )
        assertNull(
            ReminderLifecycleRulesEngine.validateDraft(
                title = "Private Study Block",
                startTimeInMillis = 1_000L,
                endTimeInMillis = 5_000L,
                intervalInMillis = 0L,
                isPersonal = true,
                selectedGroupId = ""
            )
        )
    }

    @Test
    fun planStatusAndRemarkUpdate_recordsHistoryAndEnforcesCreatorRemarks() {
        val base = Alarms(
            alarmId = "task-101",
            title = "API Diagram",
            currentGroupId = "grp-4",
            status = TaskStatus.IN_PROGRESS.name,
            assignees = listOf("aniecon@mapua.edu.ph")
        )

        val memberToReview = ReminderLifecycleRulesEngine.planStatusAndRemarkUpdate(
            existing = base,
            actorEmail = "aniecon@mapua.edu.ph",
            actorRole = GroupMemberRole.MEMBER,
            targetStatus = TaskStatus.TO_REVIEW,
            rawRemark = "Uploaded diagram draft",
            entryId = "h-1",
            nowMillis = 10_000L
        )
        assertEquals(TaskStatus.TO_REVIEW, memberToReview.updatedAlarm.taskStatus)
        assertEquals("", memberToReview.updatedAlarm.latestRemark)
        assertEquals(HistoryAction.STATUS_CHANGED.name, memberToReview.historyEntry.action)
        assertEquals("Uploaded diagram draft", memberToReview.historyEntry.remark)

        val memberCompleteErr = runCatching {
            ReminderLifecycleRulesEngine.planStatusAndRemarkUpdate(
                existing = memberToReview.updatedAlarm,
                actorEmail = "aniecon@mapua.edu.ph",
                actorRole = GroupMemberRole.MEMBER,
                targetStatus = TaskStatus.COMPLETED,
                rawRemark = "Done",
                entryId = "h-2",
                nowMillis = 15_000L
            )
        }.exceptionOrNull()
        assertTrue(memberCompleteErr is GroupOperationException.PermissionDenied)

        val creatorApproval = ReminderLifecycleRulesEngine.planStatusAndRemarkUpdate(
            existing = memberToReview.updatedAlarm,
            actorEmail = "ace@mapua.edu.ph",
            actorRole = GroupMemberRole.CREATOR,
            targetStatus = TaskStatus.COMPLETED,
            rawRemark = "Verified against Section 7 rubric — approved!",
            entryId = "h-3",
            nowMillis = 20_000L
        )
        assertEquals(TaskStatus.COMPLETED, creatorApproval.updatedAlarm.taskStatus)
        assertEquals("Verified against Section 7 rubric — approved!", creatorApproval.updatedAlarm.latestRemark)
        assertEquals("ace@mapua.edu.ph", creatorApproval.updatedAlarm.latestRemarkAuthor)
        assertEquals("Creator", creatorApproval.historyEntry.actorRole)
    }

    @Test
    fun computeGroupInsights_excludesPersonalReminders_andPreservesOverduePastTasks() {
        val now = 1_000_000_000L
        val tasks = listOf(
            Alarms(
                alarmId = "g1",
                title = "ERD Diagram",
                status = TaskStatus.COMPLETED.name,
                endTimeInMillis = now - 50_000L,
                isPersonal = false
            ),
            Alarms(
                alarmId = "g2",
                title = "QR Scanner",
                status = TaskStatus.TO_REVIEW.name,
                endTimeInMillis = now + 86_400_000L,
                isPersonal = false
            ),
            Alarms(
                alarmId = "g3",
                title = "Overdue Wireframe",
                status = TaskStatus.IN_PROGRESS.name,
                endTimeInMillis = now - 10_000L,
                isPersonal = false
            ),
            Alarms(
                alarmId = "p1",
                title = "Buy Notebook",
                status = TaskStatus.COMPLETED.name,
                endTimeInMillis = now + 5_000L,
                isPersonal = true
            )
        )

        val summary = ReminderLifecycleRulesEngine.computeGroupInsights("IT120P Group 4", tasks, now)
        assertEquals(3, summary.totalCount)
        assertEquals(1, summary.completedCount)
        assertEquals(1, summary.toReviewCount)
        assertEquals(1, summary.inProgressCount)
        assertEquals(1, summary.overdueOpenCount)
        assertEquals(33, summary.completionRatePercent)
        assertTrue(summary.weeklyLoadBuckets.isNotEmpty())
    }

    @Test
    fun validateNewDeadline_rejectsPastAndCurrentTime_andAllowsFuture() {
        val now = 1_000_000L
        assertNotNull(ReminderLifecycleRulesEngine.validateNewDeadline(endTimeInMillis = now - 1L, nowMillis = now))
        assertNotNull(ReminderLifecycleRulesEngine.validateNewDeadline(endTimeInMillis = now, nowMillis = now))
        assertNull(ReminderLifecycleRulesEngine.validateNewDeadline(endTimeInMillis = now + 1L, nowMillis = now))
    }
}
