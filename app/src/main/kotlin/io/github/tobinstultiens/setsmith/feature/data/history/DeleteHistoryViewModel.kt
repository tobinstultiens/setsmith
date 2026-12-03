package io.github.tobinstultiens.setsmith.feature.data.history

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.HistoryDeletionRules
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryCounts
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryDeletion
import io.github.tobinstultiens.setsmith.core.domain.model.HistoryScope
import io.github.tobinstultiens.setsmith.core.domain.repository.AutomaticBackupStateRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.HistoryDeletionRepository
import io.github.tobinstultiens.setsmith.core.domain.usecase.DeleteWorkoutHistoryUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * Delete workout history (DAT-04). The user picks all history, a date range (both days chosen in the calendar's pick
 * mode) or one exercise (chosen in the exercise picker's pick mode); the screen shows live what that would remove.
 * Nothing is deleted on the first tap: [onDeleteClick] opens a second step that holds the numbers it showed, and only
 * [onConfirmDelete] deletes, with exactly those numbers, so the delete is refused if the history changed in between.
 * For all history the second step also needs the word shown on the screen typed.
 *
 * The choice, the range, the exercise, the open second step with its numbers, the typed word and the last result are
 * kept in the saved state, so they survive rotation and the app being killed in the background.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DeleteHistoryViewModel
    @Inject
    constructor(
        private val savedState: SavedStateHandle,
        private val deletions: HistoryDeletionRepository,
        private val exercises: ExerciseRepository,
        automaticBackups: AutomaticBackupStateRepository,
        private val deleteHistory: DeleteWorkoutHistoryUseCase,
    ) : ViewModel() {
        private val form = MutableStateFlow(restore())

        private val exerciseList: Flow<List<Exercise>?> =
            exercises.observeExercises().map<List<Exercise>, List<Exercise>?> { it }.onStart { emit(null) }

        /** What the current choice would delete; null while it is incomplete. */
        private val scope: Flow<HistoryScope?> =
            combine(form, exerciseList) { current, all -> current.scope(all) }.distinctUntilChanged()

        /** The counts of a scope, paired with it so counts of a choice the user left are never shown for the new one. */
        private val counts: Flow<Pair<HistoryScope, HistoryCounts>?> =
            scope.flatMapLatest { current ->
                if (current == null) flowOf(null) else deletions.observeCounts(current).map { current to it }
            }

        val uiState: StateFlow<DeleteHistoryUiState> =
            combine(form, exerciseList, scope, counts.onStart { emit(null) }, automaticBackups.status) {
                current,
                all,
                currentScope,
                counted,
                backup,
                ->
                DeleteHistoryUiState(
                    choice = current.choice,
                    rangeStart = current.start,
                    rangeEnd = current.end,
                    exerciseId = current.exerciseId,
                    exerciseName = all?.firstOrNull { it.id == current.exerciseId }?.name,
                    scope = currentScope,
                    counts = counted?.takeIf { it.first == currentScope }?.second,
                    confirmation = current.confirmation,
                    typedWord = current.typedWord,
                    isDeleting = current.isDeleting,
                    result = current.result,
                    automaticBackup = AutomaticBackupInfo(backup.folder != null, backup.lastSuccessAt),
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DeleteHistoryUiState())

        fun onChoiceSelected(choice: HistoryChoice) = change { it.copy(choice = choice) }

        /** The first day of the range, picked in the calendar. */
        fun onRangeStartPicked(date: LocalDate) = change { it.copy(choice = HistoryChoice.RANGE, start = date) }

        /** The last day of the range, picked in the calendar. */
        fun onRangeEndPicked(date: LocalDate) = change { it.copy(choice = HistoryChoice.RANGE, end = date) }

        /** The exercise whose history is to go, picked in the exercise picker. */
        fun onExercisePicked(exerciseId: Long) =
            change { it.copy(choice = HistoryChoice.EXERCISE, exerciseId = exerciseId) }

        /** First step: opens the confirmation with the numbers shown now. Deletes nothing. */
        fun onDeleteClick() {
            val shown = uiState.value
            val confirmation =
                shown.scope?.let { scope -> shown.counts?.let { counts -> HistoryConfirmation(scope, counts) } }
            if (shown.canDelete && confirmation != null && form.value.confirmation == null) {
                update { it.copy(confirmation = confirmation, typedWord = "") }
            }
        }

        fun onTypedWordChange(text: String) = update { it.copy(typedWord = text) }

        fun onDismissConfirmation() = update { it.copy(confirmation = null, typedWord = "") }

        /**
         * Second step: deletes what the open confirmation shows, with exactly its numbers. [word] is the word the
         * screen asked for; for all history nothing happens until it is typed.
         */
        fun onConfirmDelete(word: String) {
            val current = form.value
            val confirmation = current.confirmation
            val confirmed =
                confirmation != null &&
                    !current.isDeleting &&
                    (!confirmation.needsTypedWord || HistoryDeletionRules.isWordTyped(current.typedWord, word))
            if (!confirmed || confirmation == null) return
            update { it.copy(isDeleting = true) }
            viewModelScope.launch {
                val outcome = deleteHistory(confirmation.scope, confirmation.counts)
                update {
                    it.copy(
                        isDeleting = false,
                        confirmation = null,
                        typedWord = "",
                        result =
                            when (outcome) {
                                is HistoryDeletion.Deleted -> DeleteHistoryResult.Deleted(outcome.removed)
                                is HistoryDeletion.Changed -> DeleteHistoryResult.Changed
                            },
                    )
                }
            }
        }

        /** A change of what is to be deleted: the last result no longer applies. */
        private fun change(transform: (Form) -> Form) = update { transform(it).copy(result = null) }

        private fun update(transform: (Form) -> Form) {
            form.update(transform)
            save(form.value)
        }

        private fun restore(): Form =
            Form(
                choice = savedState.get<String>(KEY_CHOICE)?.let(HistoryChoice::valueOf),
                start = savedState.get<String>(KEY_START)?.let(LocalDate::parse),
                end = savedState.get<String>(KEY_END)?.let(LocalDate::parse),
                exerciseId = savedState.get<Long>(KEY_EXERCISE),
                confirmation =
                    decodeScope(savedState.get<String>(KEY_CONFIRM_SCOPE))?.let { scope ->
                        decodeCounts(
                            savedState.get<IntArray>(KEY_CONFIRM_COUNTS),
                        )?.let { HistoryConfirmation(scope, it) }
                    },
                typedWord = savedState.get<String>(KEY_TYPED).orEmpty(),
                result =
                    when (savedState.get<String>(KEY_RESULT)) {
                        RESULT_CHANGED -> {
                            DeleteHistoryResult.Changed
                        }

                        RESULT_DELETED -> {
                            decodeCounts(
                                savedState.get<IntArray>(KEY_RESULT_COUNTS),
                            )?.let(DeleteHistoryResult::Deleted)
                        }

                        else -> {
                            null
                        }
                    },
            )

        private fun save(form: Form) {
            savedState[KEY_CHOICE] = form.choice?.name
            savedState[KEY_START] = form.start?.toString()
            savedState[KEY_END] = form.end?.toString()
            savedState[KEY_EXERCISE] = form.exerciseId
            savedState[KEY_CONFIRM_SCOPE] = form.confirmation?.scope?.let(::encodeScope)
            savedState[KEY_CONFIRM_COUNTS] = form.confirmation?.counts?.let(::encodeCounts)
            savedState[KEY_TYPED] = form.typedWord
            savedState[KEY_RESULT] =
                when (form.result) {
                    null -> null
                    DeleteHistoryResult.Changed -> RESULT_CHANGED
                    is DeleteHistoryResult.Deleted -> RESULT_DELETED
                }
            savedState[KEY_RESULT_COUNTS] = (form.result as? DeleteHistoryResult.Deleted)?.removed?.let(::encodeCounts)
        }

        /** What the user has chosen and confirmed so far; everything else is derived. */
        private data class Form(
            val choice: HistoryChoice? = null,
            val start: LocalDate? = null,
            val end: LocalDate? = null,
            val exerciseId: Long? = null,
            val confirmation: HistoryConfirmation? = null,
            val typedWord: String = "",
            val isDeleting: Boolean = false,
            val result: DeleteHistoryResult? = null,
        ) {
            /** The scope of the choice; one exercise only once it is known to exist in [exercises]. */
            fun scope(exercises: List<Exercise>?): HistoryScope? =
                when (choice) {
                    null -> {
                        null
                    }

                    HistoryChoice.ALL -> {
                        HistoryScope.All
                    }

                    HistoryChoice.RANGE -> {
                        HistoryDeletionRules.rangeScope(start, end)
                    }

                    HistoryChoice.EXERCISE -> {
                        exerciseId
                            ?.takeIf { id -> exercises?.any { it.id == id } == true }
                            ?.let(HistoryScope::OneExercise)
                    }
                }
        }

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
            const val KEY_CHOICE = "deleteHistoryChoice"
            const val KEY_START = "deleteHistoryStart"
            const val KEY_END = "deleteHistoryEnd"
            const val KEY_EXERCISE = "deleteHistoryExercise"
            const val KEY_CONFIRM_SCOPE = "deleteHistoryConfirmScope"
            const val KEY_CONFIRM_COUNTS = "deleteHistoryConfirmCounts"
            const val KEY_TYPED = "deleteHistoryTyped"
            const val KEY_RESULT = "deleteHistoryResult"
            const val KEY_RESULT_COUNTS = "deleteHistoryResultCounts"
            const val RESULT_CHANGED = "changed"
            const val RESULT_DELETED = "deleted"
            const val SCOPE_ALL = "all"
            const val SCOPE_RANGE = "range"
            const val SCOPE_EXERCISE = "exercise"
            const val SETS = 0
            const val SETS_WITH_COMMENTS = 1
            const val EMPTIED_DAYS = 2
            const val WORKOUT_COMMENTS = 3
            const val WORKOUT_TIMES = 4
            const val COUNT_FIELDS = 5

            fun encodeScope(scope: HistoryScope): String =
                when (scope) {
                    HistoryScope.All -> SCOPE_ALL
                    is HistoryScope.DateRange -> "$SCOPE_RANGE/${scope.start}/${scope.end}"
                    is HistoryScope.OneExercise -> "$SCOPE_EXERCISE/${scope.exerciseId}"
                }

            fun decodeScope(text: String?): HistoryScope? {
                val parts = text?.split('/') ?: return null
                return when (parts.first()) {
                    SCOPE_ALL -> HistoryScope.All
                    SCOPE_RANGE -> HistoryDeletionRules.rangeScope(LocalDate.parse(parts[1]), LocalDate.parse(parts[2]))
                    SCOPE_EXERCISE -> HistoryScope.OneExercise(parts[1].toLong())
                    else -> null
                }
            }

            fun encodeCounts(counts: HistoryCounts): IntArray =
                intArrayOf(
                    counts.sets,
                    counts.setsWithComments,
                    counts.emptiedDays,
                    counts.workoutComments,
                    counts.workoutTimes,
                )

            fun decodeCounts(values: IntArray?): HistoryCounts? =
                values?.takeIf { it.size == COUNT_FIELDS }?.let {
                    HistoryCounts(
                        it[SETS],
                        it[SETS_WITH_COMMENTS],
                        it[EMPTIED_DAYS],
                        it[WORKOUT_COMMENTS],
                        it[WORKOUT_TIMES],
                    )
                }
        }
    }
