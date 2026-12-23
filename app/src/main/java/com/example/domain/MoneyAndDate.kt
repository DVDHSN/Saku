package com.example.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

data class CurrencyInfo(
    val code: String,
    val symbol: String,
    val name: String,
    val decimals: Int = 2
)

object CurrencyRegistry {
    val supported = listOf(
        CurrencyInfo("MYR", "RM", "Malaysian Ringgit"),
        CurrencyInfo("SGD", "S$", "Singapore Dollar"),
        CurrencyInfo("USD", "$", "US Dollar"),
        CurrencyInfo("EUR", "€", "Euro"),
        CurrencyInfo("GBP", "£", "British Pound"),
        CurrencyInfo("IDR", "Rp", "Indonesian Rupiah"),
        CurrencyInfo("THB", "฿", "Thai Baht"),
        CurrencyInfo("JPY", "¥", "Japanese Yen")
    )

    fun symbolFor(code: String): String =
        supported.firstOrNull { it.code.equals(code, ignoreCase = true) }?.symbol ?: "RM"

    fun infoFor(code: String): CurrencyInfo =
        supported.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: supported.first()
}

object MoneyFormatter {
    /**
     * Parses a user-entered string (e.g. "12,450.00" or "24.5" or "24") into exact minor units (sen).
     * Uses BigDecimal to guarantee zero floating-point rounding drift.
     */
    fun parseToSen(raw: String): Long? {
        val cleaned = raw.trim()
            .replace(",", "")
            .replace(" ", "")
            .replace("RM", "", ignoreCase = true)
            .replace("$", "")
            .replace("€", "")
            .replace("£", "")
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned).setScale(2, RoundingMode.HALF_UP)
            bd.movePointRight(2).longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Formats exact minor units (sen) into whole + fractional parts for editorial hero typography.
     */
    fun splitParts(sen: Long): Pair<String, String> {
        val absSen = abs(sen)
        val whole = absSen / 100L
        val frac = absSen % 100L
        val wholeStr = formatWithCommas(whole)
        val fracStr = ".%02d".format(Locale.US, frac)
        return wholeStr to fracStr
    }

    fun format(
        sen: Long,
        currencyCode: String = "MYR",
        showSign: Boolean = false,
        includeDecimals: Boolean = true
    ): String {
        val symbol = CurrencyRegistry.symbolFor(currencyCode)
        val sign = when {
            sen < 0L -> "-"
            showSign && sen > 0L -> "+"
            else -> ""
        }
        val (whole, frac) = splitParts(sen)
        return if (includeDecimals) "$sign$symbol $whole$frac" else "$sign$symbol $whole"
    }

    fun formatCompact(sen: Long, currencyCode: String = "MYR", showSign: Boolean = false): String {
        val symbol = CurrencyRegistry.symbolFor(currencyCode)
        val absSen = abs(sen)
        val sign = when {
            sen < 0L -> "-"
            showSign && sen > 0L -> "+"
            else -> ""
        }
        return if (absSen >= 100_000_00L) {
            val kWhole = absSen / 100_000L
            val kFrac = (absSen % 100_000L) / 10_000L
            "$sign$symbol ${kWhole}.${kFrac}k"
        } else {
            val whole = absSen / 100L
            "$sign$symbol ${formatWithCommas(whole)}"
        }
    }

    fun formatAxis(sen: Long): String {
        val absSen = abs(sen)
        return when {
            absSen == 0L -> "0"
            absSen >= 100_000L -> {
                val k = absSen / 100_000L
                val d = (absSen % 100_000L) / 10_000L
                "${k}.${d}k"
            }
            else -> (absSen / 100L).toString()
        }
    }

    private fun formatWithCommas(n: Long): String {
        val s = n.toString()
        val sb = StringBuilder()
        var count = 0
        for (i in s.length - 1 downTo 0) {
            if (count > 0 && count % 3 == 0) sb.append(',')
            sb.append(s[i])
            count++
        }
        return sb.reverse().toString()
    }

