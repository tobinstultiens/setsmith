package io.github.tobinstultiens.setsmith.core.data.db

import io.github.tobinstultiens.setsmith.core.data.db.entity.MeasurementEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.MeasurementEntryEntity
import java.time.LocalDateTime

internal val morning: LocalDateTime = LocalDateTime.of(2026, 1, 15, 7, 30)

internal fun measurement(
    name: String = "Waist",
    position: Int = 0,
    unit: String = "length",
    builtIn: String? = null,
    isEnabled: Boolean = true,
) = MeasurementEntity(
    name = name,
    unit = unit,
    customUnit = "",
    builtIn = builtIn,
    isEnabled = isEnabled,
    position = position,
)

internal fun entry(
    measurementId: Long,
    dateTime: LocalDateTime = morning,
    value: Double = 80.0,
    comment: String = "",
) = MeasurementEntryEntity(measurementId = measurementId, dateTime = dateTime, value = value, comment = comment)
