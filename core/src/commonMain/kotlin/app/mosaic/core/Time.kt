package app.mosaic.core

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.uuid.Uuid

object Now {
    private val tz get() = TimeZone.currentSystemDefault()
    fun today(): LocalDate = Clock.System.now().toLocalDateTime(tz).date
    fun minute(): Int = Clock.System.now().toLocalDateTime(tz).let { it.hour * 60 + it.minute }
    fun millis(): Long = Clock.System.now().toEpochMilliseconds()
}

fun newId(): String = Uuid.random().toString().take(12)

val LocalDate.key: String get() = toString()
fun String.toDate(): LocalDate = LocalDate.parse(this)
fun LocalDate.plusDays(n: Int): LocalDate = plus(DatePeriod(days = n))
fun LocalDate.minusDays(n: Int): LocalDate = minus(DatePeriod(days = n))
val LocalDate.iso: Int get() = dayOfWeek.isoDayNumber

fun LocalDate.weekStart(monday: Boolean): LocalDate {
    val offset = if (monday) iso - 1 else iso % 7 // Sunday=7 -> 0
    return minusDays(offset)
}

/** Inclusive range of dates. */
fun daysBetween(from: LocalDate, to: LocalDate): List<LocalDate> {
    if (from > to) return emptyList()
    val out = ArrayList<LocalDate>()
    var d = from
    while (d <= to) { out += d; d = d.plusDays(1) }
    return out
}

fun formatMinute(m: Int): String {
    val mm = ((m % 1440) + 1440) % 1440
    val h = mm / 60
    val min = mm % 60
    return "${h.toString().padStart(2, '0')}:${min.toString().padStart(2, '0')}"
}

fun formatDuration(min: Int): String {
    val h = min / 60
    val m = min % 60
    return when {
        h == 0 -> "${m}m"
        m == 0 -> "${h}h"
        else -> "${h}h ${m}m"
    }
}

val DayOfWeek.short: String get() = name.take(3).lowercase().replaceFirstChar { it.uppercase() }
