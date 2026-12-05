package io.github.tobinstultiens.setsmith.feature.log.picker

import io.github.tobinstultiens.setsmith.shared.RoutineDayUi
import java.time.LocalDate

/** A routine of the picker's title menu. */
data class PickerRoutineChoice(
    val id: Long,
    val name: String,
)

/** The question before "Log all" of the day [dayId]: the workout already has [logged] of its exercises. */
data class PickerLogWarningUi(
    val dayId: Long,
    val logged: Int,
)

/**
 * The picker's routine view (GAP-06): the [routines] of the title menu, the [routineId] listed (null: all exercises)
 * and its [days] as blocks, already filtered by the search text ([isSearching] says there is one, so the screen can
 * tell "no days" from "nothing found"). [date] is the day being edited. [logWarning] is the open question before
 * "Log all"; [openLogDayId] turns non-null when the review of that day is to open, until the screen has opened it.
 */
data class PickerRoutineUiState(
    val isLoading: Boolean = true,
    val routines: List<PickerRoutineChoice> = emptyList(),
    val routineId: Long? = null,
    val days: List<RoutineDayUi> = emptyList(),
    val isSearching: Boolean = false,
    val date: LocalDate? = null,
    val logWarning: PickerLogWarningUi? = null,
    val openLogDayId: Long? = null,
) {
    /** The routine listed, null for all exercises. */
    val routine: PickerRoutineChoice? get() = routines.firstOrNull { it.id == routineId }
}
