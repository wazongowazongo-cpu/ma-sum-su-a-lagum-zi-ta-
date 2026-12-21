package com.example.data

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

object CurrencyAndDateUtils {
    private val ghsFormatter = NumberFormat.getNumberInstance(Locale.US).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }

    private val isoDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val isoMonthFormat = SimpleDateFormat("yyyy-MM", Locale.US)
    private val displayDateFormat = SimpleDateFormat("EEE, MMM d, yyyy", Locale.US)
    private val shortDateFormat = SimpleDateFormat("MMM d, yyyy", Locale.US)
    private val displayMonthFormat = SimpleDateFormat("MMMM yyyy", Locale.US)

    const val MONTHLY_SAVINGS_DEDUCTION_PESEWAS = 10000L  // GH₵100.00
    const val MONTHLY_POCKET_CONTRIBUTION_PESEWAS = 5000L // GH₵50.00
    const val MONTHLY_TOTAL_PER_MEMBER_PESEWAS = 15000L   // GH₵150.00

    fun formatGhs(pesewas: Long): String {
        val sign = if (pesewas < 0) "-" else ""
        val absGhs = kotlin.math.abs(pesewas) / 100.0
        return "${sign}GH₵${ghsFormatter.format(absGhs)}"
    }

    fun formatGhsCompact(pesewas: Long): String {
        val abs = kotlin.math.abs(pesewas)
        return if (abs % 100L == 0L) {
            val sign = if (pesewas < 0) "-" else ""
            "${sign}GH₵${NumberFormat.getIntegerInstance(Locale.US).format(abs / 100L)}"
        } else {
            formatGhs(pesewas)
        }
    }

    fun parseGhsToPesewas(input: String): Long? {
        val cleaned = input.trim().replace(",", "").replace("GH₵", "").replace("₵", "").trim()
        if (cleaned.isEmpty()) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        if (value < 0.0 || value > 10_000_000.0) return null
        return (value * 100.0).roundToLong()
    }

    fun todayIso(): String = synchronized(isoDateFormat) { isoDateFormat.format(Date()) }

    fun currentMonthKey(): String = synchronized(isoMonthFormat) { isoMonthFormat.format(Date()) }

    fun nearestSundayIso(referenceDate: Date = Date()): String {
        val cal = Calendar.getInstance().apply { time = referenceDate }
        val diff = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
        if (diff > 0) cal.add(Calendar.DAY_OF_YEAR, -diff)
        return synchronized(isoDateFormat) { isoDateFormat.format(cal.time) }
    }

    fun shiftSundayIso(sundayIso: String, weeksDelta: Int): String {
        val cal = Calendar.getInstance()
        synchronized(isoDateFormat) {
            cal.time = isoDateFormat.parse(sundayIso) ?: Date()
        }
        cal.add(Calendar.WEEK_OF_YEAR, weeksDelta)
        return nearestSundayIso(cal.time)
    }

    fun shiftMonthKey(monthKey: String, monthsDelta: Int): String {
        val cal = Calendar.getInstance()
        synchronized(isoMonthFormat) {
            cal.time = isoMonthFormat.parse(monthKey) ?: Date()
        }
        cal.add(Calendar.MONTH, monthsDelta)
        return synchronized(isoMonthFormat) { isoMonthFormat.format(cal.time) }
    }

    fun monthKeyFromDate(isoDate: String): String =
        if (isoDate.length >= 7) isoDate.substring(0, 7) else currentMonthKey()

    fun formatDisplayDate(isoDate: String): String = try {
        synchronized(isoDateFormat) {
            val parsed = isoDateFormat.parse(isoDate)
            if (parsed != null) displayDateFormat.format(parsed) else isoDate
        }
    } catch (_: Exception) {
        isoDate
    }

    fun formatShortDate(isoDate: String): String = try {
        synchronized(isoDateFormat) {
            val parsed = isoDateFormat.parse(isoDate)
            if (parsed != null) shortDateFormat.format(parsed) else isoDate
        }
    } catch (_: Exception) {
        isoDate
    }

    fun formatDisplayMonth(monthKey: String): String = try {
        synchronized(isoMonthFormat) {
            val parsed = isoMonthFormat.parse(monthKey)
            if (parsed != null) displayMonthFormat.format(parsed) else monthKey
        }
    } catch (_: Exception) {
        monthKey
    }

    fun formatRelativeTime(timestamp: com.google.firebase.Timestamp?): String {
        val date = timestamp?.toDate() ?: return "Just now"
        val diffMs = (System.currentTimeMillis() - date.time).coerceAtLeast(0L)
        val minutes = diffMs / 60_000L
        val hours = minutes / 60L
        val days = hours / 24L
        return when {
            minutes < 1L -> "Just now"
            minutes < 60L -> "${minutes}m ago"
            hours < 24L -> "${hours}h ago"
            days < 7L -> "${days}d ago"
            else -> synchronized(shortDateFormat) { shortDateFormat.format(date) }
        }
    }

    fun sanitizeIdPart(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(50)

    fun initialsOf(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            parts.isEmpty() -> "?"
            parts.size == 1 -> parts[0].take(2).uppercase(Locale.US)
            else -> "${parts.first().first()}${parts.last().first()}".uppercase(Locale.US)
        }
    }
}
