package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.RestTimerRules
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetRounds
import io.github.tobinstultiens.setsmith.core.domain.calc.SupersetRules
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerChange
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerCommand
import io.github.tobinstultiens.setsmith.core.domain.model.RestTrigger
import io.github.tobinstultiens.setsmith.core.domain.model.SetOrigin
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RestTimerStateRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.SupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

/**
 * Start, pause, resume and reset of the rest timer (TLS-01), from the training screen's panel and from the
 * notification's actions alike. Each is one read-and-write of the stored state ([RestTimerRules.apply] at the
 * clock's now), so two taps that meet never undo each other.
 */
class ControlRestTimerUseCase
    @Inject
    constructor(
        private val timer: RestTimerStateRepository,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(command: RestTimerCommand): RestTimerChange =
            timer.update { RestTimerRules.apply(it, command, clock.instant()) }
    }

/**
 * The end of a running rest timer was reached (TLS-01): the timer that was running until [end] becomes idle
 * ([RestTimerRules.finish]). Returns true only for the call that made that change, so the alert that follows it
 * sounds once, and never for a timer that was paused, reset or started again meanwhile.
 */
class FinishRestTimerUseCase
    @Inject
    constructor(
        private val timer: RestTimerStateRepository,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(end: Instant): Boolean =
            timer.update { RestTimerRules.finish(it, end, clock.instant()) }.changed
    }

/**
 * Auto-start of the rest timer (TLS-01), applied after a set is saved ([SaveSetUseCase]) or ticked
 * ([CompleteSetUseCase]). When [RestTimerRules.autoStarts] says so, the timer starts now with the duration of
 * [RestTimerRules.durationFor]: the exercise's default rest time, else the last one set by hand. A timer that is
 * already running starts again from the full duration.
 */
class AutoStartRestTimerUseCase
    @Inject
    constructor(
        private val settings: SettingsRepository,
        private val exercises: ExerciseRepository,
        private val workouts: WorkoutRepository,
        private val supersets: SupersetRepository,
        private val timer: RestTimerStateRepository,
        private val clock: Clock,
    ) {
        /** Returns whether the timer was started for [set] after [trigger]; [isCompleted] is the set's new tick. */
        suspend operator fun invoke(
            set: WorkoutSet,
            trigger: RestTrigger,
            origin: SetOrigin = SetOrigin.LOGGED,
            isCompleted: Boolean = set.isCompleted,
        ): Boolean {
            // Cheap checks first: most saves and ticks happen with the option off.
            if (!settings.restTimerOptions.first().autoStart || origin != SetOrigin.LOGGED) return false
            val markSetsComplete = settings.markSetsComplete.first()
            val superset = SupersetRules.supersetOf(supersets.observeSupersetsOn(set.date).first(), set.exerciseId)
            val roundComplete =
                superset?.restAfterFullRound == true &&
                    SupersetRounds.isRoundComplete(
                        superset,
                        workouts.observeSetsOn(set.date).first(),
                        set.exerciseId,
                        countTickedOnly = markSetsComplete,
                    )
            val starts =
                RestTimerRules.autoStarts(
                    enabled = true,
                    origin = origin,
                    trigger = trigger,
                    markSetsComplete = markSetsComplete,
                    isCompleted = isCompleted,
                    superset = superset,
                    roundComplete = roundComplete,
                )
            if (starts) {
                val duration =
                    RestTimerRules.durationFor(
                        exercises.getExercise(set.exerciseId)?.restSeconds,
                        settings.lastRestSeconds.first(),
                    )
                timer.update { RestTimerRules.apply(it, RestTimerCommand.Start(duration), clock.instant()) }
            }
            return starts
        }
    }
