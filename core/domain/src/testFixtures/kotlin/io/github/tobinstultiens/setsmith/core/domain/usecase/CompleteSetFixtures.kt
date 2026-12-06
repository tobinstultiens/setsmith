package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository

/**
 * A [CompleteSetUseCase] on the fakes, for tests that tick sets. A planned set is made done through a
 * [MarkPlannedSetDoneUseCase] on [workouts], [settings] and [automation]; it needs its exercise in [exercises] (none
 * by default, which is enough for a test without planned sets).
 */
fun completeSetUseCase(
    workouts: FakeWorkoutRepository,
    automation: SetAutomation = FakeSetAutomation(),
    exercises: ExerciseRepository = FakeExerciseRepository(),
    settings: SettingsRepository = FakeSettingsRepository(),
): CompleteSetUseCase =
    CompleteSetUseCase(workouts, automation, exercises, MarkPlannedSetDoneUseCase(workouts, settings, automation))
