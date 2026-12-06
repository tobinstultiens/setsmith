package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseLink
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseRules
import io.github.tobinstultiens.setsmith.core.domain.calc.PlannedSets
import io.github.tobinstultiens.setsmith.core.domain.calc.SetCounting
import io.github.tobinstultiens.setsmith.core.domain.calc.TypeChangeRules
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseContents
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseUsage
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * In-memory [ExerciseRepository] for tests. Keeps the contracts of the real one: the ordering, names unique
 * ignoring case, and updates and deletes that only write when the history is what was confirmed.
 *
 * The logged sets it rewrites and counts are its own ([loggedSets], given with [initialSets] or [setLoggedSets]);
 * they are not shared with a [FakeWorkoutRepository], except for reading: with [sharedWorkouts], [getLoggedSets] reads
 * the sets of that repository (for tests where one screen logs sets and another reads them back); the usage
 * ([observeExerciseUsage]) is counted from the same sets. [routineCounts] says in how many routines an exercise is,
 * for the delete confirmation.
 *
 * Goals (PRG-07) live in a [FakeGoalRepository] made on this repository, as the database keeps both in one file: a
 * type change counts and deletes the goals that no longer apply, and deleting an exercise deletes its goals.
 */
class FakeExerciseRepository(
    initial: List<Exercise> = emptyList(),
    initialSets: List<WorkoutSet> = emptyList(),
    private val sharedWorkouts: FakeWorkoutRepository? = null,
) : ExerciseRepository {
    private val exercises = MutableStateFlow(initial)
    private val sets = MutableStateFlow(initialSets)
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0) + 1

    /** Every update that was written, in order. */
    val writtenUpdates = mutableListOf<ExerciseUpdate>()

    /** In how many routines each exercise is, by id (none when missing); deleting an exercise reports it. */
    val routineCounts = mutableMapOf<Long, Int>()

    /** How often [observeExerciseUsage] was asked for: the usage is one query, asked for only while it is shown. */
    var usageQueries = 0
        private set

    /** The sets this repository holds, of every exercise. */
    val loggedSets: List<WorkoutSet> get() = sets.value

    /** The goals of the exercises, once a [FakeGoalRepository] was made on this repository. */
    internal var goals: FakeGoalRepository? = null

    /** Every done set [getLoggedSets] reads from, of every exercise; emits again whenever they change. */
    fun observeLoggedSets(): Flow<List<WorkoutSet>> =
        (sharedWorkouts?.observeHistory()?.map { it.first } ?: sets).map(PlannedSets::done)

    /** Replaces the logged sets of the exercise [exerciseId] with [logged]. */
    fun setLoggedSets(
        exerciseId: Long,
        logged: List<WorkoutSet>,
    ) {
        sets.update { all -> all.filterNot { it.exerciseId == exerciseId } + logged }
    }

    override fun observeExercises(): Flow<List<Exercise>> = exercises.map { it.sortedByName() }

    override fun observeExercisesInCategory(categoryId: Long): Flow<List<Exercise>> =
        exercises.map { all -> all.filter { it.categoryId == categoryId }.sortedByName() }

    override suspend fun getExercise(id: Long): Exercise? = exercises.value.firstOrNull { it.id == id }

    override suspend fun addExercise(exercise: Exercise): Long {
        checkName(exercise.name, exceptId = null)
        val id = nextId++
        exercises.update { it + exercise.copy(id = id) }
        return id
    }

    override suspend fun getLoggedSets(exerciseId: Long): List<WorkoutSet> = PlannedSets.done(allSetsOf(exerciseId))

    /** Every set of [exerciseId], done or planned (EFF-01): what a type change rewrites. */
    private fun allSetsOf(exerciseId: Long): List<WorkoutSet> =
        (sharedWorkouts?.allSets ?: sets.value).filter { it.exerciseId == exerciseId }

    override suspend fun updateExercise(update: ExerciseUpdate): ExerciseUpdateResult {
        val updated = update.exercise
        val current = getExercise(updated.id) ?: return ExerciseUpdateResult.NotFound
        checkName(updated.name, exceptId = updated.id)
        val unchangedBasis = current.type == update.basedOn.type && current.weightUnit == update.basedOn.weightUnit
        val history = allSetsOf(updated.id)
        val goalTypes = goals?.goalsOf(updated.id).orEmpty().map { it.type }
        val impact =
            if (updated.type == current.type) {
                null
            } else {
                TypeChangeRules.impact(current.type, updated.type, history, goalTypes)
            }
        if (!unchangedBasis || impact != update.typeChange) return ExerciseUpdateResult.Changed
        if (impact != null) goals?.removeWhere { it.exerciseId == updated.id && !it.type.appliesTo(updated.type) }
        val deleted =
            if (impact !=
                null
            ) {
                TypeChangeRules.deletedIds(history, current.type, updated.type)
            } else {
                emptySet()
            }
        val rewritten =
            history
                .filterNot { it.id in deleted }
                .map { set -> set.rewritten(current, updated, update.keepNumbers) }
        setLoggedSets(updated.id, rewritten)
        // Only setBarWeight writes the bar weight (TLS-03), as in the real repository.
        val stored = updated.copy(barWeightKg = current.barWeightKg)
        exercises.update { all -> all.map { if (it.id == updated.id) stored else it } }
        writtenUpdates += update
        return ExerciseUpdateResult.Updated
    }

    override suspend fun getExerciseContents(id: Long): ExerciseContents? =
        if (getExercise(id) == null) {
            null
        } else {
            ExerciseContents(SetCounting.count(allSetsOf(id)), routineCounts[id] ?: 0, goals?.goalsOf(id)?.size ?: 0)
        }

    override suspend fun deleteExercise(
        id: Long,
        confirmed: ExerciseContents,
    ): ExerciseDeletion {
        val current = getExerciseContents(id) ?: return ExerciseDeletion.NotFound
        if (current != confirmed) return ExerciseDeletion.Changed(current)
        sets.update { all -> all.filterNot { it.exerciseId == id } }
        exercises.update { all -> all.filterNot { it.id == id } }
        goals?.removeWhere { it.exerciseId == id }
        routineCounts.remove(id)
        return ExerciseDeletion.Deleted(current)
    }

    override suspend fun setFavourite(
        id: Long,
        isFavourite: Boolean,
    ) {
        exercises.update { all -> all.map { if (it.id == id) it.copy(isFavourite = isFavourite) else it } }
    }

    override suspend fun updateNotes(
        id: Long,
        notes: String,
        link: String,
    ): Boolean {
        require(ExerciseLink.isValid(link)) { "not an http or https address" }
        if (getExercise(id) == null) return false
        exercises.update { all ->
            all.map { if (it.id == id) it.copy(notes = notes.trim(), link = ExerciseLink.normalize(link)) else it }
        }
        return true
    }

    override suspend fun setBarWeight(
        id: Long,
        barWeightKg: Double?,
    ): Boolean {
        require(barWeightKg == null || (barWeightKg.isFinite() && barWeightKg > 0.0)) { "not a bar weight" }
        if (getExercise(id) == null) return false
        exercises.update { all -> all.map { if (it.id == id) it.copy(barWeightKg = barWeightKg) else it } }
        return true
    }

    override fun observeExerciseUsage(): Flow<Map<Long, ExerciseUsage>> {
        usageQueries++
        val source = sharedWorkouts?.observeHistory()?.map { it.first } ?: sets
        return source.map { all ->
            all.groupBy { it.exerciseId }.mapValues { (_, logged) ->
                ExerciseUsage(logged.map { it.date }.distinct().size, logged.maxOf { it.date })
            }
        }
    }

    private fun WorkoutSet.rewritten(
        current: Exercise,
        updated: Exercise,
        keepNumbers: WeightRewrite?,
    ): WorkoutSet {
        val values = if (updated.type == current.type) SetValues.of(this) else SetValues.of(this).forType(updated.type)
        val weightKg =
            keepNumbers?.let { WeightUnitRules.keptNumberKilograms(values.weightKg, it.from, it.to) } ?: values.weightKg
        return copy(
            weightKg = weightKg,
            reps = values.reps,
            distanceMetres = values.distanceMetres,
            distanceUnit = values.distanceUnit,
            durationSeconds = values.durationSeconds,
        )
    }

    private fun checkName(
        name: String,
        exceptId: Long?,
    ) {
        val others = exercises.value.filter { it.id != exceptId }.map { it.name }
        if (ExerciseRules.isNameTaken(name, others)) throw ExerciseNameTakenException(name)
    }

    private fun List<Exercise>.sortedByName() = sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
}
