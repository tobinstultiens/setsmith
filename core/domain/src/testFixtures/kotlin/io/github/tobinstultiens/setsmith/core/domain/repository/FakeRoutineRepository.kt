package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.ListOrdering
import io.github.tobinstultiens.setsmith.core.domain.calc.PredefinedPlanRules
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineRules
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetOrder
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetRules
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.PlanWriteResult
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedExercise
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedSuperset
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSet
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineContents
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDay
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDayDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDaySummary
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineExercise
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineSummary
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineSuperset
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetWriteResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * In-memory [RoutineRepository], [RoutineDayRepository], [RoutineExerciseRepository], [PredefinedSetRepository] and
 * [RoutineSupersetRepository] for tests, all in one object like the Room implementations on one database. Keeps the
 * contracts of the real ones: names unique ignoring case, days, exercises and predefined sets in position order with
 * new ones at the end, reorders reconciled with what is stored and keeping supersets together, moves only within a
 * routine (taking the exercise out of its superset), full copies (with the predefined sets and supersets), counted
 * deletes and the cascades from a routine to its days, their exercises, their predefined sets and supersets, which
 * dissolve below two members as the database's triggers make them. The superset writes are in
 * [FakeRoutineSupersets].
 *
 * [exerciseExists] decides which exercise ids [addExercisesToDay] accepts (all of them unless a test says
 * otherwise); [removeExerciseEverywhere] does what deleting an exercise from the database does to the routines.
 */
