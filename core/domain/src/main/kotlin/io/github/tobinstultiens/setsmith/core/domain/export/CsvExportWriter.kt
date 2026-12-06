package io.github.tobinstultiens.setsmith.core.domain.export

import io.github.tobinstultiens.setsmith.core.domain.calc.DropChains
import io.github.tobinstultiens.setsmith.core.domain.calc.PlannedSets
import io.github.tobinstultiens.setsmith.core.domain.model.Measurement
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.repository.CategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.MeasurementRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Writes the two export files to an [Appendable] one record at a time, so a file is never held in memory as one
 * string. Workouts are read one day at a time. Each function returns the number of rows below the header; the
 * header is written even when that number is zero.
 */
class CsvExportWriter
    @Inject
    constructor(
        private val workouts: WorkoutRepository,
        private val exercises: ExerciseRepository,
        private val categories: CategoryRepository,
        private val measurements: MeasurementRepository,
        private val settings: SettingsRepository,
    ) {
        /**
         * One row per set logged in [range], by date, then in the order of the day's workout (the exercises in the
         * day's order, `WorkoutOrder`, then the sets of each by their order). Planned sets are not exported (EFF-01): they
         * count nowhere. A drop names the set it follows ("Drop Of Set", `DropChains.numbered`).
         */
        suspend fun writeWorkouts(
            range: ExportDateRange,
            out: Appendable,
        ): Int {
            Csv.writeRecord(out, WorkoutLayout.header)
            if (!range.isValid) return 0
            val system = settings.unitSystem.first()
            val exercisesById = exercises.observeExercises().first().associateBy { it.id }
            val categoryNames = categories.observeCategories().first().associate { it.id to it.name }
            var rows = 0
            for (date in workouts.getWorkoutDates().filter { it in range }.sorted()) {
                val day = PlannedSets.done(workouts.observeSetsOn(date).first())
                val dropOf =
                    day
                        .groupBy { it.exerciseId }
                        .values
                        .flatMap(DropChains::numbered)
                        .filter { it.set.isDrop }
                        .associate { it.set.id to it.number }
                for (set in day) {
                    val exercise = exercisesById[set.exerciseId] ?: continue
                    val category = categoryNames[exercise.categoryId].orEmpty()
                    Csv.writeRecord(out, WorkoutLayout.row(set, exercise, category, system, dropOf[set.id]))
                    rows++
                }
            }
            return rows
        }

        /**
         * One row per body tracker entry on a day in [range], by date and time, then by the order of the
         * measurements in the body tracker, then by the order the entries were added.
         */
        suspend fun writeBody(
            range: ExportDateRange,
            out: Appendable,
        ): Int {
            Csv.writeRecord(out, BodyLayout.header)
            if (!range.isValid) return 0
            val system = settings.unitSystem.first()
            val all = measurements.observeMeasurements().first()
            val rows =
                all
                    .flatMap { measurement ->
                        measurements.observeEntries(measurement.id).first().map { measurement to it }
                    }.filter { (_, entry) -> entry.dateTime.toLocalDate() in range }
                    .sortedWith(
                        compareBy<Pair<Measurement, MeasurementEntry>>(
                            { it.second.dateTime },
                            { it.first.position },
                            { it.first.id },
                            { it.second.id },
                        ),
                    )
            rows.forEach { (measurement, entry) -> Csv.writeRecord(out, BodyLayout.row(entry, measurement, system)) }
            return rows.size
        }
    }
