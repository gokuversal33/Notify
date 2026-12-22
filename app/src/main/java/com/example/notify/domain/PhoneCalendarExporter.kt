package com.example.notify.domain

import android.content.ContentUris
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
    private const val LOCAL_CALENDAR_NAME = "GroupSync"
    private const val LOCAL_CALENDAR_COLOR = 0xFF6A1B9A.toInt()

    fun buildEventSpec(alarm: Alarms): LocalCalendarEventSpec {
        val scopePrefix = if (alarm.isPersonal) "Personal" else alarm.groupDisp.ifBlank { "Group" }
        val endMillis = if (alarm.endTimeInMillis > 0L) alarm.endTimeInMillis else System.currentTimeMillis()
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
            val calendarId = findOrCreateLocalCalendarId(context)
                ?: throw IllegalStateException("Could not create the GroupSync calendar on this device.")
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
                    val updateUri = ContentUris.withAppendedId(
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

    // The phone's primary calendar usually belongs to a Google account and syncs to the cloud.
    // The panel ruled that out, so GroupSync writes only to its own ACCOUNT_TYPE_LOCAL calendar.
    private fun findOrCreateLocalCalendarId(context: Context): Long? {
        val resolver = context.contentResolver
        resolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            arrayOf(CalendarContract.Calendars._ID),
            "${CalendarContract.Calendars.ACCOUNT_TYPE} = ? AND ${CalendarContract.Calendars.ACCOUNT_NAME} = ?",
            arrayOf(CalendarContract.ACCOUNT_TYPE_LOCAL, LOCAL_CALENDAR_NAME),
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                return cursor.getLong(0)
            }
        }

        // Android accepts new calendars only from a caller acting as the account's sync adapter.
        val insertUri = CalendarContract.Calendars.CONTENT_URI.buildUpon()
            .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
            .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_NAME, LOCAL_CALENDAR_NAME)
            .appendQueryParameter(CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
            .build()
        val values = ContentValues().apply {
            put(CalendarContract.Calendars.ACCOUNT_NAME, LOCAL_CALENDAR_NAME)
            put(CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
            put(CalendarContract.Calendars.NAME, LOCAL_CALENDAR_NAME)
            put(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, LOCAL_CALENDAR_NAME)
            put(CalendarContract.Calendars.CALENDAR_COLOR, LOCAL_CALENDAR_COLOR)
            put(CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL, CalendarContract.Calendars.CAL_ACCESS_OWNER)
            put(CalendarContract.Calendars.OWNER_ACCOUNT, LOCAL_CALENDAR_NAME)
            put(CalendarContract.Calendars.VISIBLE, 1)
            put(CalendarContract.Calendars.SYNC_EVENTS, 1)
        }
        return resolver.insert(insertUri, values)?.let { ContentUris.parseId(it) }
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
