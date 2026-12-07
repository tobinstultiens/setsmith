package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.data.db.EquipmentCodes
import io.github.tobinstultiens.setsmith.core.data.db.StorageCodes
import io.github.tobinstultiens.setsmith.core.data.db.dao.CategoryContentsRow
import io.github.tobinstultiens.setsmith.core.data.db.entity.CategoryEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.ExerciseEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutCommentEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutSetEntity
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.CategoryContents
import io.github.tobinstultiens.setsmith.core.domain.model.DropPercents
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.RepRange
import io.github.tobinstultiens.setsmith.core.domain.model.SetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet

internal fun CategoryEntity.toDomain() = Category(id = id, name = name, color = color, position = position)

internal fun Category.toEntity() = CategoryEntity(id = id, name = name, color = color, position = position)

internal fun CategoryContentsRow.toDomain() =
    CategoryContents(exerciseCount = exerciseCount, setCount = setCount, goalCount = goalCount)

internal fun CategoryContents.toRow() =
    CategoryContentsRow(exerciseCount = exerciseCount, setCount = setCount, goalCount = goalCount)

internal fun ExerciseEntity.toDomain() =
    Exercise(
        id = id,
        name = name,
        categoryId = categoryId,
        type = StorageCodes.exerciseType(type),
        notes = notes,
        weightUnit = StorageCodes.exerciseWeightUnit(weightUnit),
        link = link,
        weightIncrementKg = weightIncrementKg,
        restSeconds = restSeconds,
        // A code this version does not know (from a newer one) reads as no default graph.
        defaultGraph = GraphMetric.fromCode(defaultGraph),
        isFavourite = isFavourite,
        barWeightKg = barWeightKg,
        equipment = EquipmentCodes.decode(equipment),
    )

internal fun Exercise.toEntity() =
    ExerciseEntity(
        id = id,
        name = name,
        categoryId = categoryId,
        type = StorageCodes.of(type),
        notes = notes,
        weightUnit = StorageCodes.of(weightUnit),
        link = link,
        weightIncrementKg = weightIncrementKg,
        restSeconds = restSeconds,
        defaultGraph = defaultGraph?.code,
        isFavourite = isFavourite,
        barWeightKg = barWeightKg,
        equipment = EquipmentCodes.encode(equipment),
    )

internal fun WorkoutSetEntity.toDomain() =
    WorkoutSet(
        id = id,
        exerciseId = exerciseId,
        date = date,
        order = order,
        weightKg = weightKg,
        reps = reps,
        distanceMetres = distanceMetres,
        durationSeconds = durationSeconds,
        distanceUnit = StorageCodes.distanceUnit(distanceUnit),
        comment = comment,
        isCompleted = isCompleted,
        isPersonalRecord = isPersonalRecord,
        setType = StorageCodes.setType(setType),
        parentSetId = parentSetId,
        exercisePosition = exercisePosition,
        // A drop has no effort of its own: a stored one (only a file from elsewhere could hold it) reads as none.
        effort = Effort.forSet(StorageCodes.setType(setType), Effort.ofStored(effort)),
        plan = SetPlan(range = RepRange.of(planRepsMin, planRepsMax), effort = Effort.ofStored(planEffort)),
        dropPercent = dropPercent?.takeIf(DropPercents::isValid),
        isPlanned = isPlanned,
    )

internal fun WorkoutSet.toEntity() =
    WorkoutSetEntity(
        id = id,
        exerciseId = exerciseId,
        date = date,
        order = order,
        weightKg = weightKg,
        reps = reps,
        distanceMetres = distanceMetres,
        durationSeconds = durationSeconds,
        distanceUnit = StorageCodes.of(distanceUnit),
        comment = comment,
        isCompleted = isCompleted,
        isPersonalRecord = isPersonalRecord,
        setType = StorageCodes.of(setType),
        parentSetId = parentSetId,
        exercisePosition = exercisePosition,
        effort = Effort.forSet(setType, effort)?.value,
        planRepsMin = plan.range?.min,
        planRepsMax = plan.range?.max,
        planEffort = plan.effort?.value,
        dropPercent = dropPercent,
        isPlanned = isPlanned,
    )

internal fun WorkoutCommentEntity.toDomain() = WorkoutComment(date = date, text = comment)

internal fun WorkoutComment.toEntity() = WorkoutCommentEntity(date = date, comment = text)
