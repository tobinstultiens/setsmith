package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.repository.FakeWorkoutRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

/**
 * A [FinishPlannedDropsUseCase] on the fakes. What it does after the screen is left runs at once on [scope] by default,
 * as the fakes never wait.
 */
fun finishPlannedDropsUseCase(
    workouts: FakeWorkoutRepository,
    automation: SetAutomation = FakeSetAutomation(),
    scope: CoroutineScope = CoroutineScope(Dispatchers.Unconfined),
): FinishPlannedDropsUseCase = FinishPlannedDropsUseCase(workouts, automation, scope)
