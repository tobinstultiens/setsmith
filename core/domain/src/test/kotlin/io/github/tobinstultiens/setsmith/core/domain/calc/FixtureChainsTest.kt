package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureChains
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureGoals
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureStatistics
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The fixture with drops and planned sets (EFF-01, [FixtureChains]). The fixture's own tests run unchanged on
 * [FixtureDataset.sets], which holds no drop and no planned set: that is the proof that nothing changes without them.
 * Here every calculation gives the same answer with the planned twins added, and the drops count in totals only.
 */
class FixtureChainsTest {
    private val withPlanned = FixtureDataset.sets + FixtureChains.planned
    private val withDrops = FixtureDataset.sets + FixtureChains.benchDrops

    private fun setsOf(
        sets: List<WorkoutSet>,
        exerciseId: Long,
    ) = sets.filter { it.exerciseId == exerciseId }

    @Test
    fun `the planned twins would change every answer if they counted`() {
        // The precondition of the tests below: counted as done sets, the twins are records and change the totals.
        val asDone = FixtureDataset.sets + FixtureChains.planned.map { it.copy(isPlanned = false) }
        val bench = FixtureDataset.benchPress
        assertNotEquals(
            PersonalRecords.recordSetIds(bench.type, FixtureDataset.setsOf(bench)),
            PersonalRecords.recordSetIds(bench.type, setsOf(asDone, bench.id)),
        )
    }

    @Test
    fun `records, estimates and top sets are the same with planned sets`() {
        for (exercise in FixtureDataset.exercises) {
            val plain = FixtureDataset.setsOf(exercise)
            val planned = setsOf(withPlanned, exercise.id)
            assertEquals(
                exercise.name,
                PersonalRecords.recordSetIds(exercise.type, plain),
                PersonalRecords.recordSetIds(exercise.type, planned),
            )
            assertEquals(exercise.name, PersonalRecords.actualRecords(plain), PersonalRecords.actualRecords(planned))
            assertEquals(
                exercise.name,
                PersonalRecords.estimatedRecords(plain, 15),
                PersonalRecords.estimatedRecords(planned, 15),
            )
            for (date in plain.map { it.date }.distinct()) {
                val day = { sets: List<WorkoutSet> -> sets.filter { it.date == date } }
                assertEquals(
                    PersonalRecords.topSet(exercise.type, day(plain)),
                    PersonalRecords.topSet(exercise.type, day(planned)),
                )
                assertEquals(WorkoutTotals.of(exercise.type, day(plain)), WorkoutTotals.of(exercise.type, day(planned)))
            }
        }
        assertEquals(
            FixtureDataset.expectedRecordSetIds,
            FixtureDataset.exercises
                .flatMap {
                    PersonalRecords.recordSetIds(
                        it.type,
                        setsOf(withPlanned, it.id),
                    )
                }.toSet(),
        )
    }

    @Test
    fun `statistics of every fixture period are the same with planned sets`() {
        for (case in FixtureStatistics.cases) {
            val exercise = FixtureDataset.exercises.first { it.id == case.exerciseId }
            val period = StatisticsPeriods.span(case.kind, case.day, case.weekStart, case.custom)
            assertEquals(
                case.name,
                ExerciseStatistics.of(exercise.type, FixtureDataset.setsOf(exercise), period, case.system),
                ExerciseStatistics.of(exercise.type, setsOf(withPlanned, exercise.id), period, case.system),
            )
        }
    }

    @Test
    fun `every graph and every goal is the same with planned sets`() {
        for (exercise in FixtureDataset.exercises) {
            for (metric in GraphMetric.entries) {
                for (repCount in listOf(1, 5, 8)) {
                    val series = { sets: List<WorkoutSet> ->
                        GraphSeries.of(
                            exercise.type,
                            sets,
                            metric,
                            DateSpan.Unbounded,
                            repCount,
                            UnitSystem.METRIC,
                            UnitSystem.METRIC,
                        )
                    }
                    assertEquals(
                        "${exercise.name} $metric",
                        series(FixtureDataset.setsOf(exercise)),
                        series(setsOf(withPlanned, exercise.id)),
                    )
                }
            }
        }
        for (case in FixtureGoals.all) {
            assertEquals(
                case.name,
                GoalValues.current(case.goal, case.exercise.type, FixtureDataset.sets, case.repCap),
                GoalValues.current(case.goal, case.exercise.type, withPlanned, case.repCap),
            )
        }
    }

    @Test
    fun `the calendar has the same days with planned sets and no day for a day of planned sets only`() {
        val exercises = FixtureDataset.exercises.associateBy { it.id }
        val days = WorkoutDays.build(withPlanned, exercises, emptyList())
        assertEquals(WorkoutDays.build(FixtureDataset.sets, exercises, emptyList()), days)
        assertTrue(days.none { it.date == FixtureChains.plannedOnlyDay })
    }

    @Test
    fun `drops count in the day's totals and never in a record, an estimate or the top set`() {
        val bench = FixtureDataset.benchPress
        val plain = FixtureDataset.setsOf(bench)
        val dropped = setsOf(withDrops, bench.id)
        assertEquals(PersonalRecords.recordSetIds(bench.type, plain), PersonalRecords.recordSetIds(bench.type, dropped))
        assertEquals(PersonalRecords.actualRecords(plain), PersonalRecords.actualRecords(dropped))
        assertEquals(PersonalRecords.estimatedRecords(plain, 15), PersonalRecords.estimatedRecords(dropped, 15))

        val day = dropped.filter { it.date == FixtureChains.dropDay }
        assertEquals(FixtureChains.DROP_PARENT_ID, PersonalRecords.topSet(bench.type, day)?.id)
        val totals = WorkoutTotals.of(bench.type, day)
        assertEquals(FixtureChains.EXPECTED_DROP_DAY_SETS, totals.setCount)
        assertEquals(FixtureChains.EXPECTED_DROP_DAY_REPS, totals.reps)
        assertEquals(FixtureChains.EXPECTED_DROP_DAY_VOLUME_KG, totals.volumeKg!!, 0.0)
        assertEquals(FixtureChains.EXPECTED_BEST_ONE_REP_MAX_KG, totals.bestOneRepMaxKg!!, 0.0001)
    }

    @Test
    fun `drops add to the statistics totals and not to the set count or the maxima`() {
        val bench = FixtureDataset.benchPress
        val span = DateSpan(FixtureChains.dropDay, FixtureChains.dropDay)
        val plain = ExerciseStatistics.of(bench.type, FixtureDataset.setsOf(bench), span, UnitSystem.METRIC)!!
        val dropped = ExerciseStatistics.of(bench.type, setsOf(withDrops, bench.id), span, UnitSystem.METRIC)!!
        assertEquals(plain.sets, dropped.sets)
        assertEquals(plain.workouts, dropped.workouts)
        assertEquals(FixtureChains.EXPECTED_DROP_DAY_REPS, dropped.reps)
        assertEquals(FixtureChains.EXPECTED_DROP_DAY_VOLUME_KG, dropped.volumeKg!!, 0.0)
        assertEquals(plain.maxWeight, dropped.maxWeight)
        assertEquals(plain.bestOneRepMax, dropped.bestOneRepMax)
    }
}
