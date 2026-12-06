package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.lifecycle.SavedStateHandle
import io.github.tobinstultiens.setsmith.core.domain.calc.PlannedSets
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import kotlinx.coroutines.flow.StateFlow

/**
 * The planned set the Track tab's form stands on by itself (EFF-06, mock-up `Main.dc.html`): while the exercise has a
 * planned set left and no set is selected by hand, its values are in the fields and Save makes it done. Which set that
 * is comes from the domain ([PlannedSets.formTarget]); this only keeps it in [savedState], so it survives rotation and
 * the app being restored, and a Clear or a typed value is not overwritten by the next change of the day's sets.
 */
internal class TrainingPlanned(
    private val savedState: SavedStateHandle,
) {
    /** The planned set the form stands on, or null (no planned set left, or not worked out yet). */
    val standingId: StateFlow<Long?> = savedState.getStateFlow(KEY_STANDING, null)

    /** The set the form stands on for [exerciseDay]: [PlannedSets.formTarget] from the one it stood on. */
    fun target(exerciseDay: List<WorkoutSet>): WorkoutSet? = PlannedSets.formTarget(exerciseDay, standingId.value)

    /**
     * Puts the form on [target] (null: none left). Returns whether the fields are to be filled with its values: when it
     * is another set than before, or with [reload] (a selected set was let go of, so the fields hold that set's values).
     */
    fun standOn(
        target: WorkoutSet?,
        reload: Boolean,
    ): Boolean {
        val changed = target?.id != standingId.value
        savedState[KEY_STANDING] = target?.id
        return target != null && (changed || reload)
    }

    /**
     * Remembers [id] as the set the form stood on, before it is made done: the next planned set is then the one after
     * it, as on the board (after set 3, set 4).
     */
    fun saving(id: Long) {
        savedState[KEY_STANDING] = id
    }

    private companion object {
        const val KEY_STANDING = "plannedStanding"
    }
}
