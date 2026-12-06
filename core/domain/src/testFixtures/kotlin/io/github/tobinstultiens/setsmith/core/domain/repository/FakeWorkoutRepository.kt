package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.DoneRefusal
import io.github.tobinstultiens.setsmith.core.domain.calc.DropChainWrites
import io.github.tobinstultiens.setsmith.core.domain.calc.DropWeightRule
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseReplacement
import io.github.tobinstultiens.setsmith.core.domain.calc.PlannedSets
import io.github.tobinstultiens.setsmith.core.domain.calc.SetMove
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetOrder
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetRules
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutOrder
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutRemoval
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.EffortEdit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SetDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.SetDoneResult
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutComment
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutExerciseRemoval
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.LocalDate

/**
 * In-memory [WorkoutRepository] for tests. Keeps the ordering and append contracts of the real one.
 *
 * It also stores the supersets (LOG-11) that [FakeSupersetRepository] reads and writes, as the database keeps both in
 * one file: after every change to the sets, a member that left its day leaves its superset and a superset left with
 * fewer than two members dissolves ([SupersetRules.settled], what the database's triggers do), and reordering the
 * exercises keeps each superset together ([SupersetOrder.reconcile]). Replacing a member gives its place in the
 * superset to the replacement when that has no sets of the day yet.
 *
 * Drops and planned sets (EFF-01) follow the real rules: the reads of history see done sets only, the chain writes
 * apply [DropChainWrites] and [PlannedSets] in one update each, and [markSetDone] rebuilds the marks with
 * [exerciseTypes] (every exercise weight and reps by default).
 */
