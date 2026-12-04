package io.github.tobinstultiens.setsmith.core.domain.calc

import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset
import io.github.tobinstultiens.setsmith.core.domain.fixture.FixtureDataset.ExpectedActual
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.time.LocalDate

private val day = LocalDate.of(2026, 3, 1)

private fun set(
    id: Long,
    weight: Double = 0.0,
    reps: Int = 0,
    date: LocalDate = day,
    order: Int = 1,
    distance: Double = 0.0,
    seconds: Long = 0,
) = WorkoutSet(
    id = id,
    exerciseId = 1,
    date = date,
    order = order,
    weightKg = weight,
    reps = reps,
    distanceMetres = distance,
    durationSeconds = seconds,
)

private val weightAndReps = ExerciseType.WEIGHT_AND_REPS

class ActualRecordsTest {
    @Test
    fun `the heaviest weight at each rep count is the record`() {
        val records = PersonalRecords.actualRecords(listOf(set(1, 60.0, 8), set(2, 62.5, 8), set(3, 80.0, 3)))

        assertEquals(listOf(3 to 3L, 8 to 2L), records.map { it.reps to it.set.id })
    }

    @Test
    fun `of tied sets the earliest holds the record`() {
        val sets =
            listOf(
                set(3, 60.0, 8, date = day.plusDays(2)),
                set(1, 60.0, 8, date = day),
                set(2, 60.0, 8, date = day, order = 2),
            )

        assertEquals(
            1L,
            PersonalRecords
                .actualRecords(sets)
                .single()
                .set.id,
        )
    }

    @Test
    fun `a record beaten by the same weight at more reps is faded`() {
        val records = PersonalRecords.actualRecords(listOf(set(1, 100.0, 5), set(2, 100.0, 6)))

        assertEquals(listOf(true, false), records.map { it.isFaded })
    }

    @Test
    fun `a record beaten by more weight at more reps is faded`() {
        val records = PersonalRecords.actualRecords(listOf(set(1, 100.0, 5), set(2, 110.0, 6)))

        assertEquals(listOf(true, false), records.map { it.isFaded })
    }

    @Test
    fun `a record is not faded by more weight at fewer reps or less weight at more reps`() {
        val records = PersonalRecords.actualRecords(listOf(set(1, 100.0, 5), set(2, 120.0, 3), set(3, 90.0, 8)))

        assertEquals(listOf(false, false, false), records.map { it.isFaded })
    }

    @Test
    fun `bodyweight sets with zero weight are in no record`() {
        val records = PersonalRecords.actualRecords(listOf(set(1, 0.0, 12), set(2, 40.0, 5)))

        assertEquals(listOf(2L), records.map { it.set.id })
    }

    @Test
    fun `no sets and sets without reps give no record`() {
        assertEquals(emptyList<ActualRecord>(), PersonalRecords.actualRecords(emptyList()))
        assertEquals(emptyList<ActualRecord>(), PersonalRecords.actualRecords(listOf(set(1, 50.0, 0))))
    }

    @Test
    fun `the order of the sets given does not matter`() {
        val sets = FixtureDataset.benchSets
        assertEquals(PersonalRecords.actualRecords(sets), PersonalRecords.actualRecords(sets.reversed()))
        assertEquals(
            PersonalRecords.recordSetIds(weightAndReps, sets),
            PersonalRecords.recordSetIds(weightAndReps, sets.shuffled(kotlin.random.Random(7))),
        )
    }
}

class RecordMarksTest {
    @Test
    fun `weight and reps marks the actual records that are not faded`() {
        val sets = listOf(set(1, 100.0, 5), set(2, 100.0, 6), set(3, 120.0, 3))

        assertEquals(setOf(2L, 3L), PersonalRecords.recordSetIds(weightAndReps, sets))
    }

    @Test
    fun `a set that only ties a record is not marked`() {
        val sets = listOf(set(1, 100.0, 5), set(2, 100.0, 5, date = day.plusDays(1)))

        assertEquals(setOf(1L), PersonalRecords.recordSetIds(weightAndReps, sets))
    }

    @Test
    fun `a set on an earlier date that ties takes the record from the later set`() {
        val sets = listOf(set(1, 100.0, 5, date = day.plusDays(3)), set(2, 100.0, 5, date = day))

        assertEquals(setOf(2L), PersonalRecords.recordSetIds(weightAndReps, sets))
    }

    @Test
    fun `an exercise without sets or with only bodyweight sets has no record`() {
        assertEquals(emptySet<Long>(), PersonalRecords.recordSetIds(weightAndReps, emptyList()))
        assertEquals(emptySet<Long>(), PersonalRecords.recordSetIds(weightAndReps, listOf(set(1, 0.0, 15))))
    }

