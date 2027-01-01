package com.example.notify.domain

import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class PickerDatesTest {
    private val zones = listOf("Asia/Manila", "UTC", "America/New_York", "Pacific/Kiritimati")

    private fun midnight(zone: String, y: Int, m: Int, d: Int): Calendar =
        Calendar.getInstance(TimeZone.getTimeZone(zone)).apply { clear(); set(y, m, d) }

    private fun ymd(c: Calendar) =
        Triple(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))

    @Test
    fun newYearsDay_staysInTheSameYear_inEveryZone() {
        zones.forEach { zone ->
            val picker = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                timeInMillis = PickerDates.toPickerMillis(midnight(zone, 2027, Calendar.JANUARY, 1))
            }
            assertEquals(zone, Triple(2027, Calendar.JANUARY, 1), ymd(picker))
            assertEquals(zone, 0, picker.get(Calendar.HOUR_OF_DAY))
        }
    }

    @Test
    fun pressingOkWithoutChoosing_keepsTheSameDay_atPhoneMidnight() {
        zones.forEach { zone ->
            val today = midnight(zone, 2027, Calendar.JANUARY, 2)
            val back = PickerDates.fromPickerMillis(PickerDates.toPickerMillis(today), TimeZone.getTimeZone(zone))
            assertEquals(zone, today.timeInMillis, back.timeInMillis)
        }
    }
}
