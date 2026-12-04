package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.calc.GoalRules
import io.github.tobinstultiens.setsmith.core.domain.calc.ListOrdering
import io.github.tobinstultiens.setsmith.core.domain.model.Goal
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * In-memory [GoalRepository] for tests, on the exercises and logged sets of [exercises]. Keeps the contracts of the
 * real one: goals in their order, a goal stored only for an existing exercise whose type it applies to
 * ([GoalRules.isValid]), reorders reconciled with what is stored. The exercise repository deletes the goals of a
 * deleted exercise and those a type change no longer allows, as the database does.
 */
class FakeGoalRepository(
    private val exercises: FakeExerciseRepository,
    initial: List<Goal> = emptyList(),
) : GoalRepository {
    private val goals = MutableStateFlow(initial)
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0) + 1

    /** How many writes were asked for and how many of them stored something. */
    var writes = 0
        private set

    init {
        exercises.goals = this
    }

    /** Every stored goal in its order. */
    val all: List<Goal> get() = goals.value.ordered()

    /** The goals of the exercise [exerciseId]. */
    fun goalsOf(exerciseId: Long): List<Goal> = goals.value.filter { it.exerciseId == exerciseId }

    /** Removes the goals [predicate] accepts, as the database's foreign key and the type change do. */
    fun removeWhere(predicate: (Goal) -> Boolean) {
        goals.update { stored -> stored.filterNot(predicate) }
    }

    override fun observeGoals(): Flow<List<Goal>> = goals.map { it.ordered() }

    override fun observeGoalSets(): Flow<List<WorkoutSet>> =
        combine(goals, exercises.observeLoggedSets()) { stored, sets ->
            val withGoals = stored.map { it.exerciseId }.toSet()
            sets
                .filter { it.exerciseId in withGoals }
                .sortedWith(compareBy({ it.date }, { it.order }, { it.id }))
        }

    override suspend fun addGoal(goal: Goal): Long? {
        writes++
        if (!isValid(goal)) return null
        val id = nextId++
        val position = (goals.value.maxOfOrNull { it.position } ?: -1) + 1
        goals.update { it + goal.copy(id = id, position = position) }
        return id
    }

    override suspend fun updateGoal(goal: Goal): Boolean {
        writes++
        val stored = goals.value.firstOrNull { it.id == goal.id } ?: return false
        if (!isValid(goal)) return false
        goals.update { all -> all.map { if (it.id == goal.id) goal.copy(position = stored.position) else it } }
        return true
    }

    override suspend fun deleteGoal(id: Long): Boolean {
        writes++
        if (goals.value.none { it.id == id }) return false
        goals.update { all -> all.filterNot { it.id == id } }
        return true
    }

    override suspend fun reorderGoals(ids: List<Long>) {
        writes++
        val order = ListOrdering.reconcile(ids, all.map { it.id })
        goals.update { stored -> stored.map { goal -> goal.copy(position = order.indexOf(goal.id)) } }
    }

    private suspend fun isValid(goal: Goal): Boolean {
        val type = exercises.getExercise(goal.exerciseId)?.type ?: return false
        return GoalRules.isValid(goal, type)
    }

    private fun List<Goal>.ordered() = sortedWith(compareBy({ it.position }, { it.id }))
}
