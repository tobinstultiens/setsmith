package io.github.tobinstultiens.setsmith.feature.log.share

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.WeightUnitRules
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutShare
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTicks
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutShareOptions
import io.github.tobinstultiens.setsmith.core.domain.usecase.BuildWorkoutShareUseCase
import io.github.tobinstultiens.setsmith.navigation.ShareWorkoutKey
import io.github.tobinstultiens.setsmith.shared.TickExerciseUi
import io.github.tobinstultiens.setsmith.shared.TickSetUi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Drives the share review (GAP-01): the sets of the day, all ticked, to untick; "Share" builds the text of the
 * ticked sets only (the rules are `WorkoutTicks` and `BuildWorkoutShareUseCase` in `:core:domain`). The unticked sets
 * are kept in [SavedStateHandle], so the choice survives rotation and the app being killed. The two share options
 * are the remembered ones and change for later shares too.
 */
@HiltViewModel(assistedFactory = ShareWorkoutViewModel.Factory::class)
class ShareWorkoutViewModel
    @AssistedInject
    constructor(
        private val savedState: SavedStateHandle,
        private val settings: SettingsRepository,
        workouts: WorkoutRepository,
        exercises: ExerciseRepository,
        private val build: BuildWorkoutShareUseCase,
        @Assisted key: ShareWorkoutKey,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(key: ShareWorkoutKey): ShareWorkoutViewModel
        }

        private val date = LocalDate.parse(key.date)
        private val unticked = savedState.getStateFlow(UNTICKED, LongArray(0))
        private val requests = MutableStateFlow<WorkoutShare?>(null)

        val uiState: StateFlow<ShareWorkoutUiState> =
            combine(
                workouts.observeSetsOn(date),
                exercises.observeExercises(),
                combine(settings.unitSystem, settings.workoutShareOptions, ::Pair),
                unticked,
                requests,
            ) { daySets, allExercises, (appSystem, options), untickedIds, request ->
                val ticks = WorkoutTicks.of(daySets, untickedIds.toSet())
                val exercisesById = allExercises.associateBy { it.id }
                val setsById = daySets.associateBy { it.id }
                ShareWorkoutUiState(
                    date = date,
                    isLoading = false,
                    exercises =
                        ticks.groups.mapNotNull { group ->
                            val exercise = exercisesById[group.exerciseId] ?: return@mapNotNull null
                            TickExerciseUi(
                                exerciseId = exercise.id,
                                name = exercise.name,
                                type = exercise.type,
                                weightUnits = WeightUnitRules.resolve(exercise.weightUnit, appSystem),
                                sets =
                                    group.setIds.mapIndexedNotNull { index, id ->
                                        setsById[id]?.let { TickSetUi(id, index + 1, it, ticks.isTicked(id)) }
                                    },
                            )
                        },
                    ticks = ticks,
                    options = options,
                    request = request,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ShareWorkoutUiState(date = date))

        /** Ticks or unticks the set [setId]. */
        fun onSetTickChange(
            setId: Long,
            ticked: Boolean,
        ) = save(uiState.value.ticks.withSet(setId, ticked))

        /** Ticks all sets of the exercise [exerciseId], or unticks them all when all are ticked. */
        fun onExerciseTickToggle(exerciseId: Long) = save(uiState.value.ticks.toggleExercise(exerciseId))

        /** An option was switched; it is remembered for the next share. */
        fun onOptionsChange(options: WorkoutShareOptions) {
            viewModelScope.launch { settings.setWorkoutShareOptions(options) }
        }

        /** "Share": builds the shared workout from the ticked sets with the options shown, for the share sheet. */
        fun onShareClick() {
            val state = uiState.value
            if (!state.canShare) return
            val ids = state.ticks.tickedIds.toSet()
            viewModelScope.launch { requests.value = build(date, state.options, ids) }
        }

        /** The shared workout was handed to the share sheet. */
        fun onRequestShown() {
            requests.value = null
        }

        private fun save(ticks: WorkoutTicks) {
            savedState[UNTICKED] = ticks.unticked.toLongArray()
        }

        private companion object {
            const val UNTICKED = "share_unticked_set_ids"
        }
    }
