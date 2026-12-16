package com.sincronia.app.ui.levels

import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Sprint 12 (request of 15/12, mockup v4 approved): the prizes of the daily roulette. [hundredths] is the
 * multiplier of the day's XP in hundredths (200 = 2x). The negative ones only shrink what the day earns; XP
 * already earned never goes down.
 */
enum class SpinPrize(val hundredths: Int) {
    DOUBLE(200), PLUS_QUARTER(125), NORMAL(100), MINUS_QUARTER(75), MINUS_HALF(50);

    val positive: Boolean get() = hundredths > 100
    val negative: Boolean get() = hundredths < 100
}

/** Sprint 12: what the user chose for a day. Stored as text in `daily_spin.choice`. */
enum class SpinChoice { SPIN, DECLINE }

/** Sprint 12: the semester bonus now and after each choice, in hundredths. */
data class SpinPreview(val now: Int, val afterSpin: Int, val afterDecline: Int)

/** Sprint 12: the choice of one day; [prize] is null when the offer was declined. */
data class DaySpin(val date: LocalDate, val choice: SpinChoice, val prize: SpinPrize?)

/**
 * Sprint 12: rules of the daily roulette and of the semester bonus. Pure, tested without Android.
 * - From 00h01, the first time the app opens on a day, the roulette asks: spin or decline (once a day).
 * - The 5 prizes have the same chance and are worth until 23h59 of that day.
 * - Semester bonus: each decline adds 0,01x, each spin takes 0,01x; it never goes below 0 (default kept by the
 *   project owner) and restarts on 1 January and 1 July.
 * - The XP of a day is multiplied by the prize (1x when declined or when the app was not opened) plus the
 *   semester bonus of that day.
 */
object SpinRules {
    const val STEP = 1
    val OPENS_AT: LocalTime = LocalTime.of(0, 1)

    fun draw(random: Random = Random.Default): SpinPrize = SpinPrize.entries[random.nextInt(SpinPrize.entries.size)]

    /** First day of the semester of [day]: 1 January or 1 July. */
    fun semesterStart(day: LocalDate): LocalDate = LocalDate.of(day.year, if (day.monthValue <= 6) 1 else 7, 1)

    /** Semester bonus in hundredths after the choices up to [day] (inclusive), never below 0 at any step. */
    fun semesterBonus(day: LocalDate, spins: Collection<DaySpin>): Int {
        val from = semesterStart(day)
        var bonus = 0
        spins.filter { !it.date.isBefore(from) && !it.date.isAfter(day) }.sortedBy { it.date }.forEach {
            bonus = when (it.choice) {
                SpinChoice.DECLINE -> bonus + STEP
                SpinChoice.SPIN -> maxOf(0, bonus - STEP)
            }
        }
        return bonus
    }

    /** Semester bonus before choosing on [day], and what it becomes if the user spins or declines. */
    fun preview(day: LocalDate, spins: Collection<DaySpin>): SpinPreview {
        val now = if (semesterStart(day) == day) 0 else semesterBonus(day.minusDays(1), spins)
        return SpinPreview(now, afterSpin = maxOf(0, now - STEP), afterDecline = now + STEP)
    }

    /** Multiplier of the XP of [day] in hundredths: the prize (100 without one) plus the semester bonus. */
    fun multiplier(day: LocalDate, spins: Collection<DaySpin>): Int {
        val prize = spins.firstOrNull { it.date == day && it.choice == SpinChoice.SPIN }?.prize?.hundredths ?: 100
        return prize + semesterBonus(day, spins)
    }

    /** XP the multiplier adds to (or takes from) [base], the XP the day earned; 0 at 1x. Rounded half up. */
    fun bonusXp(base: Int, multiplier: Int): Int = if (base <= 0 || multiplier == 100) 0
        else (base * (multiplier - 100) / 100.0).roundToInt()

    /** The roulette shows on [day] when nothing was chosen yet and it is past 00h01. */
    fun shouldAsk(day: LocalDate, time: LocalTime, spins: Collection<DaySpin>): Boolean =
        !time.isBefore(OPENS_AT) && spins.none { it.date == day }

    /** "2x", "1,25x", "−0,25x" (the prize as the user sees it: what it adds to or takes from 1x). [decimal] is ',' or '.'. */
    fun label(prize: SpinPrize, decimal: Char = ','): String = when (prize) {
        SpinPrize.DOUBLE -> "2x"
        SpinPrize.PLUS_QUARTER -> "1${decimal}25x"
        SpinPrize.NORMAL -> "1x"
        SpinPrize.MINUS_QUARTER -> "−0${decimal}25x"
        SpinPrize.MINUS_HALF -> "−0${decimal}50x"
    }

    /** "+0,03x" for 3 hundredths. */
    fun bonusLabel(hundredths: Int, decimal: Char = ','): String =
        "+" + "%d%c%02dx".format(hundredths / 100, decimal, hundredths % 100)

    /** "2,03x" for 203 hundredths, "1,25x" for 125, "1x" for 100. */
    fun multiplierLabel(hundredths: Int, decimal: Char = ','): String {
        val whole = hundredths / 100
        val cents = hundredths % 100
        return when {
            cents == 0 -> "${whole}x"
            cents % 10 == 0 -> "$whole$decimal${cents / 10}x"
            else -> "%d%c%02dx".format(whole, decimal, cents)
        }
    }
}
