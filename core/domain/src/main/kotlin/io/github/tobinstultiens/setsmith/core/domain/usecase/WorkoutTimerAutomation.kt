package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.PlannedDropChains
import io.github.tobinstultiens.setsmith.core.domain.calc.PlannedSets
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTimeRules
import io.github.tobinstultiens.setsmith.core.domain.model.EffortEdit
import io.github.tobinstultiens.setsmith.core.domain.model.SetDoneResult
import io.github.tobinstultiens.setsmith.core.domain.model.SetOrigin
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.TimerStart
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/**
 * Auto-start (LOG-10), applied after a set is stored ([SaveSetUseCase], through [TimerSetAutomation]). When
 * [WorkoutTimeRules.autoStarts] says so, today's timer starts now; the start itself refuses again when a record or a
 * running timer appeared meanwhile, so it never replaces anything. Sets are only saved from a screen in the
 * foreground, where showing the timer's notification is allowed.
 */
class AutoStartWorkoutTimerUseCase
    @Inject
    constructor(
        private val settings: SettingsRepository,
        private val workouts: WorkoutRepository,
        private val times: WorkoutTimeRepository,
        private val clock: Clock,
    ) {
        /** Returns whether the timer was started. */
        suspend operator fun invoke(
            saved: WorkoutSet,
            origin: SetOrigin,
        ): Boolean {
            val today = LocalDate.now(clock)
            // Cheap checks first: most saves happen with the option off or on another day.
            if (!settings.workoutTimerOptions.first().autoStart || saved.date != today) return false
            val starts =
                WorkoutTimeRules.autoStarts(
                    enabled = true,
                    origin = origin,
                    saved = saved,
                    today = today,
                    setsOfToday = workouts.observeSetsOn(today).first(),
                    todayRecord = times.observeWorkoutTime(today).first(),
                    running = times.observeRunningWorkoutTimes().first(),
                )
            return starts && times.startWorkoutTime(today, TimePoint.now(clock)) == TimerStart.STARTED
        }
    }

/**
 * Auto-stop (LOG-10), applied after a tick is stored ([CompleteSetUseCase], through [TimerSetAutomation]). When
 * [WorkoutTimeRules.autoStops] says so, today's running timer stops now.
 */
class AutoStopWorkoutTimerUseCase
    @Inject
    constructor(
        private val settings: SettingsRepository,
        private val workouts: WorkoutRepository,
        private val times: WorkoutTimeRepository,
        private val clock: Clock,
    ) {
        /** Returns whether the timer was stopped. */
        suspend operator fun invoke(
            date: LocalDate,
            isCompleted: Boolean,
        ): Boolean {
            val today = LocalDate.now(clock)
            if (!isCompleted || date != today || !settings.workoutTimerOptions.first().autoStop) return false
            val stops =
                WorkoutTimeRules.autoStops(
                    enabled = true,
                    markSetsComplete = settings.markSetsComplete.first(),
                    isCompleted = true,
                    date = date,
                    today = today,
                    setsOfToday = workouts.observeSetsOn(today).first(),
                    todayRecord = times.observeWorkoutTime(today).first(),
                )
            return stops && times.stopWorkoutTime(today, TimePoint.now(clock))
        }
    }

/**
 * Ticks a set off or unticks it (LOG-09): only the completed flag of the set changes. The change is then handed to
 * [automation]: a tick that completes today's workout may stop the workout timer (LOG-10, unticking never starts it
 * again), and a tick may start the rest timer (TLS-01).
 *
 * Ticking a planned set (EFF-06) first makes it done with its own values and effort ([markDone]: the record marks are
 * rebuilt and the workout timer and rest timer react as to a saved set), then ticks it; when the set cannot be made
 * done (gone, done meanwhile, a drop whose set is still planned, values the exercise does not allow) nothing is ticked.
 * Unticking never makes a set planned again. With `holdForPlannedDrops` (the training screen, EFF-04) a planned set
 * with planned drops holds the rest timer back: its drops come next, and `FinishPlannedDropsUseCase` lets it go.
 */
class CompleteSetUseCase
    @Inject
    constructor(
        private val workouts: WorkoutRepository,
        private val automation: SetAutomation,
        private val exercises: ExerciseRepository,
        private val markDone: MarkPlannedSetDoneUseCase,
    ) {
        /** Returns whether the rest timer was held back for the set's planned drops (EFF-04). */
        suspend operator fun invoke(
            setId: Long,
            isCompleted: Boolean,
            holdForPlannedDrops: Boolean = false,
        ): Boolean {
            val stored = workouts.getSet(setId) ?: return false
            val becomesDone = isCompleted && stored.isPlanned
            val hold =
                becomesDone &&
                    holdForPlannedDrops &&
                    PlannedDropChains.hasPlannedDrops(
                        workouts.observeSetsOn(stored.date, stored.exerciseId).first(),
                        setId,
                    )
            val set = if (becomesDone) madeDone(stored, hold) else stored
            set?.let {
                workouts.updateSetCompleted(setId, isCompleted)
                automation.afterTick(it, isCompleted, hold)
            }
            return set != null && hold
        }

        /** The planned [set] made done with its own values and effort, or null when it cannot be (EFF-06). */
        private suspend fun madeDone(
            set: WorkoutSet,
            holdRest: Boolean,
        ): WorkoutSet? {
            val exercise = exercises.getExercise(set.exerciseId) ?: return null
            val result = markDone(exercise, set.id, SetValues.of(set), EffortEdit.Keep, holdRest)
            return (result as? SetDoneResult.Done)?.set
        }
    }