class FakeWorkoutRepository(
    initialSets: List<WorkoutSet> = emptyList(),
    initialComments: List<WorkoutComment> = emptyList(),
) : WorkoutRepository,
    WorkoutRangeRepository {
    private val sets = MutableStateFlow(initialSets)
    private val comments = MutableStateFlow(initialComments.associateBy { it.date })

    // Members are kept as stored; readers get them in the day's order.
    private val supersets = MutableStateFlow<List<Superset>>(emptyList())

    /** Every stored superset, each with its members in its day's order. */
    val allSupersets: List<Superset> get() = supersets.value.map { it.inDayOrder(sets.value) }

    /** The supersets of [date] in the day's order, each with its members in that order. */
    fun supersetsOn(date: LocalDate): List<Superset> = supersetsOn(date, sets.value, supersets.value)

    /** Every superset with its members in its day's order; emits again whenever they or the sets change. */
    fun observeSupersets(): Flow<List<Superset>> =
        combine(sets, supersets) { all, stored -> stored.map { it.inDayOrder(all) } }

    /**
     * Replaces the stored supersets with what [transform] makes of them, then settles them against the sets like
     * every other write. A superset with id 0 gets a new id. Used by [FakeSupersetRepository].
     */
    fun updateSupersets(transform: (List<Superset>) -> List<Superset>) {
        supersets.update { stored ->
            transform(stored).map { if (it.id == 0L) it.copy(id = nextSupersetId++) else it }
        }
        settle()
    }

    /**
     * Stores [order] as the order of the exercises of [date] (positions 0, 1, 2, ... after reconciling it with what is
     * stored), without regrouping supersets: the caller passes an order that keeps them together.
     */
    fun storeOrder(
        date: LocalDate,
        order: List<Long>,
    ) {
        updateSets { all ->
            val positions = WorkoutOrder.positions(order, WorkoutOrder.exerciseIds(all.filter { it.date == date }))
            all.map { set ->
                if (set.date != date) set else positions[set.exerciseId]?.let { set.copy(exercisePosition = it) } ?: set
            }
        }
    }

    private var nextSupersetId = 1L

    /** The type of an exercise, for the record rule [markSetDone] applies; weight and reps unless a test says else. */
    var exerciseTypes: (Long) -> ExerciseType? = { ExerciseType.WEIGHT_AND_REPS }

    private fun updateSets(transform: (List<WorkoutSet>) -> List<WorkoutSet>) {
        sets.update(transform)
        settle()
    }

    private fun settle() {
        supersets.update { stored ->
            val all = sets.value
            stored.groupBy { it.date }.flatMap { (date, ofDay) ->
                SupersetRules.settled(ofDay, all.filter { it.date == date }.map { it.exerciseId }.toSet())
            }
        }
    }

    private fun Superset.inDayOrder(all: List<WorkoutSet>): Superset {
        val order = WorkoutOrder.exerciseIds(all.filter { it.date == date })
        return copy(exerciseIds = exerciseIds.sortedBy { order.indexOf(it) })
    }

    private fun supersetsOn(
        date: LocalDate,
        all: List<WorkoutSet>,
        stored: List<Superset>,
    ): List<Superset> {
        val order = WorkoutOrder.exerciseIds(all.filter { it.date == date })
        return stored
            .filter { it.date == date }
            .map { it.inDayOrder(all) }
            .sortedBy { superset -> superset.exerciseIds.minOfOrNull { order.indexOf(it) } }
    }

    /** Every stored set, in the order they were added. */
    val allSets: List<WorkoutSet> get() = sets.value

    /** Every stored workout comment, by date. */
    val allComments: List<WorkoutComment> get() = comments.value.values.sortedBy { it.date }

    /** Every stored set and workout comment; emits again when either changes. Used by [FakeHistoryDeletionRepository]. */
    fun observeHistory(): Flow<Pair<List<WorkoutSet>, List<WorkoutComment>>> =
        combine(sets, comments) { all, byDate -> all to byDate.values.sortedBy { it.date } }

    /**
     * The workout times (LOG-10) by date, kept here like the supersets because the database keeps them in the same
     * file as the sets: [FakeWorkoutTimeRepository] reads and writes them, and the fake move and history delete change
     * them as the real ones do.
     */
    val workoutTimes = MutableStateFlow<Map<LocalDate, WorkoutTime>>(emptyMap())

    /** Removes the sets, comments and workout times that match, in one update each. Used by [FakeHistoryDeletionRepository]. */
    fun removeHistory(
        set: (WorkoutSet) -> Boolean,
        comment: (WorkoutComment) -> Boolean,
        time: (WorkoutTime) -> Boolean = { false },
    ) {
        updateSets { all -> all.filterNot(set) }
        comments.update { byDate -> byDate.filterValues { !comment(it) } }
        workoutTimes.update { byDate -> byDate.filterValues { !time(it) } }
    }

    /**
     * Stores [copies] as new sets with the places they carry (order and exercise position), in one update, and
     * returns them with their new ids. Used by [FakeWorkoutTransferRepository].
     */
    fun insertAsGiven(copies: List<WorkoutSet>): List<WorkoutSet> {
        lateinit var stored: List<WorkoutSet>
        updateSets { all ->
            // A drop names its set by its place among the copies (DropChainWrites.batchRef), as the real writer reads.
            val ids = copies.map { nextId++ }
            val links = DropChainWrites.batchLinks(copies, ids)
            stored =
                DropChainWrites.withoutBatchRefs(copies).mapIndexed { index, copy ->
                    copy.copy(id = ids[index], parentSetId = links[ids[index]] ?: copy.parentSetId)
                }
            all + stored
        }
        return stored
    }

    /**
     * Gives every set named in [moves] the date [date] and the order and exercise position of its move, and makes the
     * stored supersets what [supersetsAfter] makes of them, in one update, before the supersets are settled; nothing
     * else of a set changes. Used by [FakeWorkoutTransferRepository].
     */
    fun relocate(
        moves: List<SetMove>,
        date: LocalDate,
        supersetsAfter: (List<Superset>) -> List<Superset> = { it },
    ) {
        val byId = moves.associateBy { it.setId }
        supersets.update(supersetsAfter)
        updateSets { all ->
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
    ): Flow<List<WorkoutSet>> =
        sets.map { all -> WorkoutOrder.sort(PlannedSets.done(all).filter { it.date in from..to }) }

    /**
     * Sets the personal record mark of every set of [exerciseId] to whether its id is in [markedIds] and touches
     * nothing else; returns how many sets changed their mark. Used by [FakeRecordMarkRepository].
     */
    fun replaceMarks(
        exerciseId: Long,
        markedIds: Set<Long>,
    ): Int {
        var changed = 0
        updateSets { all ->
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

    override suspend fun getWorkoutDates(): Set<LocalDate> =
        PlannedSets.done(sets.value).mapTo(mutableSetOf()) { it.date }

    override suspend fun getDatesWithSets(): Set<LocalDate> = sets.value.mapTo(mutableSetOf()) { it.date }

    override suspend fun addDrop(
        parentId: Long,
        drop: WorkoutSet,
    ): WorkoutSet? {
        var stored: WorkoutSet? = null
        updateSets { all ->
            val parent = all.firstOrNull { it.id == parentId } ?: return@updateSets all
            val day = WorkoutOrder.setsOf(all, parent.date, parent.exerciseId)
            val placement = DropChainWrites.dropPlacement(parentId, day) ?: return@updateSets all
            val added =
                drop.copy(
                    id = nextId++,
                    exerciseId = parent.exerciseId,
                    date = parent.date,
                    order = placement.order,
                    exercisePosition = parent.exercisePosition,
                    setType = SetType.DROP,
                    parentSetId = parent.id,
                    isCompleted = false,
                    isPersonalRecord = false,
                    isPlanned = false,
                    effort = null,
                )
            stored = added
            all.map { set -> placement.renumbered[set.id]?.let { set.copy(order = it) } ?: set } + added
        }
        return stored
    }

    override suspend fun addSetWithDrops(
        set: WorkoutSet,
        drops: List<WorkoutSet>,
    ): WorkoutSet {
        val head = addSet(set)
        updateSets { all ->
            all +
                drops.mapIndexed { index, drop ->
                    drop.copy(
                        id = nextId++,
                        exerciseId = head.exerciseId,
                        date = head.date,
                        order = head.order + index + 1,
                        exercisePosition = head.exercisePosition,
                        setType = SetType.DROP,
                        parentSetId = head.id,
                        isCompleted = false,
                        isPersonalRecord = false,
                        isPlanned = head.isPlanned,
                        effort = null,
                    )
                }
        }
        return head
    }

    /** How many times [updateSetValuesAndEffort] ran: each is one write, the values and the effort together. */
    var valueAndEffortWrites = 0
        private set

    override suspend fun updateSetValuesAndEffort(
        set: WorkoutSet,
        effort: EffortEdit,
    ) {
        valueAndEffortWrites++
        updateSets { all ->
            all.map {
                if (it.id == set.id) it.withValuesOf(set).withEffort(effort) else it
            }
        }
    }

    override suspend fun markSetDone(
        id: Long,
        values: SetValues,
        effort: EffortEdit,
        dropWeight: DropWeightRule,
        records: RecordRule,
    ): SetDoneResult {
        val set = sets.value.firstOrNull { it.id == id } ?: return SetDoneResult.Refused(DoneRefusal.NOT_FOUND)
        val day = WorkoutOrder.setsOf(sets.value, set.date, set.exerciseId)
        PlannedSets.doneRefusal(id, day)?.let { return SetDoneResult.Refused(it) }
        val weights = PlannedSets.dropWeightsAfterDone(set, values.weightKg, day, dropWeight)
        updateSets { all ->
            all.map {
                when {
                    it.id == id -> {
                        it
                            .copy(
                                weightKg = values.weightKg,
                                reps = values.reps,
                                distanceMetres = values.distanceMetres,
                                distanceUnit = values.distanceUnit,
                                durationSeconds = values.durationSeconds,
                                isPlanned = false,
                            ).withEffort(effort)
                    }

                    it.id in weights -> {
                        it.copy(weightKg = weights.getValue(it.id))
                    }

                    else -> {
                        it
                    }
                }
            }
        }
        exerciseTypes(set.exerciseId)?.let { type ->
            replaceMarks(set.exerciseId, records.recordIds(type, sets.value.filter { it.exerciseId == set.exerciseId }))
        }
        return SetDoneResult.Done(sets.value.first { it.id == id }, weights.size)
    }

    override suspend fun deletePlannedSets(date: LocalDate): Int {
        val day = sets.value.filter { it.date == date }
        val removed = PlannedSets.removal(day).toSet()
        updateSets { all -> all.filterNot { it.id in removed } }
        return PlannedSets.plannedCount(day)
    }

    override suspend fun getSet(id: Long): WorkoutSet? = sets.value.firstOrNull { it.id == id }

    override suspend fun addSet(set: WorkoutSet): WorkoutSet {
        lateinit var stored: WorkoutSet
        updateSets { all ->
            val day = all.filter { it.date == set.date }
            val lastOrder = day.filter { it.exerciseId == set.exerciseId }.maxOfOrNull { it.order } ?: 0
            val position = WorkoutOrder.positionForNewSet(day, set.exerciseId)
            stored =
                set.copy(
                    id = nextId++,
                    order = lastOrder + 1,
                    exercisePosition = position,
                    effort = Effort.forSet(set.setType, set.effort),
                )
            all + stored
        }
        return stored
    }

    override suspend fun getFirstSetOfPreviousWorkout(
        exerciseId: Long,
        date: LocalDate,
    ): WorkoutSet? {
        val earlier = PlannedSets.done(sets.value).filter { it.exerciseId == exerciseId && it.date < date }
        val latestDate = earlier.maxOfOrNull { it.date } ?: return null
        return earlier.filter { it.date == latestDate }.minWithOrNull(compareBy({ it.order }, { it.id }))
    }

    override suspend fun getLatestSet(exerciseId: Long): WorkoutSet? =
        PlannedSets
            .done(sets.value)
            .filter { it.exerciseId == exerciseId }
            .maxWithOrNull(compareBy({ it.date }, { it.order }, { it.id }))

    override suspend fun updateSetValues(set: WorkoutSet) {
        updateSets { all ->
            all.map { if (it.id == set.id) it.withValuesOf(set) else it }
        }
    }

    override suspend fun updateSetComment(
        id: Long,
        comment: String?,
    ) {
        updateSets { all -> all.map { if (it.id == id) it.copy(comment = comment.orEmpty()) else it } }
    }

    override suspend fun updateSetCompleted(
        id: Long,
        isCompleted: Boolean,
    ) {
        updateSets { all -> all.map { if (it.id == id) it.copy(isCompleted = isCompleted) else it } }
    }

    override suspend fun deleteSet(id: Long): SetDeletion {
        val set = sets.value.firstOrNull { it.id == id } ?: return SetDeletion.Nothing
        val removed = DropChainWrites.deletion(id, WorkoutOrder.setsOf(sets.value, set.date, set.exerciseId)).toSet()
        updateSets { all -> all.filterNot { it.id in removed } }
        return SetDeletion(deleted = true, drops = removed.size - 1)
    }

    override suspend fun reorderSets(
        date: LocalDate,
        exerciseId: Long,
        setIds: List<Long>,
    ) {
        updateSets { all ->
            val stored = WorkoutOrder.setsOf(all, date, exerciseId)
            val orders = WorkoutOrder.renumbered(DropChainWrites.reorder(setIds, stored), stored.map { it.id })
            all.map { set -> orders[set.id]?.let { set.copy(order = it) } ?: set }
        }
    }

    override suspend fun reorderExercises(
        date: LocalDate,
        exerciseIds: List<Long>,
    ) {
        updateSets { all ->
            val stored = WorkoutOrder.exerciseIds(all.filter { it.date == date })
            val groups = supersetsOn(date, all, supersets.value).map { it.exerciseIds }
            val positions = WorkoutOrder.positions(SupersetOrder.reconcile(exerciseIds, stored, groups), stored)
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
        // A replacement with no sets that day takes the replaced exercise's place, in its superset too.
        if (fromExerciseId != toExerciseId && sets.value.none { it.date == date && it.exerciseId == toExerciseId }) {
            supersets.update { stored ->
                stored.map { superset ->
                    if (superset.date != date) {
                        superset
                    } else {
                        superset.copy(
                            exerciseIds = superset.exerciseIds.map { if (it == fromExerciseId) toExerciseId else it },
                        )
                    }
                }
            }
        }
        updateSets { all ->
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
        updateSets { all ->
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

/** This set with the values of [other]; nothing else changes. */
private fun WorkoutSet.withValuesOf(other: WorkoutSet) =
    copy(
        weightKg = other.weightKg,
        reps = other.reps,
        distanceMetres = other.distanceMetres,
        distanceUnit = other.distanceUnit,
        durationSeconds = other.durationSeconds,
    )

/** This set after [edit]: a drop's effort stays none ([Effort.forSet]). */
private fun WorkoutSet.withEffort(edit: EffortEdit) =
    if (edit is EffortEdit.To) copy(effort = Effort.forSet(setType, edit.effort)) else this
