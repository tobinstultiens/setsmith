package io.github.tobinstultiens.setsmith.shared

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.tobinstultiens.setsmith.core.domain.calc.WorkoutSharing
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutShareOptions
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.util.Locale

/**
 * The exact text of "Share workout" (LOG-08) with the app's English words: what [WorkoutSharing] puts in, laid out by
 * [WorkoutShareText]. Weights in kilograms and in pounds, a distance-and-time exercise, a day with and without
 * comments, every combination of the two options, and every exercise type.
 */
@RunWith(RobolectricTestRunner::class)
class WorkoutShareTextTest {
    private val resources = ApplicationProvider.getApplicationContext<Context>().resources
    private val day = LocalDate.of(2026, 12, 2)
    private val bench = Exercise(id = 1, name = "Bench Press", categoryId = 1, type = ExerciseType.WEIGHT_AND_REPS)
    private val squat =
        Exercise(
            id = 2,
            name = "Squat",
            categoryId = 2,
            type = ExerciseType.WEIGHT_AND_REPS,
            weightUnit = ExerciseWeightUnit.POUNDS,
        )
    private val run = Exercise(id = 3, name = "Run", categoryId = 3, type = ExerciseType.DISTANCE_AND_TIME)

    /** Bench 80 kg x 8 (commented) and 82.5 kg x 6, then a squat logged in pounds (225 lb x 5), then a 5 km run. */
    private fun sets(withComments: Boolean): List<WorkoutSet> {
        fun comment(text: String) = if (withComments) text else ""
        return listOf(
            WorkoutSet(
                id = 1,
                exerciseId = 1,
                date = day,
                order = 1,
                weightKg = 80.0,
                reps = 8,
                comment = comment("Paused"),
            ),
            WorkoutSet(id = 2, exerciseId = 1, date = day, order = 2, weightKg = 82.5, reps = 6),
            WorkoutSet(
                id = 3,
                exerciseId = 2,
                date = day,
                order = 1,
                weightKg = 102.0583,
                reps = 5,
                exercisePosition = 1,
            ),
            WorkoutSet(
                id = 4,
                exerciseId = 3,
                date = day,
                order = 1,
                distanceMetres = 5000.0,
                distanceUnit = DistanceUnit.KILOMETRES,
                durationSeconds = 1500,
                comment = comment("Easy\nfelt good"),
                exercisePosition = 2,
            ),
        )
    }

    private fun text(
        options: WorkoutShareOptions,
        withComments: Boolean = true,
        appSystem: UnitSystem = UnitSystem.METRIC,
    ): String =
        WorkoutShareText(workoutShareLabels(resources), Locale.US).format(
            WorkoutSharing.content(
                date = day,
                sets = sets(withComments),
                exercises = listOf(bench, squat, run),
                workoutComment = if (withComments) "Short on time" else null,
                appSystem = appSystem,
                options = options,
            ),
        )

    @Test
    fun `neither option, with set and workout comments`() {
        assertEquals(
            """
            Wednesday, December 2, 2026
            Short on time

            Bench Press
            1. 80 kg × 8
               Paused
            2. 82.5 kg × 6

            Squat
            1. 225 lb × 5

            Run
            1. 5 km · 25:00
               Easy
               felt good
            """.trimIndent(),
            text(WorkoutShareOptions(includeVolume = false, includeSetCounts = false)),
        )
    }

    @Test
    fun `a drop is on its own line under its set, marked, without a number, its comment indented once more (EFF-03)`() {
        fun drop(
            id: Long,
            order: Int,
            kg: Double,
            comment: String = "",
        ) = WorkoutSet(
            id = id,
            exerciseId = 1,
            date = day,
            order = order,
            weightKg = kg,
            reps = 10,
            setType = SetType.DROP,
            parentSetId = 1,
            comment = comment,
        )
        val chain =
            listOf(
                WorkoutSet(
                    id = 1,
                    exerciseId = 1,
                    date = day,
                    order = 1,
                    weightKg = 60.0,
                    reps = 8,
                    effort = Effort.of(9),
                ),
                drop(2, 2, 42.5, comment = "Burned"),
                drop(3, 3, 30.0),
                WorkoutSet(id = 4, exerciseId = 1, date = day, order = 4, weightKg = 60.0, reps = 7),
            )
        val text =
            WorkoutShareText(workoutShareLabels(resources), Locale.US).format(
                WorkoutSharing.content(
                    date = day,
                    sets = chain,
                    exercises = listOf(bench),
                    workoutComment = null,
                    appSystem = UnitSystem.METRIC,
                    options = WorkoutShareOptions(includeVolume = false, includeSetCounts = true),
                ),
            )
        assertEquals(
            """
            Wednesday, December 2, 2026

            Bench Press
            1. 60 kg × 8 @9
               ↳ drop 42.5 kg × 10
                  Burned
               ↳ drop 30 kg × 10
            2. 60 kg × 7
            2 sets

            Total: 2 sets
            """.trimIndent(),
            text,
        )
    }

    @Test
    fun `a set's effort follows its values, before its comment, and is left out with Track effort off (EFF-02)`() {
        val efforts = mapOf(1L to Effort.of(8), 4L to Effort.of(10))
        val withEffort = sets(withComments = true).map { it.copy(effort = efforts[it.id]) }

        fun share(includeEffort: Boolean) =
            WorkoutShareText(workoutShareLabels(resources), Locale.US).format(
                WorkoutSharing.content(
                    date = day,
                    sets = withEffort,
                    exercises = listOf(bench, run),
                    workoutComment = null,
                    appSystem = UnitSystem.METRIC,
                    options = WorkoutShareOptions(),
                    includeEffort = includeEffort,
                ),
            )

        assertEquals(
            """
            Wednesday, December 2, 2026

            Bench Press
            1. 80 kg × 8 @8
               Paused
            2. 82.5 kg × 6

            Run
            1. 5 km · 25:00 @10
               Easy
               felt good
            """.trimIndent(),
            share(includeEffort = true),
        )
        assertEquals(
            """
            Wednesday, December 2, 2026

            Bench Press
            1. 80 kg × 8
               Paused
            2. 82.5 kg × 6

            Run
            1. 5 km · 25:00
               Easy
               felt good
            """.trimIndent(),
            share(includeEffort = false),
        )
    }

