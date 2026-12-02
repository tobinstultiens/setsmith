package io.github.tobinstultiens.setsmith.core.domain.repository

import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import kotlinx.coroutines.flow.Flow

/** Stored exercises. All functions are main-safe. */
interface ExerciseRepository {
    /** All exercises ordered by name, ignoring case; emits again whenever they change. */
    fun observeExercises(): Flow<List<Exercise>>

    /** The exercises of one category ordered by name, ignoring case; emits again whenever they change. */
    fun observeExercisesInCategory(categoryId: Long): Flow<List<Exercise>>

    /** The exercise with [id], or null if there is none. */
    suspend fun getExercise(id: Long): Exercise?

    /** Stores a new exercise, ignoring [Exercise.id], and returns its new id. */
    suspend fun addExercise(exercise: Exercise): Long

    /** Replaces the stored exercise with the same id. */
    suspend fun updateExercise(exercise: Exercise)

    /** Deletes the exercise and its logged sets. */
    suspend fun deleteExercise(id: Long)
}
