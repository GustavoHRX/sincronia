package com.sincronia.app.core.i18n

import android.text.format.DateFormat
import java.text.DecimalFormatSymbols
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Sprint 13: dates and numbers follow the app language (pt-BR or English) instead of a fixed pt-BR.
 * Formats come from skeletons ("EEEEdMMMM"), so each language gets its own order and words:
 * "terça-feira, 15 de dezembro" in Portuguese, "Tuesday, December 15" in English.
 */
object AppDates {
    private val cache = ConcurrentHashMap<Pair<Locale, String>, DateTimeFormatter>()

    /** The language the app is showing now (follows the system or the per-app language). */
    fun locale(): Locale = Locale.getDefault()

    fun skeleton(skeleton: String): DateTimeFormatter {
        val locale = locale()
        return cache.getOrPut(locale to skeleton) {
            DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
        }
    }

    /** "terça-feira" -> "Terça-feira"; English is already capitalized. */
    fun capitalize(text: String): String = text.replaceFirstChar { it.titlecase(locale()) }

    /** ',' in Portuguese, '.' in English: used by the roulette labels ("1,25x" / "1.25x"). */
    fun decimalSeparator(): Char = DecimalFormatSymbols.getInstance(locale()).decimalSeparator
}
