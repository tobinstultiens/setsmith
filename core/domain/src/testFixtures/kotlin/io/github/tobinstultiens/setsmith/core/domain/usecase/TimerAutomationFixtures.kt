package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRestTimerStateRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RestTimerStateRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.SupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import java.time.Clock

/**
 * The app's own [TimerSetAutomation] (the workout timer's auto-start and auto-stop, the rest timer's auto-start) on
 * fakes, for tests that check what saving or ticking a set starts or stops. Every option is read from [settings].
 */
fun timerSetAutomation(
    settings: SettingsRepository,
    workouts: FakeWorkoutRepository,
    clock: Clock,
    times: WorkoutTimeRepository = FakeWorkoutTimeRepository(workouts),
    restTimer: RestTimerStateRepository = FakeRestTimerStateRepository(),
    exercises: ExerciseRepository = FakeExerciseRepository(),
    supersets: SupersetRepository = FakeSupersetRepository(workouts),
): TimerSetAutomation =
    TimerSetAutomation(
        AutoStartWorkoutTimerUseCase(settings, workouts, times, clock),
        AutoStopWorkoutTimerUseCase(settings, workouts, times, clock),
        AutoStartRestTimerUseCase(settings, exercises, workouts, supersets, restTimer, clock),
    )
