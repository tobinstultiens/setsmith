package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.data.db.MeasurementStorageCodes
import io.github.tobinstultiens.setsmith.core.data.db.dao.MeasurementWithLatestEntry
import io.github.tobinstultiens.setsmith.core.data.db.entity.MeasurementEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.MeasurementEntryEntity
import io.github.tobinstultiens.setsmith.core.domain.model.Measurement
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.TrackedMeasurement

internal fun MeasurementEntity.toDomain() =
    Measurement(
        id = id,
        name = name,
        unit = MeasurementStorageCodes.measurementUnit(unit),
        customUnit = customUnit,
        builtIn = builtIn?.let(MeasurementStorageCodes::builtInMeasurement),
        isEnabled = isEnabled,
        position = position,
        goal = MeasurementStorageCodes.goal(goalKind, goalValue, goalStart),
    )

internal fun MeasurementEntryEntity.toDomain() =
    MeasurementEntry(id = id, measurementId = measurementId, dateTime = dateTime, value = value, comment = comment)

internal fun MeasurementEntry.toEntity() =
    MeasurementEntryEntity(
        id = id,
        measurementId = measurementId,
        dateTime = dateTime,
        value = value,
        comment = comment,
    )

internal fun MeasurementWithLatestEntry.toDomain() =
    TrackedMeasurement(measurement.toDomain(), latest?.toDomain(), previous?.toDomain(), first?.toDomain())
