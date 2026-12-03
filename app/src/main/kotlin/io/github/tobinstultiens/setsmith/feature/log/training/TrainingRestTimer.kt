package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.RestDurationError
import io.github.tobinstultiens.setsmith.core.domain.calc.RestTimerRules
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerCommand
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerState
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RestTimerStateRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.RestTimerOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.ControlRestTimerUseCase
import io.github.tobinstultiens.setsmith.shared.NotificationPermissionPrompt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What the training screen needs for the rest timer (TLS-01). */
class RestTimerTools
    @Inject
    constructor(
        internal val timer: RestTimerStateRepository,
        internal val control: ControlRestTimerUseCase,
        internal val permission: NotificationPermissionPrompt,
    )

/**
 * The notification permission (Android 13+, asked once, the same question as the workout timer's): [REASON] shows why
 * it is wanted, [REQUEST] asks the system. Refused, the rest timer works the same without its notification.
 */
enum class RestTimerPermissionStep {
    REASON,
    REQUEST,
}

/**
 * The rest timer as the training screen shows it (TLS-01).
 *
 * @property timer the stored timer; the screen derives the time left from it and the clock, every second.
 * @property durationSeconds the duration the next start uses: one typed in the panel on this screen, else the
 *   exercise's default rest time, else the last one typed (`RestTimerRules.durationFor`).
 * @property durationError why [durationSeconds] cannot be started, or null.
 * @property exerciseRestSeconds the exercise's default rest time, or null when it has none.
 * @property isPanelOpen whether the panel is open; it only opens from the top bar's action.
 * @property options the timer's options (auto-start, vibrate, beep and its volume).
 * @property markSetsComplete whether "Mark sets complete" is on, which decides what starts the timer automatically.
 * @property permission the notification permission step, or null.
 */
data class RestTimerUi(
    val timer: RestTimerState = RestTimerState.Idle,
    val durationSeconds: Long = RestTimerRules.DEFAULT_SECONDS,
    val durationError: RestDurationError? = null,
    val exerciseRestSeconds: Long? = null,
    val isPanelOpen: Boolean = false,
    val options: RestTimerOptions = RestTimerOptions.Default,
    val markSetsComplete: Boolean = false,
    val permission: RestTimerPermissionStep? = null,
) {
    val canStart: Boolean get() = durationError == null
}

/** The callbacks of the rest timer's action, panel and permission question. */
data class RestTimerActions(
    val onOpen: () -> Unit = {},
    val onClose: () -> Unit = {},
    val onDurationChange: (Long) -> Unit = {},
    val onStart: () -> Unit = {},
    val onPause: () -> Unit = {},
    val onResume: () -> Unit = {},
    val onReset: () -> Unit = {},
    val onOptionsChange: (RestTimerOptions) -> Unit = {},
    val onPermissionContinue: () -> Unit = {},
    val onPermissionNotNow: () -> Unit = {},
)

/**
 * The rest timer part of [TrainingViewModel] (TLS-01). The stored state is the timer: this starts, pauses, resumes and
 * resets it through [ControlRestTimerUseCase] and never counts anything itself, so the panel and the notification
 * act on the same timer and a tap on one is seen on the other. What the user has open here (the panel, a duration
 * typed in it, the permission question) is kept in [savedState], so it survives rotation and the app being killed.
 *
 * A duration typed in the panel is used on this screen and stored as the last one used (when it can be started); the
 * exercise's default rest time still comes first on the next screen of an exercise that has one.
 */
