package io.github.tobinstultiens.setsmith.feature.log.home

import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * A workout time (LOG-10) as one saved-state string, for the questions and the dialog that state one: the date, then
 * the start and end as epoch milliseconds and offset seconds (`2026-12-02|1764691200000|3600||`). Exact, so a write
 * checked against it compares equal to what is stored.
 */
internal object WorkoutTimeCodec {
    private const val SEPARATOR = "|"
    private const val FIELDS = 5
    private const val DATE = 0
    private const val START_MILLIS = 1
    private const val START_OFFSET = 2
    private const val END_MILLIS = 3
    private const val END_OFFSET = 4

    fun encode(time: WorkoutTime): String =
        listOf(
            time.date.toString(),
            time.start.instant.toEpochMilli(),
            time.start.offset.totalSeconds,
            time.end?.instant?.toEpochMilli() ?: "",
            time.end?.offset?.totalSeconds ?: "",
        ).joinToString(SEPARATOR)

    /** The time [text] stands for; null for null or a string this version did not write. */
    fun decode(text: String?): WorkoutTime? {
        val parts = text?.split(SEPARATOR)?.takeIf { it.size == FIELDS } ?: return null
        return runCatching {
            point(parts[START_MILLIS], parts[START_OFFSET])?.let { start ->
                WorkoutTime(LocalDate.parse(parts[DATE]), start, point(parts[END_MILLIS], parts[END_OFFSET]))
            }
        }.getOrNull()
    }

    private fun point(
        millis: String,
        offsetSeconds: String,
    ): TimePoint? {
        if (millis.isEmpty()) return null
        return TimePoint(Instant.ofEpochMilli(millis.toLong()), ZoneOffset.ofTotalSeconds(offsetSeconds.toInt()))
    }
}
