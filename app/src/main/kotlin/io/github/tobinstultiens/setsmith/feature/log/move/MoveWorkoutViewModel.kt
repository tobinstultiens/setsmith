package io.github.tobinstultiens.setsmith.feature.log.move

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.DayExtras
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTicks
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.navigation.MoveRequest
import io.github.tobinstultiens.setsmith.navigation.MoveWorkoutKey
import io.github.tobinstultiens.setsmith.shared.tickExercisesOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

/**
 * Drives the review of "Move workout" (GAP-02): the sets of the day, all ticked, to untick; once a date is chosen it
 * asks for a move of the ticked sets there, keeping the unticked ones on the day ([MoveRequest]). The home screen
 * carries the move out with the rules of `WorkoutMove` and `WorkoutMoveWrites` (it asks first when the date already
 * has a workout), so this ViewModel holds no rule. The unticked sets are kept in [SavedStateHandle], so the choice
 * survives rotation and the app being killed, also while the calendar is open on top of the review.
 */
@HiltViewModel(assistedFactory = MoveWorkoutViewModel.Factory::class)
class MoveWorkoutViewModel
    @AssistedInject
    constructor(
        private val savedState: SavedStateHandle,
        settings: SettingsRepository,
        workouts: WorkoutRepository,
        exercises: ExerciseRepository,
        times: WorkoutTimeRepository,
        @Assisted key: MoveWorkoutKey,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(key: MoveWorkoutKey): MoveWorkoutViewModel
        }

        private val date = LocalDate.parse(key.date)
        private val unticked = savedState.getStateFlow(UNTICKED, LongArray(0))
        private val requests = MutableStateFlow<MoveRequest?>(null)

        val uiState: StateFlow<MoveWorkoutUiState> =
            combine(
                workouts.observeSetsOn(date),
                exercises.observeExercises(),
                combine(
                    settings.unitSystem,
                    settings.trackEffort,
                    combine(workouts.observeWorkoutComment(date), times.observeWorkoutTime(date)) { comment, time ->
                        DayExtras.of(hasComment = comment != null, hasTime = time != null)
                    },
                    ::Triple,
                ),
                unticked,
                requests,
            ) { daySets, allExercises, (appSystem, trackEffort, extras), untickedIds, request ->
                val ticks = WorkoutTicks.of(daySets, untickedIds.toSet())
                MoveWorkoutUiState(
                    date = date,
                    isLoading = false,
                    exercises = tickExercisesOf(ticks, daySets, allExercises, appSystem),
                    ticks = ticks,
                    request = request,
                    showEffort = trackEffort,
                    extras = extras,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MoveWorkoutUiState(date = date))

        /** Ticks or unticks the set [setId]. */
        fun onSetTickChange(
            setId: Long,
            ticked: Boolean,
        ) = save(uiState.value.ticks.withSet(setId, ticked))

        /** Ticks all sets of the exercise [exerciseId], or unticks them all when all are ticked. */
        fun onExerciseTickToggle(exerciseId: Long) = save(uiState.value.ticks.toggleExercise(exerciseId))

        /**
         * The date [to] was chosen: asks for the ticked sets to be moved there. The unticked ones are read from the
         * saved state, not from [uiState], which may still be loading after the app was killed; with nothing ticked
         * (all unticked while the day was shown) nothing is asked.
         */
        fun onDatePicked(to: LocalDate) {
            val state = uiState.value
            if (!state.isLoading && !state.ticks.hasTicked) return
            requests.value = MoveRequest(from = date, to = to, kept = unticked.value.toSet())
        }

        /** The move was handed to the home screen. */
        fun onRequestShown() {
            requests.value = null
        }

        private fun save(ticks: WorkoutTicks) {
            savedState[UNTICKED] = ticks.unticked.toLongArray()
        }

        private companion object {
            const val UNTICKED = "move_unticked_set_ids"
        }
    }
