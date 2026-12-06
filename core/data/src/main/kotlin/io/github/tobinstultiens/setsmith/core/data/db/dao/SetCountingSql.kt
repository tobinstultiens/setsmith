package io.github.tobinstultiens.setsmith.core.data.db.dao

/**
 * The SQL form of `SetCounting.count` (EFF-01) for a row of `workout_set` read without an alias: it counts as a set
 * when it is done and is not a drop of a set that is not a drop itself, so a set with its drops counts once and a
 * planned set not at all. Used where a count is made in a query; the domain rule and these queries are tested to agree.
 */
internal const val COUNTED_SET =
    "workout_set.is_planned = 0 AND NOT (workout_set.set_type = 'DROP' AND EXISTS " +
        "(SELECT 1 FROM workout_set AS chain_parent WHERE chain_parent.id = workout_set.parent_set_id " +
        "AND chain_parent.set_type != 'DROP'))"
