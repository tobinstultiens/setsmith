package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseNameError
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseRules
import io.github.tobinstultiens.setsmith.core.domain.calc.TypeChangeImpact
import io.github.tobinstultiens.setsmith.core.domain.calc.TypeChangeRules
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitChangeMode
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.CategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseNameTakenException
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdate
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdateResult
import io.github.tobinstultiens.setsmith.core.domain.repository.WeightRewrite
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** What the user entered in the exercise editor. The name and notes are stored trimmed. */
data class ExerciseDraft(
    val name: String,
    val notes: String,
    val categoryId: Long,
    val type: ExerciseType,
    val weightUnit: ExerciseWeightUnit,
)

/** The user's answer to the weight-unit question ([SaveExerciseResult.ChooseWeightUnitMode]) for [from] to [to]. */
data class WeightUnitDecision(
    val from: UnitSystem,
    val to: UnitSystem,
    val mode: WeightUnitChangeMode,
)

/** The outcome of [SaveExerciseUseCase]. */
sealed interface SaveExerciseResult {
    /** Stored; [id] is the exercise's id (the new one for a new exercise). */
    data class Saved(
        val id: Long,
    ) : SaveExerciseResult

    /** Nothing stored: the name is not accepted. */
    data class InvalidName(
        val error: ExerciseNameError,
    ) : SaveExerciseResult

    /** Nothing stored: the chosen category does not exist (any more). */
    data object CategoryNotFound : SaveExerciseResult

    /** Nothing stored: the exercise being changed no longer exists. */
    data object NotFound : SaveExerciseResult

    /**
     * Nothing stored: the type change removes values from the history and the user has to confirm [impact] first.
     * [countsChanged] is true when the user had confirmed other numbers.
     */
    data class ConfirmTypeChange(
        val impact: TypeChangeImpact,
        val countsChanged: Boolean,
    ) : SaveExerciseResult

    /**
     * Nothing stored: the weights of logged sets are shown in another unit after the change ([from] to [to]),
     * and the user has to choose a [WeightUnitChangeMode] first.
     */
    data class ChooseWeightUnitMode(
        val from: UnitSystem,
        val to: UnitSystem,
    ) : SaveExerciseResult

    /** Nothing stored: the exercise kept changing while it was being saved. Saving again starts over. */
    data object Changed : SaveExerciseResult
}

/**
 * Creates an exercise ([NEW_EXERCISE]) or changes one, applying the rules:
 *
 * - The name follows [ExerciseRules]: trimmed, not empty, not another exercise's name ignoring case. The
 *   repository checks it again in the transaction that writes, so a name taken at the same moment is reported as
 *   [ExerciseNameError.TAKEN] rather than stored twice.
 * - A type change that removes values from logged sets ([TypeChangeImpact.needsConfirmation]) is only made with
 *   [confirmedTypeChange] equal to what it does now; otherwise the result asks to confirm the current numbers.
 * - A weight unit change that shows logged weights in another unit ([WeightUnitRules.resolve] differs, and the
 *   exercise keeps sets with a weight) is only made with a [WeightUnitDecision] for exactly that change; otherwise
 *   the result asks for one. A change between "app default" and the unit it resolves to asks nothing.
 * - Everything is written in one transaction ([ExerciseRepository.updateExercise]), which checks that the history
 *   is still what was confirmed. If it is not, the change is worked out again from the stored data.
 */
