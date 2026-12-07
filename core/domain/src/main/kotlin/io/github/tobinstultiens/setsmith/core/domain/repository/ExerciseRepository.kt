package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseLink
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseRules
import io.github.tobinstultiens.setsmith.core.domain.calc.TypeChangeImpact
import io.github.tobinstultiens.setsmith.core.domain.calc.TypeChangeRules
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseContents
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseUsage
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import kotlinx.coroutines.flow.Flow

/**
 * Stored exercises. All functions are main-safe.
 *
 * Names are unique ignoring case ([ExerciseRules.isNameTaken]): [addExercise] and [updateExercise] check the name
 * against the stored ones and write in one transaction, so two writes at the same time cannot both store a name.
 * Changes that rewrite an exercise's history ([updateExercise], [deleteExercise]) count what they change again in
 * the transaction that writes, and write nothing if that is not what the user confirmed.
 *
 * Every exercise read here carries its equipment (EQP-01, [Exercise.equipment]), stored with the exercise itself, so a
 * list of exercises needs no further query for it. [addExercise] stores the exercise's equipment and [updateExercise]
 * writes the equipment of the update.
 */
interface ExerciseRepository {
    /** All exercises ordered by name, ignoring case; emits again whenever they change. */
    fun observeExercises(): Flow<List<Exercise>>

    /** The exercises of one category ordered by name, ignoring case; emits again whenever they change. */
    fun observeExercisesInCategory(categoryId: Long): Flow<List<Exercise>>

    /** The exercise with [id], or null if there is none. */
    suspend fun getExercise(id: Long): Exercise?

    /**
     * Stores a new exercise, ignoring [Exercise.id], and returns its new id.
     *
     * @throws ExerciseNameTakenException if another exercise has the same name, ignoring case; nothing is stored.
     */
    suspend fun addExercise(exercise: Exercise): Long

    /** Every set logged for the exercise [exerciseId], on any date; empty if it has none or does not exist. */
    suspend fun getLoggedSets(exerciseId: Long): List<WorkoutSet>

    /**
     * Applies [update] in one transaction: every stored field of the exercise (name, notes, link, category, type,
     * weight unit, increment, rest time, default graph, favourite, equipment), and what the type and unit change do
     * to its logged sets. See [ExerciseUpdate] for when nothing is written. The bar weight is not one of them: it keeps
     * the stored value whatever [update] holds, as only [setBarWeight] writes it.
     *
     * @throws ExerciseNameTakenException if another exercise has the same name, ignoring case; nothing is changed.
     */
    suspend fun updateExercise(update: ExerciseUpdate): ExerciseUpdateResult

    /**
     * How many logged sets deleting the exercise [id] would remove, and from how many routines it would be taken
     * out; null if there is no such exercise.
     */
    suspend fun getExerciseContents(id: Long): ExerciseContents?

    /**
     * Deletes the exercise [id] with its logged sets and its places in routine days, but only if it still holds
     * exactly [confirmed] (what the user was shown). Counting and deleting happen in one transaction, so what is
     * removed is what was counted. Workout comments are kept: they belong to the day, not to the exercise.
     */
    suspend fun deleteExercise(
        id: Long,
        confirmed: ExerciseContents,
    ): ExerciseDeletion

    /** Stars ([isFavourite] true) or unstars the exercise [id]; nothing else changes. Does nothing if it is gone. */
    suspend fun setFavourite(
        id: Long,
        isFavourite: Boolean,
    )

    /**
     * Stores [notes] and [link] as the exercise [id]'s notes and link (the notes panel of the training screen), both
     * trimmed; nothing else of the exercise changes. The link must be accepted by [ExerciseLink]. False if there is
     * no such exercise.
     *
     * @throws IllegalArgumentException if [link] is not accepted; nothing is stored.
     */
    suspend fun updateNotes(
        id: Long,
        notes: String,
        link: String,
    ): Boolean

    /**
     * Stores [barWeightKg] as the exercise [id]'s own bar weight for the plate calculator (TLS-03), in kilograms;
     * null goes back to the default bar. Nothing else of the exercise changes. False if there is no such exercise.
     *
     * @throws IllegalArgumentException if [barWeightKg] is not null and not above zero; nothing is stored.
     */
    suspend fun setBarWeight(
        id: Long,
        barWeightKg: Double?,
    ): Boolean

    /**
     * The usage of every exercise that has at least one set, by exercise id: the number of days with a set of it
     * and the latest such day. Counted in one query for all exercises; emits again whenever sets change.
     */
    fun observeExerciseUsage(): Flow<Map<Long, ExerciseUsage>>
}

/**
 * A change to the stored exercise with the id of [exercise], planned from [basedOn] (the exercise as it was read
 * when the change was worked out).
 *
 * In one transaction the repository checks that the stored exercise still has the type and weight unit of
 * [basedOn], and, if the type changes, that [TypeChangeRules.impact] on the sets logged now equals [typeChange] (what
 * the user confirmed, or the impact that needed no confirmation). Then it removes the fields the type no longer
 * records from every set, deletes the sets [TypeChangeRules.isDeleted] names, rewrites the stored kilograms with
 * [WeightUnitRules.keptNumberKilograms] when [keepNumbers] is given, and stores the exercise. Otherwise it writes
 * nothing and reports [ExerciseUpdateResult.Changed].
 *
 * @property typeChange required when the type of [exercise] differs from the type of [basedOn].
 * @property keepNumbers the units the weights were and will be shown in, when the logged numbers are kept
 *   (`WeightUnitChangeMode.KEEP_NUMBERS`); null when stored kilograms stay as they are.
 */
data class ExerciseUpdate(
    val exercise: Exercise,
    val basedOn: Exercise,
    val typeChange: TypeChangeImpact? = null,
    val keepNumbers: WeightRewrite? = null,
)

/** The weights of an exercise were shown in [from] and will be shown in [to]; the shown numbers stay. */
data class WeightRewrite(
    val from: UnitSystem,
    val to: UnitSystem,
)

/** The outcome of [ExerciseRepository.updateExercise]. */
sealed interface ExerciseUpdateResult {
    /** Everything in the update was written. */
    data object Updated : ExerciseUpdateResult

    /** Nothing was written: the exercise or its history is no longer what the update was planned from. */
    data object Changed : ExerciseUpdateResult

    /** Nothing was written: the exercise does not exist (any more). */
    data object NotFound : ExerciseUpdateResult
}

/** Thrown when an exercise would get a name that another exercise already has, ignoring case. */
class ExerciseNameTakenException(
    name: String,
) : IllegalArgumentException("An exercise named \"$name\" already exists")
