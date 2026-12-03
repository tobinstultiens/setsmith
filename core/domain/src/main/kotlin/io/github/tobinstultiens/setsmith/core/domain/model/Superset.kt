package io.github.tobinstultiens.setsmith.core.domain.model

import java.time.LocalDate

/**
 * A superset (LOG-11): two or more exercises of one day's workout grouped under a [name] and a [color], logged in
 * turn. It belongs to its [date] only. An exercise is in at most one superset on a day, and all its sets of that day
 * are in it: the superset holds exercises, not sets, so a set logged later for a member belongs to it as well.
 *
 * @property color an ARGB colour from the category palette (`SupersetRules.isAllowedColor`).
 * @property jumpBetweenExercises whether saving a set of a member on the Track tab moves the training screen to the
 *   next member (`SupersetJump`); on by default.
 * @property exerciseIds its exercises in the day's order (`WorkoutOrder`), at least `SupersetRules.MIN_EXERCISES`.
 *   They are next to each other in that order (`SupersetOrder`).
 */
data class Superset(
    val id: Long,
    val date: LocalDate,
    val name: String,
    val color: Int,
    val jumpBetweenExercises: Boolean = true,
    val exerciseIds: List<Long>,
) {
    /** What the user chose for it. */
    val settings: SupersetSettings get() = SupersetSettings(name, color, jumpBetweenExercises)
}

/** What the user chooses for a superset: its [name] (stored trimmed), its [color] and the jump option. */
data class SupersetSettings(
    val name: String,
    val color: Int,
    val jumpBetweenExercises: Boolean = true,
)

/** The outcome of a change to a superset. */
sealed interface SupersetWriteResult {
    /** The change is stored; [supersetId] is the superset it was made to (null when it was dissolved). */
    data class Done(
        val supersetId: Long?,
    ) : SupersetWriteResult

    /**
     * Nothing was written: the day or the superset is no longer what the change was asked for (an exercise left the
     * day or joined another superset meanwhile, the superset is gone), or the name or colour is not accepted.
     */
    data object Refused : SupersetWriteResult
}

/**
 * "Copy superset" (LOG-11): add the superset [seen] (of an earlier day) with its exercises and their sets of that
 * day to [target]. The write refuses when the superset is no longer what the user chose (`SupersetTransfer`).
 */
data class SupersetCopyRequest(
    val seen: Superset,
    val target: LocalDate,
)
