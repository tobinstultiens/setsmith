package io.github.tobinstultiens.setsmith.core.data.db.dao

import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutSetEntity
import io.github.tobinstultiens.setsmith.core.data.repository.toDomain
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutOrder
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import java.time.LocalDate

/**
 * One member of a superset with its superset's columns (LOG-11), as [SUPERSET_MEMBER_COLUMNS] reads them: the
 * member's place in its day is its exercise's [position] there, ties broken by its first logged set
 * ([firstSetId]), as `WorkoutOrder` orders a day.
 */
internal data class SupersetMemberRow(
    val id: Long,
    val date: LocalDate,
    val name: String,
    val color: Int,
    val jumpBetweenExercises: Boolean,
    val restAfterFullRound: Boolean,
    val exerciseId: Long,
    val position: Int?,
    val firstSetId: Long?,
)

/** A member of a superset as the order writes need it: which superset, which exercise. */
internal data class SupersetMembership(
    val supersetId: Long,
    val exerciseId: Long,
)

/** The columns of a [SupersetMemberRow], from `superset` as `su` joined with its members `m`. */
internal const val SUPERSET_MEMBER_COLUMNS =
    """
    su.id AS id, su.date AS date, su.name AS name, su.color AS color,
    su.jump_between_exercises AS jumpBetweenExercises, su.rest_after_full_round AS restAfterFullRound,
    m.exercise_id AS exerciseId,
    (SELECT MIN(s.exercise_position) FROM workout_set AS s
        WHERE s.date = m.date AND s.exercise_id = m.exercise_id) AS position,
    (SELECT MIN(s.id) FROM workout_set AS s WHERE s.date = m.date AND s.exercise_id = m.exercise_id) AS firstSetId
    FROM superset AS su JOIN superset_exercise AS m ON m.superset_id = su.id AND m.date = su.date
    """

/**
 * The supersets these rows describe: each with its members in the day's order, ordered by date (newest first when
 * [newestFirst]) and within a date by where their first member is.
 */
internal fun List<SupersetMemberRow>.toSupersets(newestFirst: Boolean = false): List<Superset> {
    val placeOf =
        compareBy<SupersetMemberRow>(
            { it.date },
            { it.position ?: Int.MAX_VALUE },
            { it.firstSetId ?: Long.MAX_VALUE },
            { it.exerciseId },
        )
    val supersets =
        groupBy { it.id }
            .values
            .map { rows -> rows.sortedWith(placeOf) }
            .sortedWith { first, second -> placeOf.compare(first.first(), second.first()) }
            .map { members ->
                val first = members.first()
                Superset(
                    id = first.id,
                    date = first.date,
                    name = first.name,
                    color = first.color,
                    jumpBetweenExercises = first.jumpBetweenExercises,
                    exerciseIds = members.map { it.exerciseId },
                    restAfterFullRound = first.restAfterFullRound,
                )
            }
    // A stable sort: within a date the supersets keep the day's order.
    return if (newestFirst) supersets.sortedByDescending { it.date } else supersets
}

/** The groups of exercise ids these memberships form, one per superset. */
internal fun List<SupersetMembership>.toGroups(): List<List<Long>> =
    groupBy({ it.supersetId }, { it.exerciseId }).values.toList()

/** The exercises of one day's [sets] in the day's order. */
internal fun dayOrder(sets: List<WorkoutSetEntity>): List<Long> = WorkoutOrder.exerciseIds(sets.map { it.toDomain() })

/**
 * Writes the positions 0, 1, 2, ... of [order] (reconciled with the exercises the day has, [WorkoutOrder.positions])
 * to the exercises of the day whose sets are [sets], and only to those whose position changes, with [write].
 */
internal suspend fun storeDayOrder(
    sets: List<WorkoutSetEntity>,
    order: List<Long>,
    write: suspend (exerciseId: Long, position: Int) -> Unit,
) {
    val positions = WorkoutOrder.positions(order, dayOrder(sets))
    val current = sets.groupBy({ it.exerciseId }, { it.exercisePosition })
    for ((exerciseId, position) in positions) {
        if (current.getValue(exerciseId).any { it != position }) write(exerciseId, position)
    }
}
