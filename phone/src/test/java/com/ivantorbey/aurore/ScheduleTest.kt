package com.ivantorbey.aurore

import com.ivantorbey.aurore.alarm.DayAlarm
import com.ivantorbey.aurore.alarm.nextOccurrence
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScheduleTest {
    private val paris = ZoneId.of("Europe/Paris")

    private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int) = ZonedDateTime.of(y, mo, d, h, mi, 0, 0, paris)

    private fun week(vararg on: Pair<DayOfWeek, Int>) = DayOfWeek.entries.map { day ->
        val m = on.firstOrNull { it.first == day }
        DayAlarm(day, m != null, m?.second ?: 420)
    }

    @Test
    fun noneEnabled() {
        assertNull(nextOccurrence(week(), at(2026, 12, 21, 6, 0)))
    }

    @Test
    fun laterToday() {
        // Lundi 21 décembre 2026, 6 h ; réveil lundi 7 h.
        val next = nextOccurrence(week(DayOfWeek.MONDAY to 420), at(2026, 12, 21, 6, 0))
        assertEquals(at(2026, 12, 21, 7, 0), next)
    }

    @Test
    fun alreadyPassedTodayGoesToNextWeek() {
        val next = nextOccurrence(week(DayOfWeek.MONDAY to 420), at(2026, 12, 21, 7, 0))
        assertEquals(at(2026, 12, 28, 7, 0), next)
    }

    @Test
    fun picksSoonestDay() {
        val next = nextOccurrence(
            week(DayOfWeek.WEDNESDAY to 400, DayOfWeek.TUESDAY to 480),
            at(2026, 12, 21, 23, 0),
        )
        assertEquals(at(2026, 12, 22, 8, 0), next)
    }

    @Test
    fun handlesSpringForwardGap() {
        // 29 mars 2026 (dimanche) : 2 h → 3 h à Paris. Un réveil à 2 h 30 est décalé à 3 h 30.
        val next = nextOccurrence(week(DayOfWeek.SUNDAY to 150), at(2026, 3, 29, 0, 0))
        assertEquals(ZonedDateTime.of(2026, 3, 29, 3, 30, 0, 0, paris), next)
    }
}
