package io.github.tobinstultiens.setsmith.core.domain.fixture

import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import java.time.LocalDate

/**
 * Drops and planned sets on top of [FixtureDataset] (EFF-01); `docs/calculations.md`, "Fixture dataset". Nothing here
 * is computed with the code under test.
 *
 * ## Planned sets: [planned]
 *
 * A planned twin of every fixture set, on the same day, with every value raised (weight doubled plus 10 kg, reps,
 * distance and time raised too), so each twin would be a new record, a new best and a bigger total if it counted;
 * and a day that holds only planned sets ([plannedOnlyDay], a bench set of 200 x 10). Planned sets count nowhere, so
 * every calculation on `FixtureDataset.sets + planned` must give what it gives on `FixtureDataset.sets`.
 *
 * ## Drops: [benchDrops]
 *
 * Two drops under bench set 13 (90 x 4 on 5 October): 95 x 6 (heavier than its set, typed; if a drop counted in
 * best-of values it would be a 6-rep record, fade the 4- and 5-rep records and give an estimated 1RM of
 * 95 / (1.0278 - 0.0278 x 6) = 110.33) and 60 x 6 (70% of a 90 kg set would be 63; this one was typed). Drops count
 * in totals and not in best-of values, so on 5 October the bench press is still 2 sets (13 with its drops, and 14),
 * with 4 + 12 + 6 + 6 = 28 reps and a volume of 90 x 4 + 0 x 12 + 95 x 6 + 60 x 6 = 360 + 570 + 360 = 1290 kg; its
 * best estimated 1RM stays 98.1890 (set 13) and the records stay those of [FixtureDataset.benchActualRecords].
 */
object FixtureChains {
    /** The day with only planned sets: no workout, but not an empty day either. */
    val plannedOnlyDay: LocalDate = LocalDate.of(2026, 12, 1)

    private const val PLANNED_ID_OFFSET = 10_000L

    /** The planned twins of every fixture set, and a planned-only day. */
    val planned: List<WorkoutSet> =
        FixtureDataset.sets.map { set ->
            set.copy(
                id = set.id + PLANNED_ID_OFFSET,
                order = set.order + 100,
                weightKg = if (set.weightKg > 0.0) set.weightKg * 2 + 10 else 0.0,
                reps = if (set.reps > 0) set.reps + 5 else 0,
                distanceMetres = if (set.distanceMetres > 0.0) set.distanceMetres * 2 else 0.0,
                durationSeconds = if (set.durationSeconds > 0) set.durationSeconds * 2 else 0,
                isPlanned = true,
            )
        } +
            WorkoutSet(
                id = 99_001,
                exerciseId = FixtureDataset.benchPress.id,
                date = plannedOnlyDay,
                order = 1,
                weightKg = 200.0,
                reps = 10,
                isPlanned = true,
            )

    /** The bench set the drops follow: 90 x 4 on 5 October. */
    const val DROP_PARENT_ID = 13L

    /** The day of the drops. */
    val dropDay: LocalDate = LocalDate.of(2026, 10, 5)

    /** The drops under bench set 13 (declared after [dropDay], which they use). */
    val benchDrops: List<WorkoutSet> =
        listOf(
            drop(id = 33, order = 2, weightKg = 95.0, reps = 6),
            drop(id = 34, order = 3, weightKg = 60.0, reps = 6),
        )

    /** The bench press on [dropDay] with the drops: 2 sets, 28 reps, 1290 kg; the best estimated 1RM stays 98.1890. */
    const val EXPECTED_DROP_DAY_SETS = 2
    const val EXPECTED_DROP_DAY_REPS = 28
    const val EXPECTED_DROP_DAY_VOLUME_KG = 1290.0
    const val EXPECTED_BEST_ONE_REP_MAX_KG = 98.1890

    private fun drop(
        id: Long,
        order: Int,
        weightKg: Double,
        reps: Int,
    ) = WorkoutSet(
        id = id,
        exerciseId = FixtureDataset.benchPress.id,
        date = dropDay,
        order = order,
        weightKg = weightKg,
        reps = reps,
        setType = SetType.DROP,
        parentSetId = DROP_PARENT_ID,
    )
}
