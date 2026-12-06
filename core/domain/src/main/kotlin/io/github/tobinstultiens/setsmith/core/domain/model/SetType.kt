package io.github.tobinstultiens.setsmith.core.domain.model

/**
 * The kind of a logged set.
 *
 * - [NORMAL]: an ordinary set.
 * - [DROP] (EFF-01): a drop set, done straight after the set it follows at a lower weight. A drop belongs to that set
 *   through [WorkoutSet.parentSetId]; the parent is never a drop and is a set of the same exercise and date. A set
 *   with its drops is a chain (`DropChains`), which counts as one set.
 *
 * Warm-up and failure sets (draft #40) are not built.
 */
enum class SetType {
    NORMAL,
    DROP,
}
