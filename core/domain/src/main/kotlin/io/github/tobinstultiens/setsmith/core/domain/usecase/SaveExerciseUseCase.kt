package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseIncrement
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseLink
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseNameError
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseRules
import io.github.tobinstultiens.setsmith.core.domain.calc.GraphMetric
import io.github.tobinstultiens.setsmith.core.domain.calc.LinkError
import io.github.tobinstultiens.setsmith.core.domain.calc.RestTime
import io.github.tobinstultiens.setsmith.core.domain.calc.TypeChangeImpact
import io.github.tobinstultiens.setsmith.core.domain.calc.TypeChangeRules
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitChangeMode
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.CategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseNameTakenException
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdate
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdateResult
import io.github.tobinstultiens.setsmith.core.domain.repository.GoalRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WeightRewrite
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * What the user entered in the exercise editor. The name, notes and link are stored trimmed.
 *
 * @property weightIncrement the typed weight increment, in the unit the exercise's weights are shown in after saving;
 *   null for an empty field (the app's increment). Only read when [weightIncrementEdited]: an increment the user did
 *   not touch keeps its stored kilograms (see `ExerciseIncrement.toStored`).
 * @property restSeconds the default rest time; 0 means the app's default.
 * @property defaultGraph the default graph; one that does not apply to [type] is not stored.
 * @property equipment the exercise's equipment (EQP-01), empty for none ("Other"); null when the form does not edit
 *   it: a new exercise then gets none, and a change keeps what is stored.
 */
data class ExerciseDraft(
    val name: String,
    val notes: String,
    val categoryId: Long,
    val type: ExerciseType,
    val weightUnit: ExerciseWeightUnit,
    val link: String = "",
    val weightIncrement: Double? = null,
    val weightIncrementEdited: Boolean = false,
    val restSeconds: Long = 0,
    val defaultGraph: GraphMetric? = null,
    val isFavourite: Boolean = false,
    val equipment: Set<Equipment>? = null,
) {
    /** Whether the link, increment and rest time may be stored ([ExerciseLink], [ExerciseIncrement], [RestTime]). */
    val hasValidExtras: Boolean
        get() =
            ExerciseLink.error(link) == null &&
                (!weightIncrementEdited || ExerciseIncrement.error(weightIncrement) == null) &&
                RestTime.error(restSeconds) == null
}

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

    /**
     * Nothing stored: the link ([linkError], null if it is accepted), the weight increment or the rest time is not
     * accepted. The editor shows the errors at the fields and keeps Save off, so this only guards the write.
     */
    data class InvalidExtras(
        val linkError: LinkError?,
    ) : SaveExerciseResult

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
 * - A type change that removes values from logged sets or deletes goals of the exercise whose type no longer applies
 *   ([TypeChangeImpact.needsConfirmation]) is only made with [confirmedTypeChange] equal to what it does now;
 *   otherwise the result asks to confirm the current numbers.
 * - A weight unit change that shows logged weights in another unit ([WeightUnitRules.resolve] differs, and the
 *   exercise keeps sets with a weight) is only made with a [WeightUnitDecision] for exactly that change; otherwise
 *   the result asks for one. A change between "app default" and the unit it resolves to asks nothing.
 * - The link must be accepted by [ExerciseLink], the increment by [ExerciseIncrement] and the rest time by [RestTime]
 *   ([ExerciseDraft.hasValidExtras]). An increment the user did not touch follows the weight unit change like the
 *   logged weights do ([ExerciseIncrement.toStored]); a default graph that does not apply to the new type is cleared
 *   ([GraphMetric.keptFor]), in the same write.
 * - The equipment (EQP-01) is [ExerciseDraft.equipment] when the draft has one; otherwise a new exercise has none and a
 *   change keeps the stored set. It is written with the rest, so the exercise and its equipment never disagree.
 * - Everything is written in one transaction ([ExerciseRepository.updateExercise]), which checks that the history
 *   is still what was confirmed. If it is not, the change is worked out again from the stored data.
 */
class SaveExerciseUseCase
    @Inject
    constructor(
        private val exercises: ExerciseRepository,
        private val categories: CategoryRepository,
        private val settings: SettingsRepository,
        private val goals: GoalRepository,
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
                !draft.hasValidExtras -> SaveExerciseResult.InvalidExtras(ExerciseLink.error(draft.link))
                categories.getCategory(draft.categoryId) == null -> SaveExerciseResult.CategoryNotFound
                exerciseId == NEW_EXERCISE -> create(draft)
                else -> change(exerciseId, draft, confirmedTypeChange, unitDecision)
            }
        }

        private suspend fun create(draft: ExerciseDraft): SaveExerciseResult =
            try {
                val unit = WeightUnitRules.resolve(draft.weightUnit, settings.unitSystem.first())
                val exercise = draft.toExercise(NEW_EXERCISE, stored = null, unit, unit, WeightUnitChangeMode.CONVERT)
                SaveExerciseResult.Saved(exercises.addExercise(exercise))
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
                if (draft.type == stored.type) {
                    null
                } else {
                    val goalTypes =
                        goals
                            .observeGoals()
                            .first()
                            .filter { it.exerciseId == exerciseId }
                            .map { it.type }
                    TypeChangeRules.impact(stored.type, draft.type, history, goalTypes)
                }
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
                            exercise = draft.toExercise(exerciseId, stored, from, to, mode),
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

        /**
         * The exercise to store for this draft over [stored] (null for a new one), whose weights were shown in [from]
         * and will be shown in [to]; [mode] is what the unit change does to the logged weights.
         */
        private fun ExerciseDraft.toExercise(
            id: Long,
            stored: Exercise?,
            from: UnitSystem,
            to: UnitSystem,
            mode: WeightUnitChangeMode,
        ) = Exercise(
            id = id,
            name = ExerciseRules.normalizedName(name),
            categoryId = categoryId,
            type = type,
            notes = notes.trim(),
            weightUnit = weightUnit,
            link = ExerciseLink.normalize(link),
            weightIncrementKg =
                ExerciseIncrement.toStored(
                    storedKg = stored?.weightIncrementKg,
                    typed = weightIncrement,
                    typedEdited = weightIncrementEdited || stored == null,
                    from = from,
                    to = to,
                    mode = mode,
                ),
            restSeconds = RestTime.toStored(restSeconds),
            defaultGraph = GraphMetric.keptFor(defaultGraph, type),
            isFavourite = isFavourite,
            // The editor does not show the bar weight (TLS-03): it stays as the plate calculator stored it.
            barWeightKg = stored?.barWeightKg,
            equipment = equipment ?: stored?.equipment.orEmpty(),
        )

        companion object {
            /** The id passed to create an exercise instead of changing one. */
            const val NEW_EXERCISE = 0L

            /** How often a change is worked out again when the history changed under it before giving up. */
            private const val ATTEMPTS = 3
        }
    }