    @Test
    fun `the fixture bench press and squat have the trophies worked out by hand`() {
        assertEquals(
            FixtureDataset.expectedRecordSetIdsByExercise.getValue(1),
            PersonalRecords.recordSetIds(weightAndReps, FixtureDataset.benchSets),
        )
        assertEquals(
            FixtureDataset.expectedRecordSetIdsByExercise.getValue(2),
            PersonalRecords.recordSetIds(weightAndReps, FixtureDataset.squatSets),
        )
    }
}

/** The trophy rule of every one of the ten types: the single best entry in the main measure, the earliest of ties. */
@RunWith(Parameterized::class)
class SingleBestEntryTest(
    private val type: ExerciseType,
) {
    private val first = set(1, 10.0, 5, distance = 100.0, seconds = 60)
    private val better = set(2, 20.0, 9, distance = 200.0, seconds = 120, date = day.plusDays(1))
    private val tie = set(3, 20.0, 9, distance = 200.0, seconds = 120, date = day.plusDays(2))
    private val worse = set(4, 15.0, 7, distance = 150.0, seconds = 90, date = day.plusDays(3))

    private fun recordsOf(vararg sets: WorkoutSet) = PersonalRecords.recordSetIds(type, sets.toList())

    @Test
    fun `the best entry in the main measure holds the trophy`() {
        // For weight and reps 20 x 9 is the only record that is not faded (it fades 10 x 5 and 15 x 7).
        assertEquals(setOf(2L), recordsOf(first, better, worse))
    }

    @Test
    fun `of tied entries the earliest holds it and the tie gets none`() {
        assertEquals(setOf(2L), recordsOf(first, better, tie, worse))
        assertEquals(setOf(2L), recordsOf(tie, worse, better, first))
    }

    @Test
    fun `no entry above zero means no trophy`() {
        assertEquals(emptySet<Long>(), recordsOf(set(1), set(2)))
        assertEquals(emptySet<Long>(), recordsOf())
    }

    @Test
    fun `the main measure is weight, else reps, else distance, else time`() {
        val set = set(1, 11.0, 12, distance = 13.0, seconds = 14)
        val expected =
            when {
                type.hasWeight -> 11.0
                type.hasReps -> 12.0
                type.hasDistance -> 13.0
                else -> 14.0
            }
        assertEquals(expected, PersonalRecords.mainMeasure(type, set), 0.0)
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun types(): List<ExerciseType> = ExerciseType.entries
    }
}

class SingleBestEntryRulesTest {
    @Test
    fun `weight and distance goes by weight and not by distance`() {
        val heavy = set(1, 50.0, distance = 10.0)
        val far = set(2, 40.0, distance = 900.0, date = day.plusDays(1))

        assertEquals(setOf(1L), PersonalRecords.recordSetIds(ExerciseType.WEIGHT_AND_DISTANCE, listOf(heavy, far)))
    }

    @Test
    fun `weight and time goes by weight and not by time`() {
        val heavy = set(1, 50.0, seconds = 10)
        val long = set(2, 40.0, seconds = 900, date = day.plusDays(1))

        assertEquals(setOf(1L), PersonalRecords.recordSetIds(ExerciseType.WEIGHT_AND_TIME, listOf(heavy, long)))
    }

    @Test
    fun `reps and distance and reps and time go by reps`() {
        val many = set(1, reps = 30, distance = 10.0, seconds = 10)
        val far = set(2, reps = 5, distance = 900.0, seconds = 900, date = day.plusDays(1))

        assertEquals(setOf(1L), PersonalRecords.recordSetIds(ExerciseType.REPS_AND_DISTANCE, listOf(many, far)))
        assertEquals(setOf(1L), PersonalRecords.recordSetIds(ExerciseType.REPS_AND_TIME, listOf(many, far)))
    }

    @Test
    fun `distance and time goes by distance and not by time`() {
        val far = set(1, distance = 900.0, seconds = 10)
        val long = set(2, distance = 100.0, seconds = 900, date = day.plusDays(1))

        assertEquals(setOf(1L), PersonalRecords.recordSetIds(ExerciseType.DISTANCE_AND_TIME, listOf(far, long)))
    }

    @Test
    fun `a set without weight is not a record of a type with weight`() {
        val timeOnly = set(1, 0.0, seconds = 300)

        assertEquals(emptySet<Long>(), PersonalRecords.recordSetIds(ExerciseType.WEIGHT_AND_TIME, listOf(timeOnly)))
    }
}

