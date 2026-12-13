package com.getdownandcode.snapspend.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLocale
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun rememberFormattedDate(instant: Instant): String {
    val locale = LocalLocale.current.platformLocale
    val zoneId = remember { ZoneId.systemDefault() }
    val formatter = remember(locale, zoneId) {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
            .withLocale(locale)
            .withZone(zoneId)
    }
    return remember(instant, formatter) { formatter.format(instant) }
}

@Composable
internal fun rememberFormattedDateTime(instant: Instant): String {
    val locale = LocalLocale.current.platformLocale
    val zoneId = remember { ZoneId.systemDefault() }
    val formatter = remember(locale, zoneId) {
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(locale)
            .withZone(zoneId)
    }
    return remember(instant, formatter) { formatter.format(instant) }
}
