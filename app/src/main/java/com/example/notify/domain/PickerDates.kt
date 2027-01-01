package com.example.notify.domain

import java.util.Calendar
import java.util.TimeZone

/**
 * The Material date picker reads and returns midnight in UTC, while the form uses midnight on the
 * phone. Without converting, phones ahead of UTC (like the Philippines) highlight yesterday, and
 * the form crashes on January 1 because yesterday falls outside the allowed years.
 */
object PickerDates {
    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    fun toPickerMillis(localDay: Calendar): Long = sameDayIn(utc, localDay).timeInMillis

    fun fromPickerMillis(pickerMillis: Long, phoneZone: TimeZone = TimeZone.getDefault()): Calendar {
        val pickedDay = Calendar.getInstance(utc).apply { timeInMillis = pickerMillis }
        return sameDayIn(phoneZone, pickedDay)
    }

    private fun sameDayIn(zone: TimeZone, day: Calendar): Calendar = Calendar.getInstance(zone).apply {
        clear()
        set(day.get(Calendar.YEAR), day.get(Calendar.MONTH), day.get(Calendar.DAY_OF_MONTH))
    }
}
