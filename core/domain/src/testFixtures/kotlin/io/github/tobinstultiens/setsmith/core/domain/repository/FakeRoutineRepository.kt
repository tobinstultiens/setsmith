package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.ListOrdering
import io.github.tobinstultiens.setsmith.core.domain.calc.RoutineRules
import io.github.tobinstultiens.setsmith.core.domain.model.Routine
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineContents
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDay
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDayDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDaySummary
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineExercise
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * In-memory [RoutineRepository], [RoutineDayRepository] and [RoutineExerciseRepository] for tests, all three in one
 * object like the Room implementation. Keeps the contracts of the real one: names unique ignoring case, days and
 * exercises in position order with new ones at the end, reorders reconciled with what is stored, moves only within
 * a routine, full copies, counted deletes and the cascades from a routine to its days and their exercises.
 *
 * [exerciseExists] decides which exercise ids [addExercisesToDay] accepts (all of them unless a test says
 * otherwise); [removeExerciseEverywhere] does what deleting an exercise from the database does to the routines.
 */
class FakeRoutineRepository(
    private val exerciseExists: suspend (Long) -> Boolean = { true },
) : RoutineRepository,
    RoutineDayRepository,
    RoutineExerciseRepository {
    private data class Data(
        val routines: List<Routine> = emptyList(),
        val days: List<RoutineDay> = emptyList(),
        val exercises: List<RoutineExercise> = emptyList(),
    )

    private val data = MutableStateFlow(Data())
    private var nextId = 1L

    /** The ids of every reorder written (days and exercises alike), in order, to check one write per drop. */
    val reorders = mutableListOf<List<Long>>()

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
        for (day in daysOf(id)) {
            val dayId = nextId++
            all = all.copy(days = all.days + day.copy(id = dayId, routineId = copyId))
            all =
                all.copy(
                    exercises = all.exercises + exercisesOf(day.id).map { it.copy(id = nextId++, dayId = dayId) },
                )
        }
        data.value = all
        return copyId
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
            )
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
            all.copy(days = all.days.filterNot { it.id == id }, exercises = all.exercises.filterNot { it.dayId == id })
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

    override suspend fun reorderDayExercises(
        dayId: Long,
        ids: List<Long>,
    ) {
        reorders += ids
        val order = ListOrdering.reconcile(ids, exercisesOf(dayId).map { it.id })
        data.update { all ->
            all.copy(
                exercises =
                    all.exercises.map { entry ->
                        order.indexOf(entry.id).let { if (it >= 0) entry.copy(position = it) else entry }
                    },
            )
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
            current.copy(
                exercises =
                    current.exercises.map {
                        if (it.id == id) it.copy(dayId = targetDayId, position = position) else it
                    },
            )
        }
        return true
    }

    override suspend fun removeExerciseFromDay(id: Long) {
        data.update { all -> all.copy(exercises = all.exercises.filterNot { it.id == id }) }
    }

    /** What deleting the exercise [exerciseId] from the database does here: it leaves every routine day. */
    fun removeExerciseEverywhere(exerciseId: Long) {
        data.update { all -> all.copy(exercises = all.exercises.filterNot { it.exerciseId == exerciseId }) }
    }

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
