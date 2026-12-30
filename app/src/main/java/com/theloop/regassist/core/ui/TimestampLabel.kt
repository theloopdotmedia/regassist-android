package com.theloop.regassist.core.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * A short label for when something happened: the time for today, day and month for this year, or
 * the full date for older ones. Same style as most mail and chat apps.
 */
internal fun timestampLabel(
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