class FakeRoutineRepository(
    private val exerciseExists: suspend (Long) -> Boolean = { true },
) : RoutineRepository,
    RoutineDayRepository,
    RoutineExerciseRepository,
    PredefinedSetRepository,
    RoutineSupersetRepository {
    internal data class Data(
        val routines: List<Routine> = emptyList(),
        val days: List<RoutineDay> = emptyList(),
        val exercises: List<RoutineExercise> = emptyList(),
        val sets: List<PredefinedSet> = emptyList(),
        val supersets: List<RoutineSuperset> = emptyList(),
    ) {
        /**
         * Without the predefined sets whose routine exercise is gone, as the foreign key cascades, and with the
         * members of supersets that are gone or in another day taken out and a superset below two members
         * dissolved, as the triggers do.
         */
        fun cascaded(): Data {
            val dayOf = exercises.associate { it.id to it.dayId }
            val kept =
                supersets
                    .map { superset ->
                        val members = superset.routineExerciseIds.filter { dayOf[it] == superset.dayId }
                        superset.copy(routineExerciseIds = members)
                    }.filter { it.routineExerciseIds.size >= SupersetRules.MIN_EXERCISES }
            return copy(sets = sets.filter { set -> set.routineExerciseId in dayOf }, supersets = kept)
        }

        /** The routine exercises of [dayId] in order. */
        fun exercisesOf(dayId: Long): List<RoutineExercise> =
            exercises.filter { it.dayId == dayId }.sortedWith(compareBy({ it.position }, { it.id }))

        /** The supersets of [dayId], their members and the supersets in the day's order. */
        fun supersetsOf(dayId: Long): List<RoutineSuperset> {
            val order = exercisesOf(dayId).map { it.id }
            return supersets
                .filter { it.dayId == dayId }
                .map { it.copy(routineExerciseIds = it.routineExerciseIds.sortedBy(order::indexOf)) }
                .sortedBy { order.indexOf(it.routineExerciseIds.first()) }
        }

        /** With the exercises of the day [dayId] given the positions 0, 1, ... of [order]. */
        fun withOrder(
            dayId: Long,
            order: List<Long>,
        ): Data =
            copy(
                exercises =
                    exercises.map { entry ->
                        val position = order.indexOf(entry.id)
                        if (entry.dayId == dayId && position >= 0) entry.copy(position = position) else entry
                    },
            )
    }

    internal val data = MutableStateFlow(Data())
    private var nextId = 1L

    internal fun newId(): Long = nextId++

    private val routineSupersets = FakeRoutineSupersets(this)

    /** Every predefined set stored, in no particular order. */
    val allPredefinedSets: List<PredefinedSet> get() = data.value.sets

    /** The ids of every reorder written (days and exercises alike), in order, to check one write per drop. */
    val reorders = mutableListOf<List<Long>>()

    /**
     * The names of the predefined-set writes called, in order, to check that a change is one write (EFF-04); a
     * combined write counts once, not with the single writes it is made of.
     */
    val predefinedSetWrites = mutableListOf<String>()

    // Routines.

    override fun observeRoutines(): Flow<List<RoutineSummary>> =
        data.map { all ->
            all.routines
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
                .map { routine -> RoutineSummary(routine, all.days.count { it.routineId == routine.id }) }
        }

    override fun observeRoutine(id: Long): Flow<Routine?> =
        data.map { all -> all.routines.firstOrNull { it.id == id } }.distinctUntilChanged()

    override suspend fun addRoutine(routine: Routine): Long {
        checkName(routine.name, exceptId = null)
        val id = nextId++
        data.update { it.copy(routines = it.routines + routine.copy(id = id)) }
        return id
    }

    override suspend fun updateRoutine(routine: Routine): Boolean {
        if (data.value.routines.none { it.id == routine.id }) return false
        checkName(routine.name, exceptId = routine.id)
        data.update { all -> all.copy(routines = all.routines.map { if (it.id == routine.id) routine else it }) }
        return true
    }

    override suspend fun copyRoutine(
        id: Long,
        name: String,
    ): Long? {
        val original = data.value.routines.firstOrNull { it.id == id } ?: return null
        checkName(name, exceptId = null)
        val copyId = nextId++
        var all = data.value.copy(routines = data.value.routines + original.copy(id = copyId, name = name))
        for (day in daysOf(id)) all = all.withCopyOf(day, day.copy(id = nextId++, routineId = copyId))
        data.value = all
        return copyId
    }

    /** With [copy] stored as a full copy of [day]: its exercises, their predefined sets and its supersets. */
    private fun Data.withCopyOf(
        day: RoutineDay,
        copy: RoutineDay,
    ): Data {
        val copied = exercisesOf(day.id).associate { it.id to it.copy(id = nextId++, dayId = copy.id) }
        val copiedSets =
            copied.flatMap { (id, entry) ->
                setsOf(id).map { it.copy(id = nextId++, routineExerciseId = entry.id) }
            }
        val copiedSupersets =
            supersetsOf(day.id).map { superset ->
                val members = superset.routineExerciseIds.map { copied.getValue(it).id }
                superset.copy(id = nextId++, dayId = copy.id, routineExerciseIds = members)
            }
        return copy(
            days = days + copy,
            exercises = exercises + copied.values,
            sets = sets + copiedSets,
            supersets = supersets + copiedSupersets,
        )
    }

    override suspend fun getRoutineContents(id: Long): RoutineContents? {
        if (data.value.routines.none { it.id == id }) return null
        val dayIds = daysOf(id).map { it.id }.toSet()
        return RoutineContents(dayIds.size, data.value.exercises.count { it.dayId in dayIds })
    }

    override suspend fun deleteRoutine(
        id: Long,
        confirmed: RoutineContents,
    ): RoutineDeletion {
        val current = getRoutineContents(id) ?: return RoutineDeletion.NotFound
        if (current != confirmed) return RoutineDeletion.Changed(current)
        val dayIds = daysOf(id).map { it.id }.toSet()
        data.update { all ->
            Data(
                routines = all.routines.filterNot { it.id == id },
                days = all.days.filterNot { it.id in dayIds },
                exercises = all.exercises.filterNot { it.dayId in dayIds },
                sets = all.sets,
            ).cascaded()
        }
        return RoutineDeletion.Deleted(current)
    }

    // Days.

    override fun observeDays(routineId: Long): Flow<List<RoutineDaySummary>> =
        data.map { all ->
            all.days
                .filter { it.routineId == routineId }
                .sortedWith(compareBy({ it.position }, { it.id }))
                .map { day -> RoutineDaySummary(day, all.exercises.count { it.dayId == day.id }) }
        }

    override fun observeDay(id: Long): Flow<RoutineDay?> =
        data.map { all -> all.days.firstOrNull { it.id == id } }.distinctUntilChanged()

    override suspend fun addDay(
        routineId: Long,
        name: String,
    ): Long? {
        if (data.value.routines.none { it.id == routineId }) return null
        val id = nextId++
        val position = (daysOf(routineId).maxOfOrNull { it.position } ?: -1) + 1
        data.update { it.copy(days = it.days + RoutineDay(id, routineId, name, position)) }
        return id
    }

    override suspend fun renameDay(
        id: Long,
        name: String,
    ): Boolean {
        if (data.value.days.none { it.id == id }) return false
        data.update { all -> all.copy(days = all.days.map { if (it.id == id) it.copy(name = name) else it }) }
        return true
    }

    override suspend fun copyDay(
        id: Long,
        routineId: Long,
    ): Long? {
        val day = data.value.days.firstOrNull { it.id == id }
        if (day == null || data.value.routines.none { it.id == routineId }) return null
        val copyId = nextId++
        val position = (daysOf(routineId).maxOfOrNull { it.position } ?: -1) + 1
        data.update { it.withCopyOf(day, day.copy(id = copyId, routineId = routineId, position = position)) }
        return copyId
    }

    override suspend fun reorderDays(
        routineId: Long,
        ids: List<Long>,
    ) {
        reorders += ids
        val order = ListOrdering.reconcile(ids, daysOf(routineId).map { it.id })
        data.update { all ->
            all.copy(
                days =
                    all.days.map { day ->
                        order.indexOf(day.id).let {
                            if (it >=
                                0
                            ) {
                                day.copy(position = it)
                            } else {
                                day
                            }
                        }
                    },
            )
        }
    }

    override suspend fun getDayExerciseCount(id: Long): Int? =
        if (data.value.days.none { it.id == id }) null else exercisesOf(id).size

    override suspend fun deleteDay(
        id: Long,
        confirmedExerciseCount: Int,
    ): RoutineDayDeletion {
        val current = getDayExerciseCount(id) ?: return RoutineDayDeletion.NotFound
        if (current != confirmedExerciseCount) return RoutineDayDeletion.Changed(current)
        data.update { all ->
            all
                .copy(days = all.days.filterNot { it.id == id }, exercises = all.exercises.filterNot { it.dayId == id })
                .cascaded()
        }
        return RoutineDayDeletion.Deleted(current)
    }

    // Exercises of a day.

    override fun observeDayExercises(dayId: Long): Flow<List<RoutineExercise>> =
        data.map { all -> all.exercises.filter { it.dayId == dayId }.sortedWith(compareBy({ it.position }, { it.id })) }

    override suspend fun addExercisesToDay(
        dayId: Long,
        exerciseIds: List<Long>,
    ): Boolean {
        if (data.value.days.none { it.id == dayId }) return false
        var position = (exercisesOf(dayId).maxOfOrNull { it.position } ?: -1) + 1
        val added = exerciseIds.filter { exerciseExists(it) }.map { RoutineExercise(nextId++, dayId, it, position++) }
        data.update { it.copy(exercises = it.exercises + added) }
        return true
    }

    override suspend fun addPlannedExercisesToDay(
        dayId: Long,
        exercises: List<PlannedExercise>,
        supersets: List<PlannedSuperset>,
    ): Boolean {
        if (data.value.days.none { it.id == dayId }) return false
        var position = (exercisesOf(dayId).maxOfOrNull { it.position } ?: -1) + 1
        val entries = mutableMapOf<Int, RoutineExercise>()
        val sets = mutableListOf<PredefinedSet>()
        exercises.forEachIndexed { index, planned ->
            if (!exerciseExists(planned.exerciseId)) return@forEachIndexed
            val entry = RoutineExercise(nextId++, dayId, planned.exerciseId, position++)
            entries[index] = entry
            planned.sets.forEachIndexed { number, values -> sets += PredefinedSet(nextId++, entry.id, number, values) }
        }
        val made =
            supersets.mapNotNull { planned ->
                val members = planned.exerciseIndexes.mapNotNull { entries[it]?.id }
                val settings = SupersetRules.normalized(planned.settings)
                if (members.size < SupersetRules.MIN_EXERCISES) {
                    null
                } else {
                    RoutineSuperset(
                        nextId++,
                        dayId,
                        settings.name,
                        settings.color,
                        members,
                        settings.restAfterFullRound,
                    )
                }
            }
        data.update { all ->
            val added =
                all.copy(
                    exercises = all.exercises + entries.values,
                    sets = all.sets + sets,
                    supersets =
                        all.supersets + made,
                )
            val order = added.exercisesOf(dayId).map { it.id }
            added.withOrder(dayId, SupersetOrder.grouped(order, added.supersetsOf(dayId).map { it.routineExerciseIds }))
        }
        return true
    }

    override fun observeDayExercise(id: Long): Flow<RoutineExercise?> =
        data.map { all -> all.exercises.firstOrNull { it.id == id } }.distinctUntilChanged()

    override suspend fun reorderDayExercises(
        dayId: Long,
        ids: List<Long>,
    ) {
        reorders += ids
        data.update { all ->
            val groups = all.supersetsOf(dayId).map { it.routineExerciseIds }
            all.withOrder(dayId, SupersetOrder.reconcile(ids, all.exercisesOf(dayId).map { it.id }, groups))
        }
    }

    override suspend fun moveExerciseToDay(
        id: Long,
        targetDayId: Long,
    ): Boolean {
        val all = data.value
        val entry = all.exercises.firstOrNull { it.id == id } ?: return false
        val source = all.days.firstOrNull { it.id == entry.dayId } ?: return false
        val target = all.days.firstOrNull { it.id == targetDayId } ?: return false
        if (source.routineId != target.routineId) return false
        if (source.id == target.id) return true
        val position = (exercisesOf(targetDayId).maxOfOrNull { it.position } ?: -1) + 1
        data.update { current ->
            current
                .copy(
                    exercises =
                        current.exercises.map {
                            if (it.id == id) it.copy(dayId = targetDayId, position = position) else it
                        },
                ).cascaded()
        }
        return true
    }

    override suspend fun removeExerciseFromDay(id: Long) {
        data.update { all -> all.copy(exercises = all.exercises.filterNot { it.id == id }).cascaded() }
    }

    /** What deleting the exercise [exerciseId] from the database does here: it leaves every routine day. */
    fun removeExerciseEverywhere(exerciseId: Long) {
        data.update { all -> all.copy(exercises = all.exercises.filterNot { it.exerciseId == exerciseId }).cascaded() }
    }

    // Predefined sets.

    override fun observePredefinedSets(routineExerciseId: Long): Flow<List<PredefinedSet>> =
        data.map { all -> all.sets.filter { it.routineExerciseId == routineExerciseId }.sortedWith(setOrder) }

    override fun observeDayPredefinedSets(dayId: Long): Flow<List<PredefinedSet>> =
        data.map { all ->
            val entries =
                all.exercises
                    .filter { it.dayId == dayId }
                    .sortedWith(compareBy({ it.position }, { it.id }))
            entries.flatMap { entry -> all.sets.filter { it.routineExerciseId == entry.id }.sortedWith(setOrder) }
        }

    override suspend fun addPredefinedSet(
        routineExerciseId: Long,
        values: PredefinedSetValues,
    ): Long? {
        predefinedSetWrites += "addPredefinedSet"
        if (data.value.exercises.none { it.id == routineExerciseId }) return null
        val id = nextId++
        val position = (setsOf(routineExerciseId).maxOfOrNull { it.position } ?: -1) + 1
        data.update { it.copy(sets = it.sets + PredefinedSet(id, routineExerciseId, position, values)) }
        return id
    }

    override suspend fun updatePredefinedSet(
        id: Long,
        values: PredefinedSetValues,
    ): Boolean {
        predefinedSetWrites += "updatePredefinedSet"
        if (data.value.sets.none { it.id == id }) return false
        data.update { all ->
            all.copy(
                sets =
                    all.sets.map {
                        if (it.id ==
                            id
                        ) {
                            it.copy(values = values, plan = PredefinedPlanRules.afterValues(values, it.plan))
                        } else {
                            it
                        }
                    },
            )
        }
        return true
    }

    override suspend fun updatePredefinedSetPlan(
        id: Long,
        plan: PredefinedSetPlan,
        type: ExerciseType,
    ): PlanWriteResult {
        predefinedSetWrites += "updatePredefinedSetPlan"
        val set = data.value.sets.firstOrNull { it.id == id } ?: return PlanWriteResult.NotFound
        PredefinedPlanRules.error(set.values, plan)?.let { return PlanWriteResult.Refused(it) }
        val normalized = PredefinedPlanRules.normalized(set.values, plan, type)
        data.update { all -> all.copy(sets = all.sets.map { if (it.id == id) it.copy(plan = normalized) else it }) }
        return PlanWriteResult.Saved(normalized)
    }

    override suspend fun addPredefinedSetWithPlan(
        routineExerciseId: Long,
        values: PredefinedSetValues,
        plan: PredefinedSetPlan,
        type: ExerciseType,
    ): Long? {
        val before = predefinedSetWrites.size
        val id = addPredefinedSet(routineExerciseId, values)
        if (id != null && plan != PredefinedSetPlan.None) updatePredefinedSetPlan(id, plan, type)
        oneWrite(before, "addPredefinedSetWithPlan")
        return id
    }

    override suspend fun updatePredefinedSetWithPlan(
        id: Long,
        values: PredefinedSetValues,
        plan: PredefinedSetPlan,
        type: ExerciseType,
        rangeAndEffortForAll: Boolean,
    ): Boolean {
        val before = predefinedSetWrites.size
        val found = updatePredefinedSet(id, values)
        if (found) {
            updatePredefinedSetPlan(id, plan, type)
            if (rangeAndEffortForAll) applyRangeAndEffortToAll(id)
        }
        oneWrite(before, "updatePredefinedSetWithPlan")
        return found
    }

    // The writes a combined write made of the single ones count as that one write.
    private fun oneWrite(
        before: Int,
        name: String,
    ) {
        while (predefinedSetWrites.size > before) predefinedSetWrites.removeAt(predefinedSetWrites.lastIndex)
        predefinedSetWrites += name
    }

    override suspend fun applyRangeAndEffortToAll(fromSetId: Long): Int? {
        predefinedSetWrites += "applyRangeAndEffortToAll"
        val source = data.value.sets.firstOrNull { it.id == fromSetId } ?: return null
        val changed =
            setsOf(source.routineExerciseId)
                .filter { it.id != source.id }
                .map { PredefinedPlanRules.withRangeAndEffortOf(it, source) }
                .filter { it !in data.value.sets }
                .associateBy { it.id }
        data.update { all -> all.copy(sets = all.sets.map { changed[it.id] ?: it }) }
        return changed.size
    }

    override suspend fun deletePredefinedSet(id: Long) {
        data.update { all -> all.copy(sets = all.sets.filterNot { it.id == id }) }
    }

    override suspend fun reorderPredefinedSets(
        routineExerciseId: Long,
        ids: List<Long>,
    ) {
        reorders += ids
        val order = ListOrdering.reconcile(ids, setsOf(routineExerciseId).map { it.id })
        data.update { all ->
            all.copy(
                sets =
                    all.sets.map { set ->
                        order.indexOf(set.id).let { if (it >= 0) set.copy(position = it) else set }
                    },
            )
        }
    }

    // Supersets of routine days (RTN-03).

    override fun observeDaySupersets(dayId: Long): Flow<List<RoutineSuperset>> =
        data.map { it.supersetsOf(dayId) }.distinctUntilChanged()

    override suspend fun createRoutineSuperset(
        dayId: Long,
        routineExerciseIds: List<Long>,
        settings: SupersetSettings,
    ): SupersetWriteResult = routineSupersets.create(dayId, routineExerciseIds, settings)

    override suspend fun addToRoutineSuperset(
        supersetId: Long,
        routineExerciseIds: List<Long>,
    ): SupersetWriteResult = routineSupersets.add(supersetId, routineExerciseIds)

    override suspend fun updateRoutineSuperset(
        supersetId: Long,
        settings: SupersetSettings,
    ): SupersetWriteResult = routineSupersets.update(supersetId, settings)

    override suspend fun removeFromRoutineSuperset(
        supersetId: Long,
        routineExerciseId: Long,
    ): SupersetWriteResult = routineSupersets.remove(supersetId, routineExerciseId)

    override suspend fun dissolveRoutineSuperset(supersetId: Long): SupersetWriteResult =
        routineSupersets.dissolve(supersetId)

    private fun setsOf(routineExerciseId: Long): List<PredefinedSet> =
        data.value.sets
            .filter { it.routineExerciseId == routineExerciseId }
            .sortedWith(setOrder)

    private val setOrder = compareBy<PredefinedSet>({ it.position }, { it.id })

    private fun daysOf(routineId: Long): List<RoutineDay> =
        data.value.days
            .filter { it.routineId == routineId }
            .sortedWith(compareBy({ it.position }, { it.id }))

    private fun exercisesOf(dayId: Long): List<RoutineExercise> =
        data.value.exercises
            .filter { it.dayId == dayId }
            .sortedWith(compareBy({ it.position }, { it.id }))

    private fun checkName(
        name: String,
        exceptId: Long?,
    ) {
        val others =
            data.value.routines
                .filter { it.id != exceptId }
                .map { it.name }
        if (RoutineRules.isNameTaken(name, others)) throw RoutineNameTakenException(name)
    }
}