    @Test
    fun `a day without comments`() {
        assertEquals(
            """
            Wednesday, December 2, 2026

            Bench Press
            1. 80 kg × 8
            2. 82.5 kg × 6

            Squat
            1. 225 lb × 5

            Run
            1. 5 km · 25:00
            """.trimIndent(),
            text(WorkoutShareOptions(), withComments = false),
        )
    }

    @Test
    fun `set counts only`() {
        assertEquals(
            """
            Wednesday, December 2, 2026
            Short on time

            Bench Press
            1. 80 kg × 8
               Paused
            2. 82.5 kg × 6
            2 sets

            Squat
            1. 225 lb × 5
            1 set

            Run
            1. 5 km · 25:00
               Easy
               felt good
            1 set

            Total: 4 sets
            """.trimIndent(),
            text(WorkoutShareOptions(includeVolume = false, includeSetCounts = true)),
        )
    }

    @Test
    fun `volume only, per exercise in its own unit and for the day in the app's`() {
        // Bench: 80 x 8 + 82.5 x 6 = 1135 kg. Squat: 102.0583 kg x 5 = 510.2915 kg = 1125 lb. Day: 1645.29 kg.
        assertEquals(
            """
            Wednesday, December 2, 2026
            Short on time

            Bench Press
            1. 80 kg × 8
               Paused
            2. 82.5 kg × 6
            Volume: 1135 kg

            Squat
            1. 225 lb × 5
            Volume: 1125 lb

            Run
            1. 5 km · 25:00
               Easy
               felt good

            Total volume: 1645.29 kg
            """.trimIndent(),
            text(WorkoutShareOptions(includeVolume = true, includeSetCounts = false)),
        )
    }

    @Test
    fun `both options`() {
        assertEquals(
            """
            Wednesday, December 2, 2026
            Short on time

            Bench Press
            1. 80 kg × 8
               Paused
            2. 82.5 kg × 6
            2 sets
            Volume: 1135 kg

            Squat
            1. 225 lb × 5
            1 set
            Volume: 1125 lb

            Run
            1. 5 km · 25:00
               Easy
               felt good
            1 set

            Total: 4 sets
            Total volume: 1645.29 kg
            """.trimIndent(),
            text(WorkoutShareOptions(includeVolume = true, includeSetCounts = true)),
        )
    }

    @Test
    fun `with the app in pounds, exercises that follow the app and the day's volume are in pounds`() {
        // Bench: 1135 kg converted once is 2502.2467 lb, not the sum of the rounded 176.37 and 181.88.
        // Day: 1645.2915 kg = 3627.25 lb.
        assertEquals(
            """
            Wednesday, December 2, 2026

            Bench Press
            1. 176.37 lb × 8
            2. 181.88 lb × 6
            2 sets
            Volume: 2502.25 lb

            Squat
            1. 225 lb × 5
            1 set
            Volume: 1125 lb

            Run
            1. 5 km · 25:00
            1 set

            Total: 4 sets
            Total volume: 3627.25 lb
            """.trimIndent(),
            text(WorkoutShareOptions(includeVolume = true, includeSetCounts = true), false, UnitSystem.IMPERIAL),
        )
    }

    /** One set of every exercise type: 20.125 kg, 10 reps, 1 mile and 1:02:05, each exercise named after its type. */
    private fun everyType(): String {
        val types = ExerciseType.entries
        val exercises =
            types.mapIndexed { index, type ->
                Exercise(id = index + 1L, name = type.name, categoryId = 1, type = type)
            }
        val sets =
            types.mapIndexed { index, _ ->
                WorkoutSet(
                    id = index + 1L,
                    exerciseId = index + 1L,
                    date = day,
                    order = 1,
                    weightKg = 20.125,
                    reps = 10,
                    distanceMetres = 1609.344,
                    distanceUnit = DistanceUnit.MILES,
                    durationSeconds = 3725,
                    exercisePosition = index,
                )
            }
        val share =
            WorkoutSharing.content(
                date = day,
                sets = sets,
                exercises = exercises,
                workoutComment = null,
                appSystem = UnitSystem.METRIC,
                options = WorkoutShareOptions(),
            )
        return WorkoutShareText(workoutShareLabels(resources), Locale.US).format(share)
    }

    @Test
    fun `every exercise type in the units the screens show`() {
        assertEquals(
            """
            Wednesday, December 2, 2026

            WEIGHT_AND_REPS
            1. 20.13 kg × 10

            DISTANCE_AND_TIME
            1. 1 mi · 1:02:05

            WEIGHT_AND_DISTANCE
            1. 20.13 kg × 1 mi

            WEIGHT_AND_TIME
            1. 20.13 kg × 1:02:05

            REPS_AND_DISTANCE
            1. 10 × 1 mi

            REPS_AND_TIME
            1. 10 × 1:02:05

            WEIGHT
            1. 20.13 kg

            REPS
            1. 10 reps

            DISTANCE
            1. 1 mi

            TIME
            1. 1:02:05
            """.trimIndent(),
            everyType(),
        )
    }
}
