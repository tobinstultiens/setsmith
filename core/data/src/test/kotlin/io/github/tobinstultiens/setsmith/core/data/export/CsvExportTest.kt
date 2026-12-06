package io.github.tobinstultiens.setsmith.core.data.export

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.inMemoryDatabase
import io.github.tobinstultiens.setsmith.core.data.repository.RoomCategoryRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomExerciseRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomMeasurementRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.export.CsvExportWriter
import io.github.tobinstultiens.setsmith.core.domain.export.ExportDateRange
import io.github.tobinstultiens.setsmith.core.domain.export.ExportKind
import io.github.tobinstultiens.setsmith.core.domain.export.ExportResult
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.Exercise
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWeightUnit
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementEntry
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseUpdate
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.time.LocalDate
import java.time.LocalDateTime

/** Exports real data from an in-memory database and reads the files back with an independent RFC 4180 reader. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class CsvExportTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var database: SetsmithDatabase
    private lateinit var workouts: RoomWorkoutRepository
    private val settings = FakeSettingsRepository()
    private lateinit var documents: PlainFileDocuments
    private lateinit var repository: FileCsvExportRepository

    @Before
    fun setUp() {
        database = inMemoryDatabase(seeded = true)
        workouts = RoomWorkoutRepository(database.workoutSetDao(), database.workoutCommentDao(), dispatcher)
        val exercises = RoomExerciseRepository(database.exerciseDao(), dispatcher)
        val categories = RoomCategoryRepository(database.categoryDao(), dispatcher)
        val measurements =
            RoomMeasurementRepository(database.measurementDao(), database.measurementEntryDao(), dispatcher)
        documents = PlainFileDocuments(folder.newFolder("docs"))
        repository =
            FileCsvExportRepository(
                CsvExportWriter(workouts, exercises, categories, measurements, settings),
                documents,
                File(folder.root, "share"),
                dispatcher,
            )
    }

    @After
    fun tearDown() {
        database.close()
    }

    private val day1 = LocalDate.of(2026, 12, 1)
    private val day2 = LocalDate.of(2026, 12, 2)

    private suspend fun seedWorkouts() {
        val category = RoomCategoryRepository(database.categoryDao(), dispatcher).observeCategories().first().first()
        val exercises = RoomExerciseRepository(database.exerciseDao(), dispatcher)
        val ids =
            ExerciseType.entries.associateWith { type ->
                exercises.addExercise(
                    Exercise(name = "Test ${type.name}, \"x\"", categoryId = category.id, type = type),
                )
            }
        for (type in ExerciseType.entries) {
            workouts.addSet(
                WorkoutSet(
                    exerciseId = ids.getValue(type),
                    date = day2,
                    weightKg = if (type.hasWeight) 102.5 else 0.0,
                    reps = if (type.hasReps) 5 else 0,
                    distanceMetres = if (type.hasDistance) 8046.72 else 0.0,
                    distanceUnit = if (type.hasDistance) DistanceUnit.MILES else DistanceUnit.METRES,
                    durationSeconds = if (type.hasTime) 3725 else 0,
                    comment = "line one\nline \"two\", with comma",
                ),
            )
        }
        // An earlier day logged afterwards: date order, not insertion order, decides.
        workouts.addSet(
            WorkoutSet(
                exerciseId = ids.getValue(ExerciseType.WEIGHT_AND_REPS),
                date = day1,
                weightKg = 60.0,
                reps = 10,
            ),
        )
    }

    private suspend fun seedBody() {
        val measurements =
            RoomMeasurementRepository(database.measurementDao(), database.measurementEntryDao(), dispatcher)
        val weight = measurements.observeMeasurements().first().first()
        measurements.saveEntry(
            MeasurementEntry(measurementId = weight.id, dateTime = LocalDateTime.of(2026, 12, 2, 7, 5), value = 82.4),
        )
        measurements.saveEntry(
            MeasurementEntry(
                measurementId = weight.id,
                dateTime = LocalDateTime.of(2026, 12, 1, 7, 5),
                value = 82.0,
                comment = "=bad",
            ),
        )
    }

    private suspend fun exportAll(name: String): String =
        (repository.exportTo(ExportKind.WORKOUTS, ExportDateRange.All, documents.newUri(name)) as ExportResult.Done).uri

    private fun parsed(uri: String): List<List<String>> = Rfc4180.parse(File(uri).readBytes())

    @Test
    fun `workouts of every type are exported and read back`() =
        runTest(dispatcher) {
            seedWorkouts()
            val result = repository.exportTo(ExportKind.WORKOUTS, ExportDateRange.All, documents.newUri("w.csv"))
            result as ExportResult.Done
            assertEquals(11, result.rows)
            val bytes = File(result.uri).readBytes()
            // UTF-8 without a byte order mark; CRLF line ends.
            assertFalse(bytes.size >= 3 && bytes[0] == 0xEF.toByte())
            assertTrue(String(bytes, Charsets.UTF_8).endsWith("\r\n"))
            val table = Rfc4180.parse(bytes)
            assertEquals(
                listOf(
                    "Date",
                    "Exercise",
                    "Category",
                    "Weight",
                    "Weight Unit",
                    "Reps",
                    "Distance",
                    "Distance Unit",
                    "Time",
                    "Set Type",
                    "Comment",
                    // Added by EFF-01; empty for these sets, which have no effort and are no drops.
                    "Effort",
                    "Drop Of Set",
                ),
                table[0],
            )
            assertEquals(12, table.size)
            assertTrue(table.all { it.size == 13 })
            assertTrue(table.drop(1).all { it[11] == "" && it[12] == "" })
            // Earliest day first although it was logged last.
            assertEquals("2026-12-01", table[1][0])
            // A set without a comment is an empty cell.
            assertEquals("", table[1][10])
            assertEquals(
                listOf("2026-12-01", "Test WEIGHT_AND_REPS, \"x\"", "60", "kg", "10"),
                table[1].let {
                    listOf(it[0], it[1], it[3], it[4], it[5])
                },
            )
            // Workout order on day two follows the order the exercises were logged: the type order above.
            assertEquals(ExerciseType.entries.map { "Test ${it.name}, \"x\"" }, table.drop(2).map { it[1] })
            val byName = table.drop(2).associateBy { it[1] }
            val weightAndDistance = byName.getValue("Test WEIGHT_AND_DISTANCE, \"x\"")
            assertEquals(listOf("102.5", "kg", "", "5", "mi", ""), weightAndDistance.subList(3, 9))
            val distanceAndTime = byName.getValue("Test DISTANCE_AND_TIME, \"x\"")
            assertEquals(listOf("", "", "", "5", "mi", "1:02:05"), distanceAndTime.subList(3, 9))
            assertEquals("Normal", distanceAndTime[9])
            assertEquals("line one\nline \"two\", with comma", distanceAndTime[10])
        }

    @Test
    fun `imperial weights and a date range`() =
        runTest(dispatcher) {
            seedWorkouts()
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            val result =
                repository.exportTo(
                    ExportKind.WORKOUTS,
                    ExportDateRange(day1, day1),
                    documents.newUri("w.csv"),
                ) as ExportResult.Done
            val table = parsed(result.uri)
            assertEquals(2, table.size)
            assertEquals(
                listOf("2026-12-01", "132.28", "lb", "10"),
                table[1].let { listOf(it[0], it[3], it[4], it[5]) },
            )
        }

    @Test
    fun `weights follow each exercise's own unit, and changed or deleted exercises export as they are now`() =
        runTest(dispatcher) {
            val categories = RoomCategoryRepository(database.categoryDao(), dispatcher)
            val exercises = RoomExerciseRepository(database.exerciseDao(), dispatcher)
            val (chest, legs) = categories.observeCategories().first().let { all -> all.first() to all.last() }

            suspend fun add(
                name: String,
                unit: ExerciseWeightUnit,
            ): Exercise {
                val id =
                    exercises.addExercise(
                        Exercise(
                            name = name,
                            categoryId = chest.id,
                            type = ExerciseType.WEIGHT_AND_REPS,
                            weightUnit = unit,
                        ),
                    )
                workouts.addSet(WorkoutSet(exerciseId = id, date = day2, weightKg = 100.0, reps = 5))
                return exercises.getExercise(id)!!
            }
            add("Pounds Press", ExerciseWeightUnit.POUNDS)
            add("Kilo Press", ExerciseWeightUnit.KILOGRAMS)
            val following = add("Default Press", ExerciseWeightUnit.APP_DEFAULT)
            val doomed = add("Gone Press", ExerciseWeightUnit.APP_DEFAULT)
            // Renamed, moved and given notes; the other one deleted with its set.
            exercises.updateExercise(
                ExerciseUpdate(
                    following.copy(name = "Renamed Press", categoryId = legs.id, notes = "secret"),
                    following,
                ),
            )
            exercises.deleteExercise(doomed.id, exercises.getExerciseContents(doomed.id)!!)

            fun rows(table: List<List<String>>) = table.drop(1).associate { it[1] to listOf(it[2], it[3], it[4]) }
            settings.setUnitSystem(UnitSystem.METRIC)
            val metric = rows(parsed(exportAll("m.csv")))
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            val imperial = rows(parsed(exportAll("i.csv")))

            assertEquals(
                mapOf(
                    "Pounds Press" to listOf(chest.name, "220.46", "lb"),
                    "Kilo Press" to listOf(chest.name, "100", "kg"),
                    "Renamed Press" to listOf(legs.name, "100", "kg"),
                ),
                metric,
            )
            assertEquals(
                mapOf(
                    "Pounds Press" to listOf(chest.name, "220.46", "lb"),
                    "Kilo Press" to listOf(chest.name, "100", "kg"),
                    "Renamed Press" to listOf(legs.name, "220.46", "lb"),
                ),
                imperial,
            )
        }

    @Test
    fun `an empty export is a file with the header only`() =
        runTest(dispatcher) {
            seedWorkouts()
            val outside = ExportDateRange(LocalDate.of(2030, 1, 1), null)
            val result =
                repository.exportTo(
                    ExportKind.WORKOUTS,
                    outside,
                    documents.newUri("e.csv"),
                ) as ExportResult.Done
            assertEquals(0, result.rows)
            assertEquals(1, parsed(result.uri).size)
            val body = repository.exportTo(ExportKind.BODY, outside, documents.newUri("b.csv")) as ExportResult.Done
            assertEquals(listOf(listOf("Date", "Time", "Measurement", "Value", "Unit", "Comment")), parsed(body.uri))
        }

    @Test
    fun `body entries are exported in the shown unit`() =
        runTest(dispatcher) {
            seedBody()
            val result =
                repository.exportTo(
                    ExportKind.BODY,
                    ExportDateRange.All,
                    documents.newUri("b.csv"),
                ) as ExportResult.Done
            assertEquals(
                listOf(
                    listOf("2026-12-01", "07:05", "Body Weight", "82", "kg", "'=bad"),
                    listOf("2026-12-02", "07:05", "Body Weight", "82.4", "kg", ""),
                ),
                parsed(result.uri).drop(1),
            )
            settings.setUnitSystem(UnitSystem.IMPERIAL)
            val imperial =
                repository.exportTo(
                    ExportKind.BODY,
                    ExportDateRange.All,
                    documents.newUri("b2.csv"),
                ) as ExportResult.Done
            assertEquals(listOf("181.66", "lb"), parsed(imperial.uri)[2].subList(3, 5))
        }

    @Test
    fun `a failed write is reported and the document is taken back`() =
        runTest(dispatcher) {
            seedWorkouts()
            documents.failWriting = true
            val uri = documents.newUri("w.csv")
            assertEquals(ExportResult.Failed, repository.exportTo(ExportKind.WORKOUTS, ExportDateRange.All, uri))
            assertFalse(File(uri).exists())
        }

    @Test
    fun `sharing writes the complete file to the share folder and a failure leaves nothing`() =
        runTest(dispatcher) {
            seedBody()
            val done =
                repository.exportForSharing(
                    ExportKind.BODY,
                    ExportDateRange.All,
                    "setsmith_body_2026-12-02.csv",
                ) as ExportResult.Done
            assertEquals(2, done.rows)
            val shared = File(folder.root, "share/setsmith_body_2026-12-02.csv")
            assertTrue(shared.exists())
            assertEquals("share:" + shared.path, done.uri)
            assertEquals(listOf("setsmith_body_2026-12-02.csv"), File(folder.root, "share").list()!!.toList())

            documents.failWriting = true
            assertEquals(
                ExportResult.Failed,
                repository.exportForSharing(ExportKind.BODY, ExportDateRange.All, "setsmith_body_2026-12-03.csv"),
            )
            assertEquals(emptyList<String>(), File(folder.root, "share").list()!!.toList())
        }
}

/** Documents that are plain files; [failWriting] makes the stream break halfway, like a full disk. */
private class PlainFileDocuments(
    private val directory: File,
) : ExportDocuments {
    var failWriting = false

    fun newUri(name: String): String = File(directory, name).path

    override fun openOutput(uri: String): OutputStream {
        val file = File(uri)
        val stream = file.outputStream()
        return if (failWriting) FailingStream(stream) else stream
    }

    override fun openFile(file: File): OutputStream =
        file.outputStream().let { if (failWriting) FailingStream(it) else it }

    override fun delete(uri: String) {
        File(uri).delete()
    }

    override fun shareableUri(file: File): String = "share:" + file.path
}

