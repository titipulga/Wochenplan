package de.wochenplan.app.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.IsoFields
import java.time.temporal.TemporalAdjusters

val DAY_SHORT = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")
val DAY_LONG = listOf("Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag")

// Spelled out because java.time's German abbreviations differ between Android versions.
private val MONTHS = listOf("Jan", "Feb", "Mär", "Apr", "Mai", "Jun", "Jul", "Aug", "Sep", "Okt", "Nov", "Dez")

val LocalDate.weekStart: LocalDate get() = with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
val LocalDate.isoWeek: Int get() = get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
val LocalDate.monthShort: String get() = MONTHS[monthValue - 1]
val LocalDate.dayShort: String get() = DAY_SHORT[dayOfWeek.value - 1]
val LocalDate.dayLong: String get() = DAY_LONG[dayOfWeek.value - 1]

/** "22. – 28. Dez 2026", "28. Dez – 3. Jan 2027" */
fun weekRangeLabel(weekStart: LocalDate): String {
    val end = weekStart.plusDays(6)
    val from = if (weekStart.month == end.month) "${weekStart.dayOfMonth}." else "${weekStart.dayOfMonth}. ${weekStart.monthShort}"
    return "$from – ${end.dayOfMonth}. ${end.monthShort} ${end.year}"
}

/** Minute of day as "08:55" */
fun formatMinute(minute: Int): String {
    fun pad(value: Int) = value.toString().padStart(2, '0')
    return "${pad(minute / 60)}:${pad(minute % 60)}"
}

/** Parses four digits ("0855") to a minute of day, or null if incomplete or not a valid time. */
fun parseTimeDigits(digits: String): Int? {
    if (digits.length != 4 || digits.any { it !in '0'..'9' }) return null
    val hour = digits.take(2).toInt()
    val minute = digits.drop(2).toInt()
    return if (hour < 24 && minute < 60) hour * 60 + minute else null
}

/** Keeps digits only and completes a leading 3–9 to "03"–"09", so "855" reads as 08:55. */
fun normalizeTimeDigits(input: String): String {
    val digits = input.filter { it in '0'..'9' }
    val padded = if (digits.isNotEmpty() && digits[0] > '2') "0$digits" else digits
    return padded.take(4)
}
