package io.github.tobinstultiens.setsmith.feature.log.home

import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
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
import io.github.tobinstultiens.setsmith.core.domain.usecase.RestartWorkoutTimerUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SaveWorkoutTimeUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.StartWorkoutTimerUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.StopWorkoutTimerUseCase
import io.github.tobinstultiens.setsmith.shared.NotificationPermissionPrompt
import kotlinx.coroutines.runBlocking
import java.time.Clock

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
    timer: HomeTimerTools = homeTimerIn(workouts),
) = HomeWorkoutTransfers(
    repository = transfers,
    copyPrevious = CopyPreviousWorkoutUseCase(transfers),
    move = MoveWorkoutUseCase(workouts, transfers, supersets, timer.times),
    share = BuildWorkoutShareUseCase(workouts, exercises, settings),
    supersets = HomeSupersetTools(supersets, CopySupersetUseCase(supersets)),
    timer = timer,
)

/**
 * The home screen's workout timer (LOG-10) on [workouts] (whose fake holds the workout times), reading [clock] and
 * asking for the notification permission through [permission]. Tests of other screens leave it out.
 */
internal fun homeTimerIn(
    workouts: FakeWorkoutRepository = FakeWorkoutRepository(),
    clock: Clock = Clock.systemDefaultZone(),
    permission: NotificationPermissionPrompt = FakeNotificationPermissionPrompt(),
    times: FakeWorkoutTimeRepository = FakeWorkoutTimeRepository(workouts),
) = HomeTimerTools(
    times = times,
    start = StartWorkoutTimerUseCase(times, clock),
    stop = StopWorkoutTimerUseCase(times, clock),
    save = SaveWorkoutTimeUseCase(times, clock),
    restart = RestartWorkoutTimerUseCase(times, clock),
    permission = permission,
    clock = clock,
)

/** The notification permission as a test sets it: [shouldAsk] until [markAsked]; counts the asks. */
internal class FakeNotificationPermissionPrompt(
    var granted: Boolean = false,
) : NotificationPermissionPrompt {
    var asked = false
        private set

    override fun shouldAsk(): Boolean = !granted && !asked

    override fun markAsked() {
        asked = true
    }
}
