package io.github.tobinstultiens.setsmith.feature.log.timer

import android.content.Context
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.tobinstultiens.setsmith.core.domain.calc.RestTimerRules
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerState
import io.github.tobinstultiens.setsmith.core.domain.model.RestTimerView
import io.github.tobinstultiens.setsmith.core.domain.repository.RestTimerStateRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.FinishRestTimerUseCase
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

/**
 * Brings the rest timer's service up while the app is in the foreground and the stored timer runs or is paused
 * (TLS-01): when the user starts it in the panel, when a saved or ticked set starts it, and whenever the app is opened
 * (again) while it runs, after the process was killed. Starting a foreground service is only allowed from the
 * foreground, so this runs while the activity is resumed. The service takes itself down when the timer is idle.
 *
 * A stored timer whose end passed while the app was not running is finished here, silently: the app shows it as
 * finished and nothing alerts late.
 */
class RestTimerSync
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val timer: RestTimerStateRepository,
        private val finish: FinishRestTimerUseCase,
        private val clock: Clock,
    ) {
        /** Follows the stored timer while [owner] is resumed. */
        fun follow(owner: LifecycleOwner) {
            owner.lifecycleScope.launch {
                owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    timer.state.collect { show(it) }
                }
            }
        }

        internal suspend fun show(state: RestTimerState) {
            when (RestTimerRules.view(state, clock.instant())) {
                RestTimerView.Idle -> if (state is RestTimerState.Running) finish(state.end)
                else -> RestTimerService.start(context, state)
            }
        }
    }
