package io.github.tobinstultiens.setsmith.core.domain.model

import io.github.tobinstultiens.setsmith.core.domain.calc.DateSpan
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import java.time.LocalDate

/**
 * A target for one exercise (PRG-07): reach at least [target] in the measure of [type]. The current value is not
 * stored; it is computed from the exercise's sets dated inside [window] (`GoalValues`).
 *
 * @property id database id; 0 for a goal that has not been stored yet.
 * @property target in the stored unit of [GoalType.measure]: kilograms, whole reps, metres or whole seconds.
 * @property start the first day whose sets count; null counts from the beginning.
 * @property end the last day whose sets count; null counts until today and beyond.
 * @property position the goal's place in the user's order of the goal list; lower comes first.
 */
data class Goal(
    val id: Long = 0,
    val exerciseId: Long,
    val type: GoalType,
    val target: Double,
    val start: LocalDate? = null,
    val end: LocalDate? = null,
    val position: Int = 0,
) {
    /** The dates whose sets count, both ends included. */
    val window: DateSpan get() = DateSpan(start, end)
}
