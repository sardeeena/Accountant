package com.example.core.model

/**
 * Timezone-independent Gregorian calendar date represented as days since 1970-01-01.
 * Implemented without java.time to guarantee full compatibility with minSdk 24.
 */
@JvmInline
value class CalendarDay(val epochDay: Long) : Comparable<CalendarDay> {

    override fun compareTo(other: CalendarDay): Int = epochDay.compareTo(other.epochDay)

    fun toTriple(): Triple<Int, Int, Int> {
        var z = epochDay + 719468L
        val era = (if (z >= 0) z else z - 146096L) / 146097L
        val doe = z - era * 146097L
        val yoe = (doe - doe / 1460L + doe / 36524L - doe / 146096L) / 365L
        val y = yoe + era * 400L
        val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
        val mp = (5L * doy + 2L) / 153L
        val d = (doy - (153L * mp + 2L) / 5L + 1L).toInt()
        val m = (mp + if (mp < 10L) 3L else -9L).toInt()
        val year = (y + if (m <= 2) 1L else 0L).toInt()
        return Triple(year, m, d)
    }

    fun formatIso(): String {
        val (y, m, d) = toTriple()
        return "%04d-%02d-%02d".format(y, m, d)
    }

    companion object {
        fun isLeapYear(year: Int): Boolean =
            (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

        fun daysInMonth(year: Int, month: Int): Int = when (month) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            2 -> if (isLeapYear(year)) 29 else 28
            else -> 0
        }

        fun isValidDate(year: Int, month: Int, day: Int): Boolean {
            if (year !in 1900..2200 || month !in 1..12) return false
            return day in 1..daysInMonth(year, month)
        }

        fun of(year: Int, month: Int, day: Int): CalendarDay {
            require(isValidDate(year, month, day)) {
                "Invalid calendar date: $year-$month-$day"
            }
            var y = year.toLong()
            val m = month.toLong()
            val d = day.toLong()
            y -= if (m <= 2L) 1L else 0L
            val era = (if (y >= 0L) y else y - 399L) / 400L
            val yoe = y - era * 400L
            val doy = (153L * (m + if (m > 2L) -3L else 9L) + 2L) / 5L + d - 1L
            val doe = yoe * 365L + yoe / 4L - yoe / 100L + doy
            return CalendarDay(era * 146097L + doe - 719468L)
        }

        fun parseIsoOrNull(raw: String): CalendarDay? {
            val parts = raw.trim().split('-')
            if (parts.size != 3) return null
            val year = parts[0].toIntOrNull() ?: return null
            val month = parts[1].toIntOrNull() ?: return null
            val day = parts[2].toIntOrNull() ?: return null
            if (!isValidDate(year, month, day)) return null
            return of(year, month, day)
        }
    }
}