internal class TrainingRestTimer(
    private val exerciseId: Long,
    private val savedState: SavedStateHandle,
    private val tools: RestTimerTools,
    private val settings: SettingsRepository,
    exercises: ExerciseRepository,
    private val scope: CoroutineScope,
) {
    /** The notification permission question, offered after the first start or turning on the automatic start. */
    val permission = RestTimerPermissionQuestion(savedState, tools.permission)

    private val exerciseRest: Flow<Long?> =
        exercises.observeExercises().map { all -> all.firstOrNull { it.id == exerciseId }?.restSeconds }

    val state: Flow<RestTimerUi> =
        combine(
            tools.timer.state,
            combine(exerciseRest, settings.lastRestSeconds, savedState.getStateFlow<Long?>(KEY_DURATION, null)) {
                rest,
                last,
                typed,
                ->
                Triple(rest, typed ?: RestTimerRules.durationFor(rest, last), typed)
            },
            combine(settings.restTimerOptions, settings.markSetsComplete, ::Pair),
            savedState.getStateFlow(KEY_OPEN, false),
            permission.step,
        ) { timer, (rest, duration, _), (options, markSetsComplete), open, permission ->
            RestTimerUi(
                timer = timer,
                durationSeconds = duration,
                durationError = RestTimerRules.durationError(duration),
                exerciseRestSeconds = rest?.takeIf(RestTimerRules::isValidDuration),
                isPanelOpen = open,
                options = options,
                markSetsComplete = markSetsComplete,
                permission = permission,
            )
        }

    fun open() {
        savedState[KEY_OPEN] = true
    }

    fun close() {
        savedState[KEY_OPEN] = false
    }

    /** The duration typed in the panel; one the timer accepts is remembered as the last used. */
    fun onDurationChange(seconds: Long) {
        val typed = seconds.coerceAtLeast(0)
        savedState[KEY_DURATION] = typed
        if (RestTimerRules.isValidDuration(typed)) scope.launch { settings.setLastRestSeconds(typed) }
    }

    /** Starts the timer with the panel's duration (from the full time if it runs); then offers the permission once. */
    fun start() {
        scope.launch {
            val duration = state.first().durationSeconds
            if (!RestTimerRules.isValidDuration(duration)) return@launch
            tools.control(RestTimerCommand.Start(duration))
            permission.offer()
        }
    }

    fun pause() = command(RestTimerCommand.Pause)

    fun resume() = command(RestTimerCommand.Resume)

    fun reset() = command(RestTimerCommand.Reset)

    /** Stores the options; turning on the automatic start offers the permission once. */
    fun onOptionsChange(options: RestTimerOptions) {
        scope.launch {
            val before = settings.restTimerOptions.first()
            // A slider reports every move, also within one stop: only a change is written.
            if (options == before) return@launch
            settings.setRestTimerOptions(options)
            if (options.autoStart && !before.autoStart) permission.offer()
        }
    }

    private fun command(command: RestTimerCommand) {
        scope.launch { tools.control(command) }
    }

    private companion object {
        const val KEY_OPEN = "restTimerOpen"
        const val KEY_DURATION = "restTimerDuration"
    }
}

/**
 * The rest timer's notification permission question (TLS-01), the same one-time question as the workout timer's: the
 * reason first, then the system's question; the step is kept in [savedState] so it survives rotation.
 */
internal class RestTimerPermissionQuestion(
    private val savedState: SavedStateHandle,
    private val prompt: NotificationPermissionPrompt,
) {
    val step: Flow<RestTimerPermissionStep?> =
        savedState.getStateFlow<String?>(KEY_STEP, null).map { name ->
            RestTimerPermissionStep.entries.firstOrNull { it.name == name }
        }

    /** Shows the reason, unless the question was asked before or the permission is there. */
    fun offer() {
        if (prompt.shouldAsk()) savedState[KEY_STEP] = RestTimerPermissionStep.REASON.name
    }

    /** "Continue" after the reason: the system's question follows. */
    fun onContinue() {
        prompt.markAsked()
        savedState[KEY_STEP] = RestTimerPermissionStep.REQUEST.name
    }

    /** "Not now" after the reason. */
    fun onNotNow() {
        prompt.markAsked()
        savedState[KEY_STEP] = null
    }

    /** The system's question was shown; its answer needs nothing more here. */
    fun onRequestShown() {
        savedState[KEY_STEP] = null
    }

    private companion object {
        const val KEY_STEP = "restTimerPermission"
    }
}
