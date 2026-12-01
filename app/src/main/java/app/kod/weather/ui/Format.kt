package app.kod.weather.ui

import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

// Units and clock formats live in ui.settings.Fmt; these helpers are unit-free.

fun Double.whole(): String = roundToInt().toString()

fun java.time.LocalDate.shortDay(): String =
    dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)

/** Seconds as "14 h 36 m"; under an hour, "36 m". */
fun Double.durationHm(): String {
    val totalMinutes = (this / 60).roundToInt()
    return if (totalMinutes < 60) "$totalMinutes m" else "${totalMinutes / 60} h ${totalMinutes % 60} m"
}

/** A signed change in seconds as "+1 m 52 s", "−48 s" or "+0 s", with a true minus sign. */
fun Double.signedDurationMs(): String {
    val total = roundToInt()
    val sign = if (total < 0) "\u2212" else "+"
    val abs = kotlin.math.abs(total)
    return if (abs >= 60) "$sign${abs / 60} m ${abs % 60} s" else "$sign$abs s"
}
