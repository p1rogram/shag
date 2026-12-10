package app.shag.util

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

val RU: Locale = Locale.forLanguageTag("ru")

/** 12345 → «12 345» (неразрывный пробел). */
fun Int.grouped(): String = toLong().grouped()

fun Long.grouped(): String {
    val digits = abs(this).toString()
    val sb = StringBuilder()
    digits.forEachIndexed { i, c ->
        if (i > 0 && (digits.length - i) % 3 == 0) sb.append(' ')
        sb.append(c)
    }
    return if (this < 0) "-$sb" else sb.toString()
}

fun plural(n: Int, one: String, few: String, many: String): String = plural(n.toLong(), one, few, many)

fun plural(n: Long, one: String, few: String, many: String): String {
    val n10 = (abs(n) % 10).toInt()
    val n100 = (abs(n) % 100).toInt()
    return when {
        n10 == 1 && n100 != 11 -> one
        n10 in 2..4 && n100 !in 12..14 -> few
        else -> many
    }
}

fun stepsWord(n: Int) = plural(n, "шаг", "шага", "шагов")

fun stepsWord(n: Long) = plural(n, "шаг", "шага", "шагов")

fun formatKmValue(km: Double, decimals: Int = 1): String = String.format(RU, "%.${decimals}f", km)

/** «3 ч 12 мин» / «45 мин». */
fun formatHoursMinutes(ms: Long): String {
    val totalMin = ms / 60_000
    val h = totalMin / 60
    val m = totalMin % 60
    return if (h > 0) "$h ч $m мин" else "$m мин"
}

private val fullDateFmt = DateTimeFormatter.ofPattern("d MMMM yyyy", RU)

fun LocalDate.fullDate(): String = format(fullDateFmt)

/** 01:05 или 1:02:03. */
fun formatDuration(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

fun distanceKm(steps: Int, strideCm: Int): Double = steps * strideCm / 100_000.0

fun formatKm(steps: Int, strideCm: Int, decimals: Int = 1): String =
    String.format(RU, "%.${decimals}f", distanceKm(steps, strideCm))

/** Грубая оценка: ~0,04 ккал на шаг при ходьбе. */
fun kcal(steps: Int): Int = (steps * 0.04).roundToInt()

fun kcal(steps: Long): Long = (steps * 0.04).roundToLong()

fun String.capitalized(): String = replaceFirstChar { it.titlecase(RU) }

private val dayTitleFmt = DateTimeFormatter.ofPattern("EEEE, d MMMM", RU)
private val dayMonthFmt = DateTimeFormatter.ofPattern("d MMMM", RU)
private val monthYearFmt = DateTimeFormatter.ofPattern("LLLL yyyy", RU)
private val monthShortFmt = DateTimeFormatter.ofPattern("MMM", RU)
private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", RU)

fun LocalDate.dayTitle(): String = format(dayTitleFmt).capitalized()

fun LocalDate.dayMonth(): String = format(dayMonthFmt)

fun LocalDate.monthYear(): String = format(monthYearFmt).capitalized()

fun LocalDate.monthShort(): String = format(monthShortFmt).trimEnd('.')

fun Long.clockTime(): String = toLocalDateTime().format(timeFmt)

/** «13 – 19 октября» или «29 сентября – 5 октября». */
fun weekRange(monday: LocalDate): String {
    val sunday = monday.plusDays(6)
    return if (monday.month == sunday.month) "${monday.dayOfMonth} – ${sunday.dayMonth()}"
    else "${monday.dayMonth()} – ${sunday.dayMonth()}"
}