class EstimatedRecordsTest {
    @Test
    fun `the best estimated 1RM names the set it comes from and derives 1RM to 15RM`() {
        val sets = listOf(set(1, 100.0, 5), set(2, 90.0, 4), set(3, 100.0, 1))

        val estimated = PersonalRecords.estimatedRecords(sets, repCap = 15)!!

        // 100 x 5 = 100 / 0.8888 = 112.51; 90 x 4 = 98.19; 100 x 1 = 100.
        assertEquals(1L, estimated.source.id)
        assertEquals(112.5113, estimated.oneRepMaxKg, 1e-4)
        assertEquals((1..15).toList(), estimated.byReps.map { it.reps })
        assertEquals(estimated.oneRepMaxKg, estimated.byReps.first().weightKg, 0.0)
    }

    @Test
    fun `sets above the rep cap do not count`() {
        val sets = listOf(set(1, 50.0, 12), set(2, 40.0, 3))

        // 50 x 12 = 70.0 but 12 reps are above a cap of 10; 40 x 3 = 42.35.
        assertEquals(1L, PersonalRecords.estimatedRecords(sets, repCap = 15)!!.source.id)
        assertEquals(2L, PersonalRecords.estimatedRecords(sets, repCap = 10)!!.source.id)
        assertNull(PersonalRecords.estimatedRecords(sets, repCap = 2))
    }

    @Test
    fun `a set exactly at the cap counts`() {
        assertEquals(1L, PersonalRecords.estimatedRecords(listOf(set(1, 50.0, 12)), repCap = 12)!!.source.id)
    }

    @Test
    fun `of equal estimates the earliest set is the source`() {
        val sets = listOf(set(2, 100.0, 1, date = day.plusDays(4)), set(1, 100.0, 1))

        assertEquals(1L, PersonalRecords.estimatedRecords(sets, repCap = 15)!!.source.id)
    }

    @Test
    fun `bodyweight sets and no sets give no estimate`() {
        assertNull(PersonalRecords.estimatedRecords(emptyList(), 15))
        assertNull(PersonalRecords.estimatedRecords(listOf(set(1, 0.0, 12)), 15))
    }

    @Test
    fun `every derived line gives the best 1RM back through the forward formula`() {
        val estimated = PersonalRecords.estimatedRecords(listOf(set(1, 90.0, 4)), 15)!!

        for (line in estimated.byReps) {
            assertEquals(estimated.oneRepMaxKg, OneRepMax.estimate(line.weightKg, line.reps)!!, 1e-9)
        }
    }
}

class DateRangeTest {
    private val sets = listOf(set(1, date = day), set(2, date = day.plusDays(5)), set(3, date = day.plusDays(10)))

    @Test
    fun `both ends are included`() {
        assertEquals(listOf(1L, 2L), PersonalRecords.inRange(sets, day, day.plusDays(5)).map { it.id })
    }

    @Test
    fun `an open end leaves that side open`() {
        assertEquals(listOf(2L, 3L), PersonalRecords.inRange(sets, day.plusDays(5), null).map { it.id })
        assertEquals(listOf(1L), PersonalRecords.inRange(sets, null, day.plusDays(4)).map { it.id })
        assertEquals(3, PersonalRecords.inRange(sets, null, null).size)
    }

    @Test
    fun `a range that ends before it starts is empty`() {
        assertEquals(emptyList<WorkoutSet>(), PersonalRecords.inRange(sets, day.plusDays(5), day))
    }
}

/** The calculations against the fixture dataset, whose expected values were worked out by hand. */
class FixtureDatasetRecordsTest {
    private fun shown(
        exercise: Exercise,
        kg: Double,
    ) = UnitConverter.toDisplayWeight(kg, resolved(exercise))

    private fun resolved(exercise: Exercise) = WeightUnitRules.resolve(exercise.weightUnit, UnitSystem.METRIC)

    private fun actual(
        records: List<ActualRecord>,
        exercise: Exercise,
    ) = records.map { ExpectedActual(it.reps, it.set.id, shown(exercise, it.set.weightKg), it.isFaded) }

    @Test
    fun `the trophies of every exercise of the dataset are the hand worked ones`() {
        for (exercise in FixtureDataset.exercises) {
            assertEquals(
                exercise.name,
                FixtureDataset.expectedRecordSetIdsByExercise.getValue(exercise.id),
                PersonalRecords.recordSetIds(exercise.type, FixtureDataset.setsOf(exercise)),
            )
        }
        assertEquals(
            FixtureDataset.expectedRecordSetIds,
            FixtureDataset.exercises
                .flatMap {
                    PersonalRecords.recordSetIds(
                        it.type,
                        FixtureDataset.setsOf(it),
                    )
                }.toSet(),
        )
    }

    @Test
    fun `the bench press actual records and faded ones`() {
        assertEquals(
            FixtureDataset.benchActualRecords,
            actual(PersonalRecords.actualRecords(FixtureDataset.benchSets), FixtureDataset.benchPress),
        )
    }

