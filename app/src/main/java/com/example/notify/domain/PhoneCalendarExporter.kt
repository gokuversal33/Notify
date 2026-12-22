package com.example.notify.domain

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import com.example.notify.data.Alarms
import java.util.Calendar
import java.util.TimeZone

data class CalendarDayCell(
    val dayOfMonth: Int,
    val dayStartMillis: Long,
    val reminders: List<Alarms>
)

data class LocalCalendarEventSpec(
    val alarmId: String,
    val customAppUri: String,
    val title: String,
    val description: String,
    val beginMillis: Long,
    val endMillis: Long
)

object CalendarMonthGridBuilder {

    fun buildMonthCells(
        year: Int,
        monthZeroBased: Int,
        allReminders: List<Alarms>
    ): Pair<Int, List<CalendarDayCell>> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val leadingEmptyOffsets = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceAtLeast(0)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

        val cells = (1..daysInMonth).map { day ->
            val dayCal = (cal.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, day)
            }
            val dayStart = dayCal.timeInMillis
            val dayEnd = dayStart + 86_400_000L - 1L
            val dueThatDay = allReminders.filter { alarm ->
                alarm.endTimeInMillis in dayStart..dayEnd
            }.sortedBy { it.endTimeInMillis }
            CalendarDayCell(
                dayOfMonth = day,
                dayStartMillis = dayStart,
                reminders = dueThatDay
            )
        }
        return leadingEmptyOffsets to cells
    }
}

object PhoneCalendarExporter {
    private const val APP_URI_PREFIX = "groupsync://alarm/"

    fun buildEventSpec(alarm: Alarms): LocalCalendarEventSpec {
        val scopePrefix = if (alarm.isPersonal) "Personal" else alarm.groupDisp.ifBlank { "Group" }
        val endMillis = alarm.endTimeInMillis.coerceAtLeast(System.currentTimeMillis())
        val beginMillis = if (alarm.startTimeInMillis in 1 until endMillis) {
            alarm.startTimeInMillis
        } else {
            (endMillis - 3_600_000L).coerceAtLeast(0L)
        }
        val summaryDesc = buildString {
            append("Status: ${alarm.taskStatus.label}\n")
            append("Assigned to: ${alarm.assigneeSummary()}\n")
            if (alarm.description.isNotBlank()) {
                append("\nNotes:\n${alarm.description}")
            }
            if (alarm.latestRemark.isNotBlank()) {
                append("\n\nLatest Remark (${alarm.latestRemarkAuthor}): ${alarm.latestRemark}")
            }
        }
        return LocalCalendarEventSpec(
            alarmId = alarm.alarmId,
            customAppUri = "$APP_URI_PREFIX${alarm.alarmId}",
            title = "[GroupSync • $scopePrefix] ${alarm.title}",
            description = summaryDesc,
            beginMillis = beginMillis,
            endMillis = endMillis
        )
    }

    fun launchSingleEventInsertIntent(context: Context, alarm: Alarms) {
        val spec = buildEventSpec(alarm)
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, spec.title)
            putExtra(CalendarContract.Events.DESCRIPTION, spec.description)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, spec.beginMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, spec.endMillis)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun syncRemindersToDeviceCalendar(context: Context, alarms: List<Alarms>): Result<Int> {
        return runCatching {
            val resolver = context.contentResolver
            val calendarId = findWritableLocalCalendarId(context)
                ?: throw IllegalStateException("No writable local phone calendar found on this device.")
            val tz = TimeZone.getDefault().id
            var syncedCount = 0

            alarms.forEach { alarm ->
                val spec = buildEventSpec(alarm)
                val values = ContentValues().apply {
                    put(CalendarContract.Events.CALENDAR_ID, calendarId)
                    put(CalendarContract.Events.TITLE, spec.title)
                    put(CalendarContract.Events.DESCRIPTION, spec.description)
                    put(CalendarContract.Events.DTSTART, spec.beginMillis)
                    put(CalendarContract.Events.DTEND, spec.endMillis)
                    put(CalendarContract.Events.EVENT_TIMEZONE, tz)
                    put(CalendarContract.Events.CUSTOM_APP_URI, spec.customAppUri)
                }

                val existingId = findExistingEventId(context, calendarId, spec.customAppUri)
                if (existingId != null) {
                    val updateUri = android.content.ContentUris.withAppendedId(
                        CalendarContract.Events.CONTENT_URI,
                        existingId
                    )
                    resolver.update(updateUri, values, null, null)
                } else {
                    resolver.insert(CalendarContract.Events.CONTENT_URI, values)
                }
                syncedCount++
            }
            syncedCount
        }
    }

    private fun findWritableLocalCalendarId(context: Context): Long? {
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.IS_PRIMARY,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL
        )
        val selection = "${CalendarContract.Calendars.VISIBLE} = 1 AND " +
            "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ${CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR}"
        context.contentResolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            projection,
            selection,
            null,
            "${CalendarContract.Calendars.IS_PRIMARY} DESC"
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                return cursor.getLong(0)
            }
        }
        return null
    }

    private fun findExistingEventId(context: Context, calendarId: Long, customUri: String): Long? {
        val projection = arrayOf(CalendarContract.Events._ID)
        val selection = "${CalendarContract.Events.CALENDAR_ID} = ? AND ${CalendarContract.Events.CUSTOM_APP_URI} = ?"
        val args = arrayOf(calendarId.toString(), customUri)
        context.contentResolver.query(
            CalendarContract.Events.CONTENT_URI,
            projection,
            selection,
            args,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                return cursor.getLong(0)
            }
        }
        return null
    }
}
