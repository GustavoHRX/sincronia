package com.sincronia.app.core.alarm

/** Units the editor offers for "how long before": months and years would exceed Google's limit. */
enum class OffsetUnit(val minutes: Int) { MINUTES(1), HOURS(60), DAYS(1440), WEEKS(10080) }

/** An antecedence as the user types it: [amount] of [unit]. */
data class Offset(val amount: Int, val unit: OffsetUnit) {
    val minutes: Int get() = amount * unit.minutes
}

/**
 * Google Calendar limits (events reference, reminders.overrides): each reminder is 0 to 40320
 * minutes (4 weeks) before the start, and an event has at most 5 of them. The app follows the
 * same limits for its own alarms, so nothing local goes beyond what Google accepts.
 */
object ReminderOffset {
    const val MAX_MINUTES = 40320
    const val MAX_REMINDERS = 5

    fun isValid(minutes: Int): Boolean = minutes in 0..MAX_MINUTES

    /** Largest unit that divides [minutes] exactly: 1440 is "1 day", 120 is "2 hours", 90 stays "90 min". */
    fun split(minutes: Int): Offset {
        if (minutes <= 0) return Offset(0, OffsetUnit.MINUTES)
        val unit = OffsetUnit.entries.reversed().first { minutes % it.minutes == 0 }
        return Offset(minutes / unit.minutes, unit)
    }

    /** Typed amount to minutes; null when empty, not a number or above the limit. */
    fun parse(amount: String, unit: OffsetUnit): Int? {
        val value = amount.trim().toLongOrNull() ?: return null
        if (value < 0) return null
        val minutes = value * unit.minutes
        return minutes.takeIf { it <= MAX_MINUTES }?.toInt()
    }

    /** Reminder list as stored and sent: no repeats, nearest first, at most [MAX_REMINDERS]. */
    fun normalize(minutes: List<Int>): List<Int> = minutes.filter(::isValid).distinct().sorted().take(MAX_REMINDERS)
}