class SaveExerciseUseCase
    @Inject
    constructor(
        private val exercises: ExerciseRepository,
        private val categories: CategoryRepository,
        private val settings: SettingsRepository,
    ) {
        suspend operator fun invoke(
            exerciseId: Long,
            draft: ExerciseDraft,
            confirmedTypeChange: TypeChangeImpact? = null,
            unitDecision: WeightUnitDecision? = null,
        ): SaveExerciseResult {
            val nameError = ExerciseRules.nameError(draft.name, exerciseId, exercises.observeExercises().first())
            return when {
                nameError != null -> SaveExerciseResult.InvalidName(nameError)
                categories.getCategory(draft.categoryId) == null -> SaveExerciseResult.CategoryNotFound
                exerciseId == NEW_EXERCISE -> create(draft)
                else -> change(exerciseId, draft, confirmedTypeChange, unitDecision)
            }
        }

        private suspend fun create(draft: ExerciseDraft): SaveExerciseResult =
            try {
                SaveExerciseResult.Saved(exercises.addExercise(draft.toExercise(NEW_EXERCISE)))
            } catch (_: ExerciseNameTakenException) {
                SaveExerciseResult.InvalidName(ExerciseNameError.TAKEN)
            }

        private suspend fun change(
            exerciseId: Long,
            draft: ExerciseDraft,
            confirmedTypeChange: TypeChangeImpact?,
            unitDecision: WeightUnitDecision?,
        ): SaveExerciseResult {
            var outcome: SaveExerciseResult? = null
            var attempts = 0
            while (outcome == null && attempts < ATTEMPTS) {
                attempts++
                outcome =
                    when (val plan = plan(exerciseId, draft, confirmedTypeChange, unitDecision)) {
                        is Plan.Ask -> plan.result
                        is Plan.Write -> write(exerciseId, plan.update)
                    }
            }
            return outcome ?: SaveExerciseResult.Changed
        }

        /**
         * Writes [update]; null if something changed between reading and writing, so it must be worked out again
         * from what is stored now.
         */
        private suspend fun write(
            exerciseId: Long,
            update: ExerciseUpdate,
        ): SaveExerciseResult? =
            try {
                when (exercises.updateExercise(update)) {
                    ExerciseUpdateResult.Updated -> SaveExerciseResult.Saved(exerciseId)
                    ExerciseUpdateResult.NotFound -> SaveExerciseResult.NotFound
                    ExerciseUpdateResult.Changed -> null
                }
            } catch (_: ExerciseNameTakenException) {
                SaveExerciseResult.InvalidName(ExerciseNameError.TAKEN)
            }

        /** What saving [draft] over the stored exercise needs: a question to the user, or the write itself. */
        private suspend fun plan(
            exerciseId: Long,
            draft: ExerciseDraft,
            confirmedTypeChange: TypeChangeImpact?,
            unitDecision: WeightUnitDecision?,
        ): Plan {
            val stored = exercises.getExercise(exerciseId) ?: return Plan.Ask(SaveExerciseResult.NotFound)
            val history = exercises.getLoggedSets(exerciseId)
            val typeChange =
                if (draft.type == stored.type) null else TypeChangeRules.impact(stored.type, draft.type, history)
            val appSystem = settings.unitSystem.first()
            val from = WeightUnitRules.resolve(stored.weightUnit, appSystem)
            val to = WeightUnitRules.resolve(draft.weightUnit, appSystem)
            // Null while the user still has to choose.
            val mode =
                unitDecision?.takeIf { it.from == from && it.to == to }?.mode
                    ?: WeightUnitChangeMode.CONVERT.takeUnless {
                        from != to && keepsLoggedWeights(stored.type, draft.type, history)
                    }
            return when {
                typeChange != null && typeChange.needsConfirmation && typeChange != confirmedTypeChange -> {
                    Plan.Ask(
                        SaveExerciseResult.ConfirmTypeChange(
                            typeChange,
                            countsChanged =
                                confirmedTypeChange != null,
                        ),
                    )
                }

                mode == null -> {
                    Plan.Ask(SaveExerciseResult.ChooseWeightUnitMode(from, to))
                }

                else -> {
                    Plan.Write(
                        ExerciseUpdate(
                            exercise = draft.toExercise(exerciseId),
                            basedOn = stored,
                            typeChange = typeChange,
                            keepNumbers =
                                WeightRewrite(from, to).takeIf {
                                    mode == WeightUnitChangeMode.KEEP_NUMBERS && from != to && draft.type.hasWeight
                                },
                        ),
                    )
                }
            }
        }

        /** Whether logged weights above zero survive a change from [from] to [to], so their unit matters. */
        private fun keepsLoggedWeights(
            from: ExerciseType,
            to: ExerciseType,
            history: List<WorkoutSet>,
        ): Boolean = from.hasWeight && to.hasWeight && history.any { it.weightKg > 0.0 }

        private sealed interface Plan {
            data class Ask(
                val result: SaveExerciseResult,
            ) : Plan

            data class Write(
                val update: ExerciseUpdate,
            ) : Plan
        }

        private fun ExerciseDraft.toExercise(id: Long) =
            Exercise(
                id = id,
                name = ExerciseRules.normalizedName(name),
                categoryId = categoryId,
                type = type,
                notes = notes.trim(),
                weightUnit = weightUnit,
            )

        companion object {
            /** The id passed to create an exercise instead of changing one. */
            const val NEW_EXERCISE = 0L

            /** How often a change is worked out again when the history changed under it before giving up. */
            private const val ATTEMPTS = 3
        }
    }
