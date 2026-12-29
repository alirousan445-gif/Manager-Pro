package com.example.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Formatters {
    private val inrFormat: NumberFormat by lazy {
        NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
    }

    fun money(amount: Double): String {
        val absVal = kotlin.math.abs(amount)
        val formatted = inrFormat.format(absVal)
        return if (amount < -0.004) "-₹$formatted" else "₹$formatted"
    }

    fun qty(value: Double): String {
        return if (value % 1.0 == 0.0) value.toLong().toString()
        else String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
    }

    fun todayIso(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    fun parseYearMonth(dateIso: String): Pair<Int, Int> {
        val parts = dateIso.split("-")
        val cal = Calendar.getInstance()
        val year = parts.getOrNull(0)?.toIntOrNull() ?: cal.get(Calendar.YEAR)
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: (cal.get(Calendar.MONTH) + 1)).coerceIn(1, 12)
        return year to month
    }

    fun daysInMonth(year: Int, month1Based: Int): Int {
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, month1Based - 1)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun dayOfWeek(year: Int, month1Based: Int, day: Int): Int {
        // 0 = Sunday, 1 = Monday, ..., 6 = Saturday
        val cal = Calendar.getInstance()
        cal.set(year, month1Based - 1, day)
        return cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
    }

    fun monthShortName(month1Based: Int): String {
        val names = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        return names.getOrElse(month1Based - 1) { "Jan" }
    }

    fun dayShortName(dow0Sun: Int): String {
        val names = arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        return names.getOrElse(dow0Sun) { "Mon" }
    }

    fun dateIso(year: Int, month1Based: Int, day: Int): String {
        return String.format(Locale.US, "%04d-%02d-%02d", year, month1Based, day)
    }
}