private class FailingStream(
    private val inner: OutputStream,
) : OutputStream() {
    override fun write(b: Int) = throw IOException("disk full")

    override fun write(
        b: ByteArray,
        off: Int,
        len: Int,
    ) {
        inner.write(b, off, minOf(len, 4))
        throw IOException("disk full")
    }

    override fun close() = inner.close()
}

/**
 * A minimal RFC 4180 reader, written independently of the exporter: records end at CRLF, a quoted field may hold
 * commas, line breaks and doubled quotes.
 */
internal object Rfc4180 {
    fun parse(bytes: ByteArray): List<List<String>> {
        val text = String(bytes, Charsets.UTF_8)
        val records = mutableListOf<List<String>>()
        var fields = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                inQuotes && c == '"' && text.getOrNull(i + 1) == '"' -> {
                    field.append('"')
                    i++
                }

                inQuotes && c == '"' -> {
                    inQuotes = false
                }

                inQuotes -> {
                    field.append(c)
                }

                c == '"' -> {
                    inQuotes = true
                }

                c == ',' -> {
                    fields += field.toString()
                    field.clear()
                }

                c == '\r' && text.getOrNull(i + 1) == '\n' -> {
                    fields += field.toString()
                    field.clear()
                    records += fields
                    fields = mutableListOf()
                    i++
                }

                else -> {
                    field.append(c)
                }
            }
            i++
        }
        check(!inQuotes) { "unterminated quote" }
        check(field.isEmpty() && fields.isEmpty()) { "the last record has no line end" }
        return records
    }
}
