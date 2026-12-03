package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseReplacement
import io.github.tobinstultiens.setsmith.core.domain.calc.SetMove
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutOrder
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutRemoval
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseRemoval
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.LocalDate

/** In-memory [WorkoutRepository] for tests. Keeps the ordering and append contracts of the real one. */
class FakeWorkoutRepository(
    initialSets: List<WorkoutSet> = emptyList(),
    initialComments: List<WorkoutComment> = emptyList(),
) : WorkoutRepository,
    WorkoutRangeRepository {
    private val sets = MutableStateFlow(initialSets)
    private val comments = MutableStateFlow(initialComments.associateBy { it.date })

    /** Every stored set, in the order they were added. */
    val allSets: List<WorkoutSet> get() = sets.value

    /** Every stored workout comment, by date. */
    val allComments: List<WorkoutComment> get() = comments.value.values.sortedBy { it.date }

    /** Every stored set and workout comment; emits again when either changes. Used by [FakeHistoryDeletionRepository]. */
    fun observeHistory(): Flow<Pair<List<WorkoutSet>, List<WorkoutComment>>> =
        combine(sets, comments) { all, byDate -> all to byDate.values.sortedBy { it.date } }

    /** Removes the sets and comments that match, in one update each. Used by [FakeHistoryDeletionRepository]. */
    fun removeHistory(
        set: (WorkoutSet) -> Boolean,
        comment: (WorkoutComment) -> Boolean,
    ) {
        sets.update { all -> all.filterNot(set) }
        comments.update { byDate -> byDate.filterValues { !comment(it) } }
    }

    /**
     * Stores [copies] as new sets with the places they carry (order and exercise position), in one update, and
     * returns them with their new ids. Used by [FakeWorkoutTransferRepository].
     */
    fun insertAsGiven(copies: List<WorkoutSet>): List<WorkoutSet> {
        lateinit var stored: List<WorkoutSet>
        sets.update { all ->
            stored = copies.map { it.copy(id = nextId++) }
            all + stored
        }
        return stored
    }

    /**
     * Gives every set named in [moves] the date [date] and the order and exercise position of its move, in one
     * update; nothing else of a set changes. Used by [FakeWorkoutTransferRepository].
     */
    fun relocate(
        moves: List<SetMove>,
        date: LocalDate,
    ) {
        val byId = moves.associateBy { it.setId }
        sets.update { all ->
            all.map { set ->
                byId[set.id]?.let { set.copy(date = date, order = it.order, exercisePosition = it.exercisePosition) }
                    ?: set
            }
        }
    }

    private var nextId = (initialSets.maxOfOrNull { it.id } ?: 0) + 1

    override fun observeSetsOn(date: LocalDate): Flow<List<WorkoutSet>> =
        sets.map { all -> WorkoutOrder.sort(all.filter { it.date == date }) }

    override fun observeSetsOn(
        date: LocalDate,
        exerciseId: Long,
    ): Flow<List<WorkoutSet>> = sets.map { all -> WorkoutOrder.setsOf(all, date, exerciseId) }

    override fun observeSetsBetween(
        from: LocalDate,
        to: LocalDate,
    ): Flow<List<WorkoutSet>> = sets.map { all -> WorkoutOrder.sort(all.filter { it.date in from..to }) }

    /**
     * Sets the personal record mark of every set of [exerciseId] to whether its id is in [markedIds] and touches
     * nothing else; returns how many sets changed their mark. Used by [FakeRecordMarkRepository].
     */
    fun replaceMarks(
        exerciseId: Long,
        markedIds: Set<Long>,
    ): Int {
        var changed = 0
        sets.update { all ->
            all.map { set ->
                val marked = set.id in markedIds
                if (set.exerciseId != exerciseId || set.isPersonalRecord == marked) {
                    set
                } else {
                    changed++
                    set.copy(isPersonalRecord = marked)
                }
            }
        }
        return changed
    }

    override suspend fun getWorkoutDates(): Set<LocalDate> = sets.value.mapTo(mutableSetOf()) { it.date }

    override suspend fun getSet(id: Long): WorkoutSet? = sets.value.firstOrNull { it.id == id }

    override suspend fun addSet(set: WorkoutSet): WorkoutSet {
        lateinit var stored: WorkoutSet
        sets.update { all ->
            val day = all.filter { it.date == set.date }
            val lastOrder = day.filter { it.exerciseId == set.exerciseId }.maxOfOrNull { it.order } ?: 0
            val position = WorkoutOrder.positionForNewSet(day, set.exerciseId)
            stored = set.copy(id = nextId++, order = lastOrder + 1, exercisePosition = position)
            all + stored
        }
        return stored
    }

    override suspend fun getFirstSetOfPreviousWorkout(
        exerciseId: Long,
        date: LocalDate,
    ): WorkoutSet? {
        val earlier = sets.value.filter { it.exerciseId == exerciseId && it.date < date }
        val latestDate = earlier.maxOfOrNull { it.date } ?: return null
        return earlier.filter { it.date == latestDate }.minWithOrNull(compareBy({ it.order }, { it.id }))
    }

    override suspend fun getLatestSet(exerciseId: Long): WorkoutSet? =
        sets.value
            .filter { it.exerciseId == exerciseId }
            .maxWithOrNull(compareBy({ it.date }, { it.order }, { it.id }))

    override suspend fun updateSetValues(set: WorkoutSet) {
        sets.update { all ->
            all.map {
                if (it.id == set.id) {
                    it.copy(
                        weightKg = set.weightKg,
                        reps = set.reps,
                        distanceMetres = set.distanceMetres,
                        distanceUnit = set.distanceUnit,
                        durationSeconds = set.durationSeconds,
                    )
                } else {
                    it
                }
            }
        }
    }

    override suspend fun updateSetComment(
        id: Long,
        comment: String?,
    ) {
        sets.update { all -> all.map { if (it.id == id) it.copy(comment = comment.orEmpty()) else it } }
    }

    override suspend fun updateSetCompleted(
        id: Long,
        isCompleted: Boolean,
    ) {
        sets.update { all -> all.map { if (it.id == id) it.copy(isCompleted = isCompleted) else it } }
    }

    override suspend fun deleteSet(id: Long) {
        sets.update { all -> all.filterNot { it.id == id } }
    }

    override suspend fun reorderSets(
        date: LocalDate,
        exerciseId: Long,
        setIds: List<Long>,
    ) {
        sets.update { all ->
            val orders = WorkoutOrder.renumbered(setIds, WorkoutOrder.setsOf(all, date, exerciseId).map { it.id })
            all.map { set -> orders[set.id]?.let { set.copy(order = it) } ?: set }
        }
    }

    override suspend fun reorderExercises(
        date: LocalDate,
        exerciseIds: List<Long>,
    ) {
        sets.update { all ->
            val stored = WorkoutOrder.exerciseIds(all.filter { it.date == date })
            val positions = WorkoutOrder.positions(exerciseIds, stored)
            all.map { set ->
                if (set.date != date) set else positions[set.exerciseId]?.let { set.copy(exercisePosition = it) } ?: set
            }
        }
    }

    override suspend fun moveSetsToExercise(
        date: LocalDate,
        fromExerciseId: Long,
        toExerciseId: Long,
    ): Int {
        var moved = 0
        sets.update { all ->
            val moves = ExerciseReplacement.moves(all.filter { it.date == date }, fromExerciseId, toExerciseId)
            moved = moves.size
            val byId = moves.associateBy { it.setId }
            all.map { set ->
                byId[set.id]?.let {
                    set.copy(exerciseId = toExerciseId, order = it.order, exercisePosition = it.exercisePosition)
                } ?: set
            }
        }
        return moved
    }

    override suspend fun deleteExercisesOn(
        date: LocalDate,
        exerciseIds: List<Long>,
        confirmed: WorkoutExerciseRemoval,
    ): WorkoutExerciseDeletion {
        lateinit var result: WorkoutExerciseDeletion
        sets.update { all ->
            val current = WorkoutRemoval.of(all.filter { it.date == date }, exerciseIds)
            if (current == confirmed) {
                result = WorkoutExerciseDeletion.Deleted(current)
                all.filterNot { it.date == date && it.exerciseId in exerciseIds }
            } else {
                result = WorkoutExerciseDeletion.Changed(current)
                all
            }
        }
        return result
    }

    override fun observeWorkoutComment(date: LocalDate): Flow<WorkoutComment?> = comments.map { it[date] }

    override suspend fun getWorkoutComments(
        from: LocalDate,
        to: LocalDate,
    ): List<WorkoutComment> =
        comments.value.values
            .filter { it.date in from..to }
            .sortedBy { it.date }

    override suspend fun saveWorkoutComment(comment: WorkoutComment) {
        comments.update { it + (comment.date to comment) }
    }

    override suspend fun deleteWorkoutComment(date: LocalDate) {
        comments.update { it - date }
    }
}
