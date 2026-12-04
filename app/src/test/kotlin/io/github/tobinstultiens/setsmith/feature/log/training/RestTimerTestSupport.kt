package io.github.tobinstultiens.setsmith.feature.log.training

import io.github.tobinstultiens.setsmith.core.domain.repository.FakeRestTimerStateRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.ControlRestTimerUseCase
import io.github.tobinstultiens.setsmith.shared.FakeNotificationPermissionPrompt
import io.github.tobinstultiens.setsmith.shared.NotificationPermissionPrompt
import java.time.Clock

/**
 * The training screen's rest timer (TLS-01) on [timer], reading [clock] and asking for the notification permission
 * through [permission]. Tests of other parts of the screen leave it as it is.
 */
internal fun restTimerTools(
    timer: FakeRestTimerStateRepository = FakeRestTimerStateRepository(),
    clock: Clock = Clock.systemDefaultZone(),
    permission: NotificationPermissionPrompt = FakeNotificationPermissionPrompt(),
) = RestTimerTools(timer = timer, control = ControlRestTimerUseCase(timer, clock), permission = permission)
