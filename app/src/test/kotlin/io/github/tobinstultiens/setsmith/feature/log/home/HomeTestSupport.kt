package io.github.tobinstultiens.setsmith.feature.log.home

import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteExercisesFromWorkoutUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ReplaceExerciseInWorkoutUseCase

/**
 * The home screen's "Replace" (LOG-07) on [workouts] and [exercises], rebuilding record marks on the same fakes.
 * Tests of other screens that only need a home screen leave both out.
 */
internal fun replaceExerciseIn(
    workouts: FakeWorkoutRepository = FakeWorkoutRepository(),
    exercises: ExerciseRepository = FakeExerciseRepository(),
) = ReplaceExerciseInWorkoutUseCase(workouts, exercises, workouts.rebuildRecords())

/** The home screen's "Delete" (LOG-07) on [workouts], rebuilding record marks on the same fake. */
internal fun deleteExercisesIn(workouts: FakeWorkoutRepository = FakeWorkoutRepository()) =
    DeleteExercisesFromWorkoutUseCase(workouts, workouts.rebuildRecords())
