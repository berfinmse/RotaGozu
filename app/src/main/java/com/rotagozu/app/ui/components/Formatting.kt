package com.rotagozu.app.ui.components

import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

val TurkishLocale: Locale = Locale.forLanguageTag("tr")

fun formatPercent(ratio: Double): String = "%${(ratio * 100).roundToInt()}"

fun formatDateTime(millis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, TurkishLocale).format(Date(millis))

fun formatDistance(meters: Double): String =
    if (meters < 1000) "${meters.toInt()} m" else String.format(TurkishLocale, "%.2f km", meters / 1000)

/** Rota süresi; en az 1 dakika gösterilir. */
fun formatTravelTime(seconds: Double): String {
    val minutes = (seconds / 60).roundToInt().coerceAtLeast(1)
    return if (minutes < 60) "$minutes dk" else "${minutes / 60} sa ${minutes % 60} dk"
}
