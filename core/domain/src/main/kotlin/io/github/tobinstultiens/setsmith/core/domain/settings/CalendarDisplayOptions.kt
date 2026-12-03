package io.github.tobinstultiens.setsmith.core.domain.settings

/** Which view of the calendar is shown. */
enum class CalendarView {
    MONTH,
    LIST,
}

/**
 * How the calendar looks.
 *
 * @property view the month grid or the list of workouts.
 * @property oneDot whether a workout day in the month grid gets a single dot instead of one per trained category.
 * @property listShowDots whether a list entry shows a dot per trained category.
 * @property listShowCategoryNames whether a list entry names the trained categories.
 * @property listShowSets whether a list entry shows the exercises with their sets.
 */
data class CalendarDisplayOptions(
    val view: CalendarView = CalendarView.MONTH,
    val oneDot: Boolean = false,
    val listShowDots: Boolean = true,
    val listShowCategoryNames: Boolean = true,
    val listShowSets: Boolean = true,
) {
    companion object {
        val Default = CalendarDisplayOptions()
    }
}
