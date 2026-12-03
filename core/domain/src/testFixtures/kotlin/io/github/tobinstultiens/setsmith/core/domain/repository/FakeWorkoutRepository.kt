package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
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

    private var nextId = (initialSets.maxOfOrNull { it.id } ?: 0) + 1

    override fun observeSetsOn(date: LocalDate): Flow<List<WorkoutSet>> =
        sets.map { all ->
            val onDate = all.filter { it.date == date }
            val firstIdPerExercise = onDate.groupBy { it.exerciseId }.mapValues { (_, s) -> s.minOf { it.id } }
            onDate.sortedWith(
                compareBy<WorkoutSet>({ firstIdPerExercise.getValue(it.exerciseId) }, { it.order }, { it.id }),
            )
        }

    override fun observeSetsOn(
        date: LocalDate,
        exerciseId: Long,
    ): Flow<List<WorkoutSet>> =
        sets.map { all ->
            all
                .filter { it.date == date && it.exerciseId == exerciseId }
                .sortedWith(compareBy({ it.order }, { it.id }))
        }

    override fun observeSetsBetween(
        from: LocalDate,
        to: LocalDate,
    ): Flow<List<WorkoutSet>> =
        sets.map { all -> all.filter { it.date in from..to }.sortedWith(compareBy({ it.date }, { it.id })) }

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
            val lastOrder =
                all
                    .filter { it.date == set.date && it.exerciseId == set.exerciseId }
                    .maxOfOrNull { it.order } ?: 0
            stored = set.copy(id = nextId++, order = lastOrder + 1)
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

    override suspend fun updateSet(set: WorkoutSet) {
        sets.update { all -> all.map { if (it.id == set.id) set else it } }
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
