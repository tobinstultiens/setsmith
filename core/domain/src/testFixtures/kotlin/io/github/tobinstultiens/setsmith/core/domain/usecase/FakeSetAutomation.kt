package io.github.tobinstultiens.setsmith.core.domain.usecase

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

    override suspend fun afterSave(
        saved: WorkoutSet,
        origin: SetOrigin,
    ) {
        this.saved += saved to origin
    }

    override suspend fun afterTick(
        set: WorkoutSet,
        isCompleted: Boolean,
    ) {
        ticked += set to isCompleted
    }
}
