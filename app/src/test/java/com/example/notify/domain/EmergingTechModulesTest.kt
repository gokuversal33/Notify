package com.example.notify.domain

import com.example.notify.data.Alarms
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class EmergingTechModulesTest {

    @Test
    fun qrInviteCodec_encodesScannableQrMatrix_andDecodesExactInviteCode() {
        val originalGroupId = "1734872300123-492817"
        val matrix = QrInviteCodec.encodeMatrix(originalGroupId, size = 53)
        assertTrue(matrix.isNotEmpty())

        val decodedInviteCode = QrInviteCodec.decodeMatrixForVerification(matrix)
        assertEquals(originalGroupId, decodedInviteCode)
        assertEquals("raw-uid-123", QrInviteCodec.extractInviteCode("  raw-uid-123  "))
    }

    @Test
    fun calendarMonthGridBuilder_andPhoneCalendarExporter_mapDeadlinesWithoutGoogleCloudSync() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 25, 11, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val reminder = Alarms(
            alarmId = "cal-1",
            title = "Phase 3 Part 3 Submission",
            description = "Upload consolidated PDF",
            groupDisp = "IT120P Group 4",
            currentGroupId = "grp-4",
            startTimeInMillis = cal.timeInMillis - 3_600_000L,
            endTimeInMillis = cal.timeInMillis,
            status = TaskStatus.TO_REVIEW.name,
            assignees = listOf("ranzel@mapua.edu.ph")
        )

        val (_, cells) = CalendarMonthGridBuilder.buildMonthCells(
            year = 2026,
            monthZeroBased = Calendar.NOVEMBER,
            allReminders = listOf(reminder)
        )
        assertEquals(30, cells.size)
        val nov25 = cells.first { it.dayOfMonth == 25 }
        assertEquals(1, nov25.reminders.size)

        val spec = PhoneCalendarExporter.buildEventSpec(reminder)
        assertEquals("groupsync://alarm/cal-1", spec.customAppUri)
        assertTrue(spec.title.contains("IT120P Group 4"))
        assertTrue(spec.description.contains("To review"))
        assertTrue(spec.description.contains("ranzel@mapua.edu.ph"))
    }

    @Test
    fun guidanceChatbotEngine_answersRoleQrStatusCalendarPermissionAndBatteryQueries() {
        assertTrue(GuidanceChatbotEngine.faqCatalog().size >= 7)

        val qrReply = GuidanceChatbotEngine.reply("How do I scan a group QR code?")
        assertTrue(qrReply.answer.contains("QR Code"))

        val batteryReply = GuidanceChatbotEngine.reply("Xiaomi battery saver delays my alarm")
        assertEquals(GuidanceShortcutAction.OPEN_BATTERY_OPTIMIZATION, batteryReply.shortcutAction)

        val notifReply = GuidanceChatbotEngine.reply("Android 13 notification permission")
        assertEquals(GuidanceShortcutAction.OPEN_NOTIFICATION_SETTINGS, notifReply.shortcutAction)

        val calReply = GuidanceChatbotEngine.reply("Does this sync with Google Calendar?")
        assertTrue(calReply.answer.contains("NOT synchronize with Google Calendar"))

        val unknownReply = GuidanceChatbotEngine.reply("xyzzy random prompt")
        assertNotNull(unknownReply.answer)
        assertTrue(unknownReply.suggestedFollowUps.isNotEmpty())
    }
}
