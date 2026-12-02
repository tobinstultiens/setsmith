package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.ColumnTypeConverter
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Dates are stored as ISO-8601 text (`2026-01-15`): readable in a backup and sorted
 * correctly by plain text comparison.
 *
 * Date-times are stored the same way with a fixed width, always to the second
 * (`2026-01-15T07:30:00`), so text order is time order; fractions of a second are not kept.
 */
internal object Converters {
    private val dateTimeFormat = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss")

    @ColumnTypeConverter
    fun localDateToText(date: LocalDate): String = date.toString()

    @ColumnTypeConverter
    fun textToLocalDate(text: String): LocalDate = LocalDate.parse(text)

    @ColumnTypeConverter
    fun localDateTimeToText(dateTime: LocalDateTime): String = dateTime.format(dateTimeFormat)

    @ColumnTypeConverter
    fun textToLocalDateTime(text: String): LocalDateTime = LocalDateTime.parse(text)
}
