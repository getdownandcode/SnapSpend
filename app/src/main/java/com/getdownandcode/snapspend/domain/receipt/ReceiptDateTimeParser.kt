package com.getdownandcode.snapspend.domain.receipt

import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

internal object ReceiptDateTimeParser {
    private val DATE_REGEX = Regex("\\d{1,2}[/-]\\d{1,2}[/-]\\d{2,4}")
    private val TIME_REGEX = Regex("\\d{1,2}:\\d{2}")

    val ISO_DATE_REGEX = Regex("\\b(\\d{4})[-/](\\d{1,2})[-/](\\d{1,2})\\b")
    private val NUMERIC_DMY_DATE_REGEX = Regex("\\b(\\d{1,2})[-/,](\\d{1,2})[-/,](\\d{2}|\\d{4})\\b")
    val MONTH_NAME_DATE_REGEX = Regex(
        "\\b(\\d{1,2})[\\s.-](Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[\\s.,-]+(\\d{2}|\\d{4})\\b",
        RegexOption.IGNORE_CASE,
    )
    private val TIME_WITH_MERIDIEM_REGEX = Regex(
        "\\b(\\d{1,2}):(\\d{2})(?::(\\d{2}))?(?:\\s*([AaPp][Mm]))?\\b",
    )

    private val MONTH_ABBREVIATIONS = mapOf(
        "JAN" to 1,
        "FEB" to 2,
        "MAR" to 3,
        "APR" to 4,
        "MAY" to 5,
        "JUN" to 6,
        "JUL" to 7,
        "AUG" to 8,
        "SEP" to 9,
        "OCT" to 10,
        "NOV" to 11,
        "DEC" to 12,
    )

    fun containsRawDateOrTimePattern(text: String): Boolean =
        DATE_REGEX.containsMatchIn(text) || TIME_REGEX.containsMatchIn(text)

    fun hasDateOrTime(text: String): Boolean =
        containsRawDateOrTimePattern(text) || parseDateInLine(text) != null

    fun detectOccurredAt(lines: List<String>): Instant? {
        val zoneId = ZoneId.systemDefault()
        for ((index, line) in lines.withIndex()) {
            val localDate = parseDateInLine(line) ?: continue
            val localTime = parseTimeInLine(line)
                ?: lines.getOrNull(index + 1)?.let { parseTimeInLine(it) }
                ?: lines.getOrNull(index - 1)?.let { parseTimeInLine(it) }
                ?: LocalTime.MIDNIGHT
            return try {
                LocalDateTime.of(localDate, localTime).atZone(zoneId).toInstant()
            } catch (_: DateTimeException) {
                continue
            }
        }
        return null
    }

    private fun parseDateInLine(line: String): LocalDate? {
        for (match in ISO_DATE_REGEX.findAll(line)) {
            val year = match.groupValues[1].toIntOrNull() ?: continue
            val month = match.groupValues[2].toIntOrNull() ?: continue
            val day = match.groupValues[3].toIntOrNull() ?: continue
            tryCreateLocalDate(year, month, day)?.let { return it }
        }

        for (match in NUMERIC_DMY_DATE_REGEX.findAll(line)) {
            val first = match.groupValues[1].toIntOrNull() ?: continue
            val second = match.groupValues[2].toIntOrNull() ?: continue
            val year = expandYear(match.groupValues[3]) ?: continue
            val day: Int
            val month: Int
            if (second > 12 && first <= 12) {
                month = first
                day = second
            } else {
                day = first
                month = second
            }
            tryCreateLocalDate(year, month, day)?.let { return it }
        }

        for (match in MONTH_NAME_DATE_REGEX.findAll(line)) {
            val day = match.groupValues[1].toIntOrNull() ?: continue
            val month = MONTH_ABBREVIATIONS[match.groupValues[2].uppercase(Locale.ROOT)] ?: continue
            val year = expandYear(match.groupValues[3]) ?: continue
            tryCreateLocalDate(year, month, day)?.let { return it }
        }

        return null
    }

    private fun parseTimeInLine(line: String): LocalTime? {
        for (match in TIME_WITH_MERIDIEM_REGEX.findAll(line)) {
            val rawHour = match.groupValues[1].toIntOrNull() ?: continue
            val minute = match.groupValues[2].toIntOrNull() ?: continue
            val second = if (match.groupValues[3].isNotEmpty()) {
                match.groupValues[3].toIntOrNull() ?: continue
            } else {
                0
            }
            val meridiem = match.groupValues[4].uppercase(Locale.ROOT)
            val hour = when (meridiem) {
                "AM" -> {
                    if (rawHour !in 1..12) continue
                    if (rawHour == 12) 0 else rawHour
                }
                "PM" -> {
                    if (rawHour !in 1..12) continue
                    if (rawHour == 12) 12 else rawHour + 12
                }
                else -> rawHour
            }
            try {
                return LocalTime.of(hour, minute, second)
            } catch (_: DateTimeException) {
                continue
            }
        }
        return null
    }

    private fun expandYear(rawYear: String): Int? {
        val parsed = rawYear.toIntOrNull() ?: return null
        return when (rawYear.length) {
            4 -> parsed
            2 -> if (parsed <= 69) 2000 + parsed else 1900 + parsed
            else -> null
        }
    }

    private fun tryCreateLocalDate(year: Int, month: Int, day: Int): LocalDate? =
        try {
            LocalDate.of(year, month, day)
        } catch (_: DateTimeException) {
            null
        }
}
