package io.github.tobinstultiens.setsmith.feature.log.home

import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTransferRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.rebuildRecords
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.BuildWorkoutShareUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopyPreviousWorkoutUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.CopySupersetUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteExercisesFromWorkoutUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.MoveWorkoutUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.ReplaceExerciseInWorkoutUseCase
import kotlinx.coroutines.runBlocking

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

/**
 * The home screen's copy, move and share (LOG-08) on [workouts]: copies and moves go through [transfers], a fake
 * transfer repository on the same fake (marks rebuilt by exercise type from [exercises]); shares read [exercises] and
 * [settings]; supersets (LOG-11) live in [supersets] on the same fake. Tests of other screens that only need a home screen leave them all out.
 */
internal fun workoutTransfersIn(
    workouts: FakeWorkoutRepository = FakeWorkoutRepository(),
    exercises: ExerciseRepository = FakeExerciseRepository(),
    settings: SettingsRepository = FakeSettingsRepository(),
    transfers: FakeWorkoutTransferRepository =
        FakeWorkoutTransferRepository(workouts) { id -> runBlocking { exercises.getExercise(id)?.type } },
    supersets: FakeSupersetRepository =
        FakeSupersetRepository(workouts) { id -> runBlocking { exercises.getExercise(id)?.type } },
) = HomeWorkoutTransfers(
    repository = transfers,
    copyPrevious = CopyPreviousWorkoutUseCase(transfers),
    move = MoveWorkoutUseCase(workouts, transfers, supersets),
    share = BuildWorkoutShareUseCase(workouts, exercises, settings),
    supersets = HomeSupersetTools(supersets, CopySupersetUseCase(supersets)),
)
