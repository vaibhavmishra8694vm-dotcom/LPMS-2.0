package com.lpms.app.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class DiaryDateHeaderInfo(
    val isoDate: String,
    val year: Int,
    val monthZeroBased: Int,
    val dayOfMonth: Int,
    val weekdayName: String,
    val monthYearUpper: String,
    val weekOfYear: Int,
    val dayOfYear: Int,
)

object DiaryDate {
    private val utcTimeZone: TimeZone = TimeZone.getTimeZone("UTC")
    private const val MILLIS_PER_DAY = 86_400_000L

    fun today(): String {
        val local = Calendar.getInstance()
        return formatIso(
            year = local.get(Calendar.YEAR),
            monthZeroBased = local.get(Calendar.MONTH),
            day = local.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun formatIso(year: Int, monthZeroBased: Int, day: Int): String {
        return String.format(Locale.US, "%04d-%02d-%02d", year, monthZeroBased + 1, day)
    }

    fun parseParts(isoDate: String): Triple<Int, Int, Int> {
        val cleaned = isoDate.trim()
        val parts = cleaned.split("-")
        val local = Calendar.getInstance()
        if (parts.size != 3) {
            return Triple(
                local.get(Calendar.YEAR),
                local.get(Calendar.MONTH),
                local.get(Calendar.DAY_OF_MONTH),
            )
        }
        val year = (parts[0].trim().toIntOrNull() ?: local.get(Calendar.YEAR)).coerceIn(1, 9999)
        val monthZeroBased = ((parts[1].trim().toIntOrNull() ?: 1) - 1).coerceIn(0, 11)
        val probe = Calendar.getInstance(utcTimeZone).apply {
            clear()
            isLenient = false
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val maxDay = probe.getActualMaximum(Calendar.DAY_OF_MONTH)
        val day = (parts[2].trim().toIntOrNull() ?: 1).coerceIn(1, maxDay)
        return Triple(year, monthZeroBased, day)
    }

    private fun toUtcCalendar(isoDate: String): Calendar {
        val (year, month, day) = parseParts(isoDate)
        return Calendar.getInstance(utcTimeZone).apply {
            clear()
            isLenient = false
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
        }
    }

    fun headerInfo(isoDate: String): DiaryDateHeaderInfo {
        val cal = toUtcCalendar(isoDate)
        val normalizedIso = formatIso(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH),
        )
        val weekdayFormatter = SimpleDateFormat("EEEE", Locale.ENGLISH).apply {
            timeZone = utcTimeZone
        }
        val monthYearFormatter = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).apply {
            timeZone = utcTimeZone
        }
        return DiaryDateHeaderInfo(
            isoDate = normalizedIso,
            year = cal.get(Calendar.YEAR),
            monthZeroBased = cal.get(Calendar.MONTH),
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
            weekdayName = weekdayFormatter.format(cal.time),
            monthYearUpper = monthYearFormatter.format(cal.time).uppercase(Locale.ENGLISH),
            weekOfYear = cal.get(Calendar.WEEK_OF_YEAR),
            dayOfYear = cal.get(Calendar.DAY_OF_YEAR),
        )
    }

    fun addDays(isoDate: String, deltaDays: Int): String {
        val fallbackYear = Calendar.getInstance().get(Calendar.YEAR)
        com.lpms.app.rust.LpmsRustCore.diaryAddDaysOrNull(isoDate, deltaDays.toLong(), fallbackYear)
            ?.let { return it }
        val cal = toUtcCalendar(isoDate)
        cal.add(Calendar.DAY_OF_MONTH, deltaDays)
        return formatIso(
            year = cal.get(Calendar.YEAR),
            monthZeroBased = cal.get(Calendar.MONTH),
            day = cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun daysBetween(startIso: String, endIso: String): Int {
        com.lpms.app.rust.LpmsRustCore.daysBetweenIsoOrNull(startIso, endIso)
            ?.let { return it.toInt() }
        val startMillis = toUtcCalendar(startIso).timeInMillis
        val endMillis = toUtcCalendar(endIso).timeInMillis
        return ((endMillis - startMillis) / MILLIS_PER_DAY).toInt()
    }

    /** Formats e.g. "Saturday, 21 November 2026" */
    fun formatFullDate(isoDate: String): String {
        val cal = toUtcCalendar(isoDate)
        val formatter = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.ENGLISH).apply {
            timeZone = utcTimeZone
        }
        return formatter.format(cal.time)
    }

    /** Formats e.g. "21/11/26" (dd/MM/yy) for diary table Previous Date / Next Date cells */
    fun formatTableDate(isoDate: String): String {
        com.lpms.app.rust.LpmsRustCore.formatTableDateOrNull(isoDate)
            ?.let { return it }
        val cal = toUtcCalendar(isoDate)
        val formatter = SimpleDateFormat("dd/MM/yy", Locale.ENGLISH).apply {
            timeZone = utcTimeZone
        }
        return formatter.format(cal.time)
    }

    /** Formats e.g. "November 2026" */
    fun formatMonthYear(year: Int, monthZeroBased: Int): String {
        val cal = Calendar.getInstance(utcTimeZone).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val formatter = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).apply {
            timeZone = utcTimeZone
        }
        return formatter.format(cal.time)
    }

    fun shiftMonth(year: Int, monthZeroBased: Int, deltaMonths: Int): Pair<Int, Int> {
        val cal = Calendar.getInstance(utcTimeZone).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
    }

    /**
     * Returns a Monday-first (M T W T F S S) calendar grid for [year]/[monthZeroBased].
     * Null entries represent leading/trailing blanks outside the month.
     */
    fun buildMonthGridMondayFirst(year: Int, monthZeroBased: Int): List<String?> {
        val cal = Calendar.getInstance(utcTimeZone).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        // Calendar.SUNDAY=1, MONDAY=2..SATURDAY=7 -> Monday=0..Sunday=6
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val leadingBlanks = (dayOfWeek - Calendar.MONDAY + 7) % 7
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

        val cells = ArrayList<String?>(leadingBlanks + daysInMonth + 6)
        repeat(leadingBlanks) { cells.add(null) }
        for (day in 1..daysInMonth) {
            cells.add(formatIso(year, monthZeroBased, day))
        }
        while (cells.size % 7 != 0) {
            cells.add(null)
        }
        return cells
    }
}