    /**
     * Evaluates simple arithmetic expressions (+, -, ×, ÷, *, /) for the custom keypad dock
     * using BigDecimal precision.
     */
    fun evaluateExpression(expr: String): Long? {
        val normalized = expr
            .replace("×", "*")
            .replace("÷", "/")
            .replace(",", "")
            .trim()
        if (normalized.isEmpty()) return null
        return try {
            val result = parseExpr(normalized)
            result.setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    private fun parseExpr(input: String): BigDecimal {
        val tokens = mutableListOf<String>()
        val cur = StringBuilder()
        for (ch in input) {
            if (ch in listOf('+', '-', '*', '/')) {
                if (cur.isNotEmpty()) {
                    tokens.add(cur.toString())
                    cur.clear()
                }
                tokens.add(ch.toString())
            } else if (ch.isDigit() || ch == '.') {
                cur.append(ch)
            }
        }
        if (cur.isNotEmpty()) tokens.add(cur.toString())
        if (tokens.isEmpty()) return BigDecimal.ZERO

        // Handle * and / first
        val reduced = mutableListOf<String>()
        var i = 0
        while (i < tokens.size) {
            val t = tokens[i]
            if ((t == "*" || t == "/") && reduced.isNotEmpty() && i + 1 < tokens.size) {
                val left = BigDecimal(reduced.removeAt(reduced.lastIndex))
                val right = BigDecimal(tokens[i + 1])
                val out = if (t == "*") left.multiply(right)
                else {
                    if (right.compareTo(BigDecimal.ZERO) == 0) BigDecimal.ZERO
                    else left.divide(right, 4, RoundingMode.HALF_UP)
                }
                reduced.add(out.toPlainString())
                i += 2
            } else {
                reduced.add(t)
                i++
            }
        }
        var acc = BigDecimal(reduced[0])
        var j = 1
        while (j + 1 < reduced.size) {
            val op = reduced[j]
            val rhs = BigDecimal(reduced[j + 1])
            acc = if (op == "-") acc.subtract(rhs) else acc.add(rhs)
            j += 2
        }
        return acc
    }
}

object DateHelpers {
    private val monthKeyFmt = ThreadLocal.withInitial { SimpleDateFormat("yyyy-MM", Locale.US) }
    private val monthDisplayFmt = ThreadLocal.withInitial { SimpleDateFormat("MMM yyyy", Locale.US) }
    private val monthLongFmt = ThreadLocal.withInitial { SimpleDateFormat("MMMM yyyy", Locale.US) }
    private val monthShortFmt = ThreadLocal.withInitial { SimpleDateFormat("MMM", Locale.US) }
    private val headerDateFmt = ThreadLocal.withInitial { SimpleDateFormat("EEE, dd MMM yyyy", Locale.US) }
    private val fullDateFmt = ThreadLocal.withInitial { SimpleDateFormat("dd MMM yyyy", Locale.US) }
    private val dayMonthFmt = ThreadLocal.withInitial { SimpleDateFormat("dd MMM", Locale.US) }
    private val timeFmt = ThreadLocal.withInitial { SimpleDateFormat("hh:mm a", Locale.US) }
    private val csvDateFmt = ThreadLocal.withInitial { SimpleDateFormat("dd/MM/yyyy", Locale.US) }

    fun currentMonthKey(): String = monthKeyFor(System.currentTimeMillis())

    fun monthKeyFor(ts: Long): String = monthKeyFmt.get()!!.format(Date(ts))

    fun shiftMonthKey(monthKey: String, deltaMonths: Int): String {
        val cal = calendarForMonthKey(monthKey)
        cal.add(Calendar.MONTH, deltaMonths)
        return monthKeyFmt.get()!!.format(cal.time)
    }

    fun formatMonthLabel(monthKey: String, long: Boolean = false): String {
        val cal = calendarForMonthKey(monthKey)
        return if (long) monthLongFmt.get()!!.format(cal.time) else monthDisplayFmt.get()!!.format(cal.time)
    }

    fun formatMonthShort(monthKey: String): String {
        val cal = calendarForMonthKey(monthKey)
        return monthShortFmt.get()!!.format(cal.time)
    }

    fun formatHeaderToday(): String = headerDateFmt.get()!!.format(Date())

    fun formatFullDate(ts: Long): String = fullDateFmt.get()!!.format(Date(ts))

    fun formatDayMonth(ts: Long): String = dayMonthFmt.get()!!.format(Date(ts))

    fun formatTime(ts: Long): String = timeFmt.get()!!.format(Date(ts))

    fun formatCsvDate(ts: Long): String = csvDateFmt.get()!!.format(Date(ts))

    fun daysInMonth(monthKey: String): Int {
        val cal = calendarForMonthKey(monthKey)
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun elapsedDaysInMonth(monthKey: String, nowTs: Long = System.currentTimeMillis()): Int {
        val total = daysInMonth(monthKey)
        val currentKey = monthKeyFor(nowTs)
        return when {
            monthKey < currentKey -> total
            monthKey > currentKey -> 0
            else -> {
                val cal = Calendar.getInstance().apply { timeInMillis = nowTs }
                cal.get(Calendar.DAY_OF_MONTH).coerceIn(1, total)
            }
        }
    }

    fun dayOfMonth(ts: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = ts }
        return cal.get(Calendar.DAY_OF_MONTH)
    }

    /**
     * Returns 0 = Monday .. 6 = Sunday for the 1st day of the given month.
     */
    fun firstWeekdayOffsetMonday(monthKey: String): Int {
        val cal = calendarForMonthKey(monthKey)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val dow = cal.get(Calendar.DAY_OF_WEEK) // Sun=1, Mon=2..Sat=7
        return if (dow == Calendar.SUNDAY) 6 else dow - Calendar.MONDAY
    }

    fun dayKey(ts: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = ts }
        return "%04d-%02d-%02d".format(
            Locale.US,
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun groupHeaderForDay(ts: Long, nowTs: Long = System.currentTimeMillis()): String {
        val todayKey = dayKey(nowTs)
        val yestCal = Calendar.getInstance().apply {
            timeInMillis = nowTs
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val yestKey = dayKey(yestCal.timeInMillis)
        val targetKey = dayKey(ts)
        return when (targetKey) {
            todayKey -> "TODAY · ${formatDayMonth(ts).uppercase(Locale.US)}"
            yestKey -> "YESTERDAY · ${formatDayMonth(ts).uppercase(Locale.US)}"
            else -> formatFullDate(ts).uppercase(Locale.US)
        }
    }

    fun calendarForMonthKey(monthKey: String): Calendar {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
        return Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    fun monthRangeMillis(monthKey: String): Pair<Long, Long> {
        val start = calendarForMonthKey(monthKey)
        val end = (start.clone() as Calendar).apply {
            add(Calendar.MONTH, 1)
            add(Calendar.MILLISECOND, -1)
        }
        return start.timeInMillis to end.timeInMillis
    }

    fun greetingForHour(hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): String = when {
        hour < 12 -> "Good morning"
        hour < 18 -> "Good afternoon"
        else -> "Good evening"
    }

    fun parseFlexibleDate(raw: String): Long? {
        val patterns = listOf(
            "dd/MM/yyyy", "dd-MM-yyyy", "yyyy-MM-dd", "MM/dd/yyyy",
            "dd MMM yyyy", "d/M/yyyy", "yyyy/MM/dd", "dd.MM.yyyy"
        )
        val trimmed = raw.trim()
        for (p in patterns) {
            try {
                val fmt = SimpleDateFormat(p, Locale.US).apply { isLenient = false }
                val parsed = fmt.parse(trimmed)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
            }
        }
        return null
    }

    fun estimateMonthsLabel(monthsNeeded: Int, nowTs: Long = System.currentTimeMillis()): String {
        if (monthsNeeded <= 0) return "Funded"
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowTs
            add(Calendar.MONTH, monthsNeeded)
        }
        return SimpleDateFormat("MMM yyyy", Locale.US).format(cal.time)
    }
}
