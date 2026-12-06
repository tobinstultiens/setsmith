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
    /**
     * The new set [saved] was stored; [origin] says whether the user logged it or it was copied. With [holdRest] its
     * planned drops come next (EFF-04): the rest timer waits for them ([afterPlannedDrops]).
     */
    suspend fun afterSave(
        saved: WorkoutSet,
        origin: SetOrigin,
        holdRest: Boolean = false,
    )

    /**
     * The set [set] (as it was before the change) was ticked ([isCompleted]) or unticked. With [holdRest] its planned
     * drops come next (EFF-04): the rest timer waits for them ([afterPlannedDrops]).
     */
    suspend fun afterTick(
        set: WorkoutSet,
        isCompleted: Boolean,
        holdRest: Boolean = false,
    )

    /**
     * The planned drops that held the rest timer back after [set] was saved or ticked ([trigger]) are saved or left
     * (EFF-04): what the save or tick would have started starts now (the rest timer; after a tick also the workout
     * timer's auto-stop, which planned drops kept waiting).
     */
    suspend fun afterPlannedDrops(
        set: WorkoutSet,
        trigger: RestTrigger,
    )
}

/**
 * The automations of the app: after a save, the workout timer's auto-start (LOG-10) and the rest timer's (TLS-01);
 * after a tick, the workout timer's auto-stop and the rest timer's auto-start. Each decides by its own rules and
 * options, all of them off by default. A set whose planned drops come next holds the rest timer back until they are
 * saved or left (EFF-04, [afterPlannedDrops]).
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
            holdRest: Boolean,
        ) {
            startWorkoutTimer(saved, origin)
            if (!holdRest) startRestTimer(saved, RestTrigger.SET_SAVED, origin)
        }

        override suspend fun afterTick(
            set: WorkoutSet,
            isCompleted: Boolean,
            holdRest: Boolean,
        ) {
            stopWorkoutTimer(set.date, isCompleted)
            if (!holdRest) startRestTimer(set, RestTrigger.SET_TICKED, SetOrigin.LOGGED, isCompleted)
        }

        override suspend fun afterPlannedDrops(
            set: WorkoutSet,
            trigger: RestTrigger,
        ) {
            val ticked = trigger == RestTrigger.SET_TICKED
            if (ticked) stopWorkoutTimer(set.date, isCompleted = true)
            startRestTimer(set, trigger, SetOrigin.LOGGED, isCompleted = ticked || set.isCompleted)
        }
    }
