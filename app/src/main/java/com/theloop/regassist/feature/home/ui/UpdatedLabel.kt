package com.theloop.regassist.feature.home.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * When a form was last edited: the time for today, day and month for this year, or the full date
 * for older forms. Same style as most mail and chat apps.
 */
internal fun updatedLabel(
    epochMillis: Long,
    today: LocalDate = LocalDate.now(),
    zone: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.getDefault(),
): String {
    val updated = Instant.ofEpochMilli(epochMillis).atZone(zone)
    val formatter = when {
        updated.toLocalDate() == today -> DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
        updated.year == today.year -> DateTimeFormatter.ofPattern("d MMM")
        else -> DateTimeFormatter.ofPattern("d MMM yyyy")
    }
    return formatter.withLocale(locale).format(updated)
}
