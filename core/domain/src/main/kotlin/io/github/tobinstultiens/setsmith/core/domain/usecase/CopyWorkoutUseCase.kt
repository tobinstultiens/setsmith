package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.PersonalRecords
import io.github.tobinstultiens.setsmith.core.domain.calc.SetValidation
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTransfer
import io.github.tobinstultiens.setsmith.core.domain.model.CopyPick
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyRequest
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutCopyResult
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutTransferRepository
import javax.inject.Inject

/**
 * "Copy workout" (LOG-08): adds copies of the sets the user ticked on another day to the selected day, as
 * [WorkoutTransfer.copies] makes them, in one transaction that also rebuilds the record marks of the exercises copied
 * to. A value the user changed for the copy follows the rules of a set saved on the Track tab: values the exercise's
 * type does not record are stored as zero, and the set must pass [SetValidation]. A set copied unchanged keeps the
 * source's values bit for bit. The source day is never written.
 */
class CopyWorkoutUseCase
    @Inject
    constructor(
        private val transfers: WorkoutTransferRepository,
        private val exercises: ExerciseRepository,
    ) {
        private val rule = RecordRule(PersonalRecords::recordSetIds)

        suspend operator fun invoke(request: WorkoutCopyRequest): WorkoutCopyResult {
            if (request.source == request.target || request.picks.isEmpty()) return WorkoutCopyResult.NothingToCopy
            val seen = request.seen.associateBy { it.id }
            val checked = request.picks.map { pick -> checked(pick, seen[pick.setId]) }
            return checked.firstNotNullOfOrNull { it.problem }
                ?: transfers.copySets(request.copy(picks = checked.mapNotNull { it.pick }), rule)
        }

        /** [pick] as it is stored, or why it cannot be: its [source] set is gone, or the changed values are invalid. */
        private suspend fun checked(
            pick: CopyPick,
            source: WorkoutSet?,
        ): CheckedPick {
            val type = source?.let { exercises.getExercise(it.exerciseId)?.type }
            if (source == null || type == null) return CheckedPick(problem = WorkoutCopyResult.SourceChanged)
            val stored = pick.values.forType(type)
            val copy =
                source.copy(
                    weightKg = stored.weightKg,
                    reps = stored.reps,
                    distanceMetres = stored.distanceMetres,
                    distanceUnit = stored.distanceUnit,
                    durationSeconds = stored.durationSeconds,
                )
            return when {
                pick.values == SetValues.of(source) -> CheckedPick(pick = pick)
                SetValidation.validate(type, copy) == null -> CheckedPick(pick = CopyPick(pick.setId, stored))
                else -> CheckedPick(problem = WorkoutCopyResult.InvalidValues(pick.setId))
            }
        }

        private class CheckedPick(
            val pick: CopyPick? = null,
            val problem: WorkoutCopyResult? = null,
        )
    }