    @Test
    fun `the squat actual records in pounds`() {
        assertEquals(
            FixtureDataset.squatActualRecords,
            actual(PersonalRecords.actualRecords(FixtureDataset.squatSets), FixtureDataset.squat),
        )
    }

    @Test
    fun `the stored kilograms of the squat are the pound weights typed in`() {
        val pounds = listOf(185.0, 205.0, 225.0, 245.0, 135.0, 255.0)
        val kilograms = FixtureDataset.squatSets.map { it.weightKg }.distinct()
        for (lb in pounds) {
            assertEquals(true, UnitConverter.toStoredKilograms(lb, UnitSystem.IMPERIAL) in kilograms)
        }
    }

    @Test
    fun `the bench press records limited to a date range`() {
        val september =
            PersonalRecords.inRange(
                FixtureDataset.benchSets,
                LocalDate.of(2026, 9, 1),
                LocalDate.of(2026, 9, 30),
            )
        assertEquals(
            FixtureDataset.benchActualRecordsInSeptember,
            actual(PersonalRecords.actualRecords(september), FixtureDataset.benchPress),
        )

        val fromNovember = PersonalRecords.inRange(FixtureDataset.benchSets, LocalDate.of(2026, 11, 1), null)
        assertEquals(
            FixtureDataset.benchActualRecordsFromNovember,
            actual(PersonalRecords.actualRecords(fromNovember), FixtureDataset.benchPress),
        )
    }

    @Test
    fun `the range changes the estimate but never the trophies`() {
        val september =
            PersonalRecords.inRange(
                FixtureDataset.benchSets,
                LocalDate.of(2026, 9, 1),
                LocalDate.of(2026, 9, 30),
            )
        val estimated = PersonalRecords.estimatedRecords(september, 15)!!

        assertEquals(12L, estimated.source.id)
        assertEquals(92.73, shown(FixtureDataset.benchPress, estimated.oneRepMaxKg), 0.0)
        assertEquals(
            FixtureDataset.expectedRecordSetIdsByExercise.getValue(1),
            PersonalRecords.recordSetIds(weightAndReps, FixtureDataset.benchSets),
        )
    }

    @Test
    fun `the bench press estimated records with the default cap`() {
        val estimated = PersonalRecords.estimatedRecords(FixtureDataset.benchSets, 15)!!

        assertEquals(13L, estimated.source.id)
        assertEquals(
            FixtureDataset.benchEstimatedKg,
            estimated.byReps.map { shown(FixtureDataset.benchPress, it.weightKg) },
        )
    }

    @Test
    fun `the rep cap moves the source of the best estimate`() {
        fun best(cap: Int) = PersonalRecords.estimatedRecords(FixtureDataset.benchSets, cap)!!

        assertEquals(8L, best(3).source.id)
        assertEquals(95.3, shown(FixtureDataset.benchPress, best(3).oneRepMaxKg), 0.0)
        assertEquals(7L, best(1).source.id)
        assertEquals(85.0, best(1).oneRepMaxKg, 0.0)
        // 70 x 16 would estimate 107.33 but is above the default cap; a cap of 16 lets it in.
        assertEquals(19L, best(16).source.id)
        assertEquals(107.33, shown(FixtureDataset.benchPress, best(16).oneRepMaxKg), 0.0)
    }

    @Test
    fun `the squat estimated records are calculated in kilograms and shown in pounds`() {
        val estimated = PersonalRecords.estimatedRecords(FixtureDataset.squatSets, 15)!!

        assertEquals(27L, estimated.source.id)
        assertEquals(FixtureDataset.squatEstimatedLb, estimated.byReps.map { shown(FixtureDataset.squat, it.weightKg) })
        assertNotNull(estimated)
    }
}

class TopSetTest {
    @Test
    fun `with weight the heaviest set is the top set and of tied ones the earliest`() {
        val sets = listOf(set(1, 60.0, 8), set(2, 67.5, 5, order = 2), set(3, 67.5, 6, order = 3))

        assertEquals(2L, PersonalRecords.topSet(weightAndReps, sets)?.id)
    }

    @Test
    fun `without weight the most reps, then distance, then time decide`() {
        assertEquals(2L, PersonalRecords.topSet(ExerciseType.REPS, listOf(set(1, reps = 10), set(2, reps = 12)))?.id)
        val runs = listOf(set(1, distance = 500.0), set(2, distance = 900.0))
        assertEquals(2L, PersonalRecords.topSet(ExerciseType.DISTANCE, runs)?.id)
    }

    @Test
    fun `a day without a value above zero has no top set`() {
        assertNull(PersonalRecords.topSet(weightAndReps, listOf(set(1), set(2))))
        assertNull(PersonalRecords.topSet(weightAndReps, emptyList()))
    }
}
