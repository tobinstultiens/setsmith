package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * In-memory [ExerciseRepository] for tests. Keeps the ordering contract of the real one.
 * Deleting an exercise does not reach into a [FakeWorkoutRepository].
 */
class FakeExerciseRepository(
    initial: List<Exercise> = emptyList(),
) : ExerciseRepository {
    private val exercises = MutableStateFlow(initial)
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0) + 1

    override fun observeExercises(): Flow<List<Exercise>> = exercises.map { it.sortedByName() }

    override fun observeExercisesInCategory(categoryId: Long): Flow<List<Exercise>> =
        exercises.map { all -> all.filter { it.categoryId == categoryId }.sortedByName() }

    override suspend fun getExercise(id: Long): Exercise? = exercises.value.firstOrNull { it.id == id }

    override suspend fun addExercise(exercise: Exercise): Long {
        val id = nextId++
        exercises.update { it + exercise.copy(id = id) }
        return id
    }

    override suspend fun updateExercise(exercise: Exercise) {
        exercises.update { all -> all.map { if (it.id == exercise.id) exercise else it } }
    }

    override suspend fun deleteExercise(id: Long) {
        exercises.update { all -> all.filterNot { it.id == id } }
    }

    private fun List<Exercise>.sortedByName() = sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
}
