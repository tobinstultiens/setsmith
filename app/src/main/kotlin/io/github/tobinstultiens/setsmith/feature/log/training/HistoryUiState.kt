package io.github.tobinstultiens.setsmith.feature.log.training

import io.github.tobinstultiens.setsmith.core.domain.calc.NumberedSet
import io.github.tobinstultiens.setsmith.core.domain.calc.SetDetails
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutTotals
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import java.time.LocalDate

/** One workout of the history: its date, its sets numbered from 1 within the day, and the day's [totals]. */
data class HistoryDay(
    val date: LocalDate,
    val sets: List<NumberedSet>,
    val totals: WorkoutTotals = WorkoutTotals(setCount = sets.count { !it.isDrop }),
)

/** The totals of the workout whose header was tapped, shown in a dialog. */
data class HistoryTotals(
    val date: LocalDate,
    val totals: WorkoutTotals,
)

/** The details shown under one set: [number] is its position in its workout. */
data class HistoryDetails(
    val date: LocalDate,
    val number: Int,
    val set: WorkoutSet,
    val details: SetDetails,
)

/** What the screen has to do now that the ViewModel cannot do it; shown once, then cleared with `onExitHandled`. */
sealed interface HistoryExit {
    /** Open set [setId] of [date] for editing in the Track tab of that day. */
    data class EditSet(
        val date: LocalDate,
        val setId: Long,
    ) : HistoryExit

    /** The selected sets were copied: show the Track tab of the day they were copied to. */
    data object ShowTrack : HistoryExit
}

/**
 * What the History tab shows. [days] are the loaded pages, newest first; more are loaded while [endReached] is
 * false. [selectedSetIds] are only meaningful while [isSelecting]. [copyDate] is the day the training screen is
 * open on, where selected sets are copied to; null in the exercise overview, which is read-only ([isReadOnly]).
 * [showRecords] is whether the trophy is shown on record sets (the setting "Track personal records"), [showEffort]
 * whether the effort marker is shown (the setting "Track effort", EFF-02). [currentYear] decides which day headers show the year.
 */
data class HistoryUiState(
    val isLoading: Boolean = true,
    val exerciseType: ExerciseType? = null,
    val unitSystem: UnitSystem = UnitSystem.Default,
    val days: List<HistoryDay> = emptyList(),
    val isLoadingMore: Boolean = false,
    val endReached: Boolean = false,
    val isSelecting: Boolean = false,
    val selectedSetIds: Set<Long> = emptySet(),
    val totals: HistoryTotals? = null,
    val details: HistoryDetails? = null,
    val copyDate: LocalDate? = null,
    val exit: HistoryExit? = null,
    val showRecords: Boolean = true,
    val showEffort: Boolean = true,
    val currentYear: Int = LocalDate.now().year,
) {
    val isEmpty: Boolean get() = !isLoading && days.isEmpty()

    /** Whether sets can only be looked at: no selecting, copying or editing (the exercise overview). */
    val isReadOnly: Boolean get() = copyDate == null
}
