package io.github.tobinstultiens.setsmith.core.domain.model

import io.github.tobinstultiens.setsmith.core.domain.calc.DoneRefusal
import io.github.tobinstultiens.setsmith.core.domain.calc.SetError

/** The outcome of making a planned set done (EFF-01, `SetChainRepository.markSetDone`). */
sealed interface SetDoneResult {
    /** The set is done with its new values ([set], as stored); [dropsReweighed] of its planned drops got a new weight. */
    data class Done(
        val set: WorkoutSet,
        val dropsReweighed: Int,
    ) : SetDoneResult

    /** Nothing was written, for [reason]. */
    data class Refused(
        val reason: DoneRefusal,
    ) : SetDoneResult

    /** The values are not allowed for the exercise (`SetValidation`); nothing was written. */
    data class Invalid(
        val error: SetError,
    ) : SetDoneResult
}

/** The outcome of adding a drop (EFF-01, `AddDropUseCase`). */
sealed interface AddDropResult {
    /** The drop is stored; [drop] is it as stored. */
    data class Added(
        val drop: WorkoutSet,
    ) : AddDropResult

    /** The values are not allowed for the exercise; nothing was written. */
    data class Invalid(
        val error: SetError,
    ) : AddDropResult

    /** There is no such set of the exercise, or it is a drop itself; nothing was written. */
    data object NoParent : AddDropResult

    /** The set is still planned: a planned set is made done before a drop is added to it. Nothing was written. */
    data object ParentPlanned : AddDropResult
}

/** How the weight of a new drop is given (EFF-01): as a percentage of its set's weight, or typed. */
sealed interface DropAmount {
    /** [percent] of the set's weight, by the drop weight rule (`DropWeight`); 5 to 95. */
    data class Percent(
        val percent: Int,
    ) : DropAmount

    /** A typed weight, in stored kilograms. */
    data class Weight(
        val kilograms: Double,
    ) : DropAmount
}

/** What deleting a set removed (EFF-01, `SetChainRepository.deleteSet`): nothing when it was gone. */
data class SetDeletion(
    val deleted: Boolean,
    val drops: Int,
) {
    companion object {
        val Nothing = SetDeletion(deleted = false, drops = 0)
    }
}
