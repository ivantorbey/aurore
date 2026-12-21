package com.ivantorbey.aurore.alarm

import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime

/** Réveil d'un jour de la semaine. [minuteOfDay] : 0..1439. */
data class DayAlarm(
    val day: DayOfWeek,
    val enabled: Boolean,
    val minuteOfDay: Int,
) {
    val hour: Int get() = minuteOfDay / 60
    val minute: Int get() = minuteOfDay % 60
}

/**
 * Prochain déclenchement strictement après [now] parmi les jours activés, ou null si aucun.
 * Fonction pure (testable sans Android). Les changements d'heure sont gérés par ZonedDateTime :
 * une heure qui n'existe pas (passage à l'heure d'été) est décalée vers l'avant.
 */
fun nextOccurrence(alarms: List<DayAlarm>, now: ZonedDateTime): ZonedDateTime? {
    val byDay = alarms.filter { it.enabled }.associateBy { it.day }
    if (byDay.isEmpty()) return null
    for (offset in 0..7) {
        val date = now.toLocalDate().plusDays(offset.toLong())
        val alarm = byDay[date.dayOfWeek] ?: continue
        val at = ZonedDateTime.of(date, LocalTime.of(alarm.hour, alarm.minute), now.zone)
        if (at.isAfter(now)) return at
    }
    return null
}
