package com.sincronia.app.ui.habits

import java.time.LocalDate

/**
 * Sprint 7 (plan, answer 3): "the deadline is the day". A habit can be marked or unmarked on the day itself
 * and on the next day ("vai que tenha treinado mas esqueci de marcar"); from the day after that, the day is
 * locked. Future days were never open. Pure, tested without Android.
 */
object HabitLock {
    fun canEdit(day: LocalDate, today: LocalDate): Boolean = day == today || day == today.minusDays(1)

    fun isYesterday(day: LocalDate, today: LocalDate): Boolean = day == today.minusDays(1)

    /** Days that already closed: before yesterday. */
    fun isLocked(day: LocalDate, today: LocalDate): Boolean = day.isBefore(today.minusDays(1))
}
