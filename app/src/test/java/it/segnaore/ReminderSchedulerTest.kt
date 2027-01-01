package it.segnaore

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderSchedulerTest {
    private val weekdays = setOf(
        DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY
    )

    private fun next(from: String, days: Set<DayOfWeek> = weekdays): String =
        ReminderScheduler.nextTrigger(
            ZonedDateTime.parse("$from:00+01:00[Europe/Rome]").withZoneSameLocal(ZoneId.of("Europe/Rome")),
            18, 0, days
        ).toLocalDateTime().toString()

    @Test fun normalDays() {
        assertEquals("2027-01-04T18:00", next("2027-01-04T09:00"))
        assertEquals("2027-01-05T18:00", next("2027-01-04T18:00"))
        assertEquals("2027-01-11T18:00", next("2027-01-08T19:00"))
    }

    @Test fun skipsNationalHolidays() {
        assertEquals("2027-01-04T18:00", next("2027-01-01T09:00")) // Capodanno, venerdì
        assertEquals("2027-01-07T18:00", next("2027-01-05T19:00")) // Epifania
        assertEquals("2027-03-30T18:00", next("2027-03-26T19:00")) // Pasquetta
        assertEquals("2027-10-05T18:00", next("2027-10-01T19:00")) // San Francesco, lunedì
    }

    @Test fun skipsHolidaysInConsecutiveWeeks() {
        // venerdì 25/12/2026 e venerdì 1/1/2027
        assertEquals("2027-01-08T18:00", next("2026-12-18T19:00", setOf(DayOfWeek.FRIDAY)))
    }

    @Test fun holidays() {
        listOf(
            "2027-01-01", "2027-01-06", "2027-03-28", "2027-03-29", "2027-04-25", "2027-05-01", "2027-06-02",
            "2027-08-15", "2027-10-04", "2027-11-01", "2027-12-08", "2027-12-25", "2027-12-26"
        ).forEach { assertTrue(it, WorkCalc.isHoliday(LocalDate.parse(it))) }
        assertFalse(WorkCalc.isHoliday(LocalDate.parse("2025-10-04")))
        assertFalse(WorkCalc.isHoliday(LocalDate.parse("2027-12-24")))
    }
}
