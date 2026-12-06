package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.model.DropSteps
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedDrops

/**
 * The Drops row of a routine set's plan form (EFF-04; `docs/calculations.md`, "Predefined sets in routines"): which
 * toggles it offers and what a tap does.
 */
object DropToggleRules {
    /**
     * The toggles of the Drops row of a set planning [planned] (EFF-04): one per drop step of the settings ([steps])
     * and, besides them, each planned percentage that is no longer a step (it stays visible on that set until it is
     * turned off), largest first.
     */
    fun dropOptions(
        steps: DropSteps,
        planned: PlannedDrops,
    ): List<Int> = (steps.percents + planned.percents).distinct().sortedDescending()

    /** [planned] with [percent] turned off when it is on, else on; kept largest first. */
    fun toggledDrop(
        planned: PlannedDrops,
        percent: Int,
    ): PlannedDrops {
        val percents = planned.percents
        return if (percent in percents) {
            PlannedDrops.of(percents - percent) ?: planned
        } else {
            PlannedDrops.of(percents + percent) ?: planned
        }
    }
}
