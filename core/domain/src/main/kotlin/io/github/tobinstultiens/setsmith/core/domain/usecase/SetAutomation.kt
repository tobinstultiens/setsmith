package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.model.RestTrigger
import io.github.tobinstultiens.setsmith.core.domain.model.SetOrigin
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import javax.inject.Inject

/**
 * What may follow when a set is stored besides storing it: the timers' automatic starts and stops. [SaveSetUseCase]
 * and [CompleteSetUseCase] call it after their write; the app binds [TimerSetAutomation], tests of other features a
 * fake that records the calls.
 */
interface SetAutomation {
    /** The new set [saved] was stored; [origin] says whether the user logged it or it was copied. */
    suspend fun afterSave(
        saved: WorkoutSet,
        origin: SetOrigin,
    )

    /** The set [set] (as it was before the change) was ticked ([isCompleted]) or unticked. */
    suspend fun afterTick(
        set: WorkoutSet,
        isCompleted: Boolean,
    )
}

/**
 * The automations of the app: after a save, the workout timer's auto-start (LOG-10) and the rest timer's (TLS-01);
 * after a tick, the workout timer's auto-stop and the rest timer's auto-start. Each decides by its own rules and
 * options, all of them off by default.
 */
class TimerSetAutomation
    @Inject
    constructor(
        private val startWorkoutTimer: AutoStartWorkoutTimerUseCase,
        private val stopWorkoutTimer: AutoStopWorkoutTimerUseCase,
        private val startRestTimer: AutoStartRestTimerUseCase,
    ) : SetAutomation {
        override suspend fun afterSave(
            saved: WorkoutSet,
            origin: SetOrigin,
        ) {
            startWorkoutTimer(saved, origin)
            startRestTimer(saved, RestTrigger.SET_SAVED, origin)
        }

        override suspend fun afterTick(
            set: WorkoutSet,
            isCompleted: Boolean,
        ) {
            stopWorkoutTimer(set.date, isCompleted)
            startRestTimer(set, RestTrigger.SET_TICKED, SetOrigin.LOGGED, isCompleted)
        }
    }
