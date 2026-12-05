package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object DateHelper {
    private val idLocale = Locale.Builder().setLanguage("id").setRegion("ID").build()

    private val keyFormatterThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            isLenient = false
        }
    }
    private val fullDisplayFormatterThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("EEEE, d MMMM yyyy", idLocale)
    }
    private val shortDisplayFormatterThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("d MMM", idLocale)
    }
    private val monthYearFormatterThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("MMMM yyyy", idLocale)
    }
    private val dayNameShortFormatterThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("EEE", idLocale)
    }

    private fun keyFormatter(): SimpleDateFormat = keyFormatterThreadLocal.get()!!
    private fun fullDisplayFormatter(): SimpleDateFormat = fullDisplayFormatterThreadLocal.get()!!
    private fun shortDisplayFormatter(): SimpleDateFormat = shortDisplayFormatterThreadLocal.get()!!
    private fun monthYearFormatter(): SimpleDateFormat = monthYearFormatterThreadLocal.get()!!
    private fun dayNameShortFormatter(): SimpleDateFormat = dayNameShortFormatterThreadLocal.get()!!

    fun todayKey(): String = keyFormatter().format(Date())

    fun formatDateKey(cal: Calendar): String = keyFormatter().format(cal.time)

    fun parseDateKey(dateKey: String): Calendar {
        val cal = Calendar.getInstance()
        try {
            val d = keyFormatter().parse(dateKey)
            if (d != null) cal.time = d
        } catch (_: Exception) { }
        return cal
    }

    fun formatTodayHeader(): String = fullDisplayFormatter().format(Date())

    fun formatShort(dateKey: String): String {
        return try {
            val d = keyFormatter().parse(dateKey) ?: return dateKey
            shortDisplayFormatter().format(d)
        } catch (_: Exception) {
            dateKey
        }
    }

    fun formatMonthYear(year: Int, monthZeroBased: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return monthYearFormatter().format(cal.time)
    }

    fun weekStripFor(anchorDateKey: String): List<Pair<String, String>> {
        val cal = parseDateKey(anchorDateKey)
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val diffToMonday = if (dayOfWeek == Calendar.SUNDAY) -6 else Calendar.MONDAY - dayOfWeek
        cal.add(Calendar.DAY_OF_MONTH, diffToMonday)
        val keyFmt = keyFormatter()
        val dayFmt = dayNameShortFormatter()
        return (0 until 7).map {
            val key = keyFmt.format(cal.time)
            val label = dayFmt.format(cal.time).replace(".", "")
            cal.add(Calendar.DAY_OF_MONTH, 1)
            key to label
        }
    }

    fun addDays(dateKey: String, days: Int): String {
        val cal = parseDateKey(dateKey)
        cal.add(Calendar.DAY_OF_MONTH, days)
        return formatDateKey(cal)
    }

    fun daysUntil(targetDateKey: String?, todayDateKey: String = todayKey()): Int? {
        if (targetDateKey.isNullOrBlank()) return null
        return try {
            val fmt = keyFormatter()
            val target = fmt.parse(targetDateKey) ?: return null
            val today = fmt.parse(todayDateKey) ?: return null
            val diffMs = target.time - today.time
            (diffMs / (1000L * 60L * 60L * 24L)).toInt()
        } catch (_: Exception) {
            null
        }
    }

    fun formatCountdownBadge(targetDateKey: String?, todayDateKey: String = todayKey()): String? {
        val diff = daysUntil(targetDateKey, todayDateKey) ?: return null
        return when {
            diff == 0 -> "Hari ini"
            diff > 0 -> "H-$diff"
            else -> "Terlewat ${abs(diff)}h"
        }
    }

    fun greetingForCurrentHour(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 4..10 -> "Selamat Pagi"
            in 11..14 -> "Selamat Siang"
            in 15..18 -> "Selamat Sore"
            else -> "Selamat Malam"
        }
    }
}
