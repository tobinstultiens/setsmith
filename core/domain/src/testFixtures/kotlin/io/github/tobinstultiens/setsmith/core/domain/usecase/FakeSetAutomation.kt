package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.model.RestTrigger
import io.github.tobinstultiens.setsmith.core.domain.model.SetOrigin
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet

/**
 * A [SetAutomation] for tests of features that do not care about the timers: it starts and stops nothing and records
 * what it was handed, so a test can check that a save or tick reached it.
 */
class FakeSetAutomation : SetAutomation {
    /** The sets handed over after a save, with their origin, in order. */
    val saved = mutableListOf<Pair<WorkoutSet, SetOrigin>>()

    /** The sets handed over after a tick or untick, with the new tick, in order. */
    val ticked = mutableListOf<Pair<WorkoutSet, Boolean>>()

    /** The saves and ticks whose rest timer was held for planned drops (EFF-04), by set id. */
    val heldRest = mutableListOf<Long>()

    /** The sets handed over once their planned drops were saved or left (EFF-04), with the held trigger. */
    val afterDrops = mutableListOf<Pair<WorkoutSet, RestTrigger>>()

    override suspend fun afterSave(
        saved: WorkoutSet,
        origin: SetOrigin,
        holdRest: Boolean,
    ) {
        this.saved += saved to origin
        if (holdRest) heldRest += saved.id
    }

    override suspend fun afterTick(
        set: WorkoutSet,
        isCompleted: Boolean,
        holdRest: Boolean,
    ) {
        ticked += set to isCompleted
        if (holdRest) heldRest += set.id
    }

    override suspend fun afterPlannedDrops(
        set: WorkoutSet,
        trigger: RestTrigger,
    ) {
        afterDrops += set to trigger
    }
}
