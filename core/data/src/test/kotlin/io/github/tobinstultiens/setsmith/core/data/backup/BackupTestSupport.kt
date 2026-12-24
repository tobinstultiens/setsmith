package io.github.tobinstultiens.setsmith.core.data.backup

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room3.Room
import androidx.room3.useReaderConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.applySetsmithConfiguration
import io.github.tobinstultiens.setsmith.core.data.db.category
import io.github.tobinstultiens.setsmith.core.data.db.context
import io.github.tobinstultiens.setsmith.core.data.db.dao.toDomainOrNull
import io.github.tobinstultiens.setsmith.core.data.db.day
import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutCommentEntity
import io.github.tobinstultiens.setsmith.core.data.db.entry
import io.github.tobinstultiens.setsmith.core.data.db.exercise
import io.github.tobinstultiens.setsmith.core.data.db.fileDatabase
import io.github.tobinstultiens.setsmith.core.data.db.measurement
import io.github.tobinstultiens.setsmith.core.data.db.morning
import io.github.tobinstultiens.setsmith.core.data.db.routine
import io.github.tobinstultiens.setsmith.core.data.db.set
import io.github.tobinstultiens.setsmith.core.data.repository.toEntity
import io.github.tobinstultiens.setsmith.core.data.settings.DataStoreSettingsRepository
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.calc.DefaultPlates
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentChoice
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentFilter
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.core.domain.calc.PersonalRecords
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.DropSteps
import io.github.tobinstultiens.setsmith.core.domain.model.Effort
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.Goal
import io.github.tobinstultiens.setsmith.core.domain.model.PlanWriteResult
import io.github.tobinstultiens.setsmith.core.domain.model.PlannedDrops
import io.github.tobinstultiens.setsmith.core.domain.model.Plate
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetPlan
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetSettings
import io.github.tobinstultiens.setsmith.core.domain.model.SupersetWriteResult
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.TimerStart
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTimeWrite
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import io.github.tobinstultiens.setsmith.core.domain.settings.CalendarDisplayOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.CalendarView
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import io.github.tobinstultiens.setsmith.core.domain.settings.FakeDeviceWeekStart
import io.github.tobinstultiens.setsmith.core.domain.settings.GraphOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.HomeDisplayOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.RestTimerOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.RoundingStep
import io.github.tobinstultiens.setsmith.core.domain.settings.SetsShown
import io.github.tobinstultiens.setsmith.core.domain.settings.ThemeMode
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.domain.settings.WeekStart
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutShareOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.WorkoutTimerOptions
import io.github.tobinstultiens.setsmith.core.domain.time.fixedClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneOffset
import java.util.Properties
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/** Documents are plain files; the "URI" is the absolute path. */
internal open class FileDocuments : BackupDocuments {
    override fun openInput(uri: String): InputStream = FileInputStream(uri)

    override fun openOutput(uri: String): OutputStream = FileOutputStream(uri)

    override fun shareableUri(file: File): String = file.absolutePath
}

/**
 * One run of the app process: it installs a committed restore first, exactly like the Hilt providers,
 * then opens the database and the settings at their real places. [stop] ends the "process"; the next
 * [TestApp] is the app started again.
 */
internal class TestApp(
    documents: BackupDocuments = FileDocuments(),
    mover: FileMover = FileMover.Atomic,
) {
    val locations = BackupLocations.of(context)
    val installOutcome = RestoreInstaller(locations, mover).installPendingRestore()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val database = fileDatabase(SetsmithDatabase.FILE_NAME)
    val dataStore = PreferenceDataStoreFactory.create(scope = scope) { locations.settingsFile }
    val settings = DataStoreSettingsRepository(dataStore, FakeDeviceWeekStart())
    val backups =
        FileBackupRepository(
            database = database,
            settings = dataStore,
            locations = locations,
            documents = documents,
            stager =
                RestoreStager(
                    locations = locations,
                    documents = documents,
                    driver = AndroidSQLiteDriver(),
                    openDatabase = { file ->
                        Room
                            .databaseBuilder(context, SetsmithDatabase::class.java, file.absolutePath)
                            .applySetsmithConfiguration(AndroidSQLiteDriver())
                            .build()
                    },
                    ioDispatcher = Dispatchers.IO,
                ),
            manifests = ManifestFactory(appVersion = "0.1.0-test", clock = fixedClock("2026-12-02T09:30:00Z")),
            ioDispatcher = Dispatchers.IO,
        )

    suspend fun stop() {
        database.close()
        scope.coroutineContext.job.cancelAndJoin()
    }

    /** Every row of every table, and every stored setting: what "identical data" is compared on. */
    suspend fun snapshot(): DataSnapshot =
        DataSnapshot(
            tables = database.useReaderConnection { connection -> dumpTables(connection) },
            settings =
                dataStore.data
                    .first()
                    .asMap()
                    .mapKeys { it.key.name },
        )

    /** Thirty days of [stretch] and the first starter exercise, a run in miles, and a day reordered by hand. */
    private suspend fun populateWorkouts(stretch: Long) {
        for (offset in 0L until 30L) {
            database.workoutSetDao().insertAtEnd(set(stretch, date = day.plusDays(offset), weightKg = 40.0 + offset))
            database.workoutSetDao().insertAtEnd(set(1, date = day.plusDays(offset), weightKg = 82.5, reps = 5))
        }
        // A run entered in miles: distance, its unit and a duration must survive a backup too.
        database.workoutSetDao().insertAtEnd(
            set(stretch, date = day, weightKg = 0.0, reps = 0)
                .copy(distanceMetres = 8046.72, distanceUnit = "mi", durationSeconds = 3723),
        )
        reorderFirstDay(stretch)
        groupSecondDay(stretch)
        timeTwoDays()
        logChains()
    }

    /**
     * Effort, drops and planned sets (EFF-01, schema version 16): on the third day the starter exercise has a set with
     * an effort and a routine's plan, a drop made with a percentage and one typed, and a planned set with a planned drop.
     */
    private suspend fun logChains() {
        val sets = database.workoutSetDao()
        val date = day.plusDays(2)
        sets.insertWithDrops(
            set(1, date, weightKg = 90.0, reps = 6).copy(effort = 9, planRepsMin = 6, planRepsMax = 8, planEffort = 8),
            listOf(
                set(1, date, weightKg = 62.5, reps = 8).copy(dropPercent = 70),
                set(1, date, weightKg = 40.0, reps = 10),
            ),
        )
        sets.insertWithDrops(
            set(1, date, weightKg = 92.5, reps = 6).copy(isPlanned = true, planRepsMin = 6, planRepsMax = 8),
            listOf(set(1, date, weightKg = 65.0, reps = 6).copy(dropPercent = 70)),
        )
    }

    /**
     * Workout times (LOG-10, schema version 9): the third day's workout ran past midnight and was stopped one time
     * zone further east, to the millisecond; the last day's timer is still running.
     */
    private suspend fun timeTwoDays() {
        val times = database.workoutTimeDao()
        check(times.saveIfSeen(finishedWorkoutTime.toEntity(), seen = null) == WorkoutTimeWrite.DONE)
        check(times.start(runningWorkoutTime.toEntity(), stopRunning = false) == TimerStart.STARTED)
    }

    /**
     * Supersets (LOG-11, schema version 8): on the second day the starter exercise and the stretch are a superset
     * with its own name, colour and the jump option off.
     */
    private suspend fun groupSecondDay(stretch: Long) {
        val result =
            database.supersetDao().create(
                day.plusDays(1),
                listOf(1, stretch),
                SupersetSettings(
                    "Warm-up pair",
                    CategoryRules.palette[3],
                    jumpBetweenExercises = false,
                    restAfterFullRound = true,
                ),
            )
        check(result is SupersetWriteResult.Done) { "the populated database should have a superset" }
    }

    /**
     * Workout order (LOG-07, schema version 6): on the first day the exercises and the sets of [stretch] were
     * reordered by hand, so the starter exercise comes first although the stretch was logged first.
     */
    private suspend fun reorderFirstDay(stretch: Long) {
        val sets = database.workoutSetDao()
        sets.reorderExercises(day, listOf(1, stretch))
        sets.reorderSets(day, stretch, sets.getByDateAndExercise(day, stretch).map { it.id }.reversed())
    }

    /**
     * Exercise management (schema version 4): a starter exercise renamed, with notes and pounds; its permanent
     * extras (schema version 7, EXR-03): a link, its own increment, a rest time, a default graph and a star; and other
     * equipment than the library gives it (schema version 18, EQP-01).
     */
    private suspend fun changeStarterExercise() {
        val existing = database.exerciseDao().getById(1)!!
        database.exerciseDao().update(
            existing.copy(
                name = "Renamed starter exercise",
                notes = "Slow negatives\nno belt",
                weightUnit = "lb",
                link = "https://example.com/watch?v=bench&t=42",
                weightIncrementKg = 1.134,
                restSeconds = 150,
                defaultGraph = "estimated_1rm",
                isFavourite = true,
                equipment = "dumbbell,cable",
            ),
        )
    }

    /** Adds workouts and comments, changes the starter data and stores a value for every setting. */
    suspend fun populate() {
        val mobility = database.categoryDao().insertAtEnd(category("Mobility"))
        val stretch = database.exerciseDao().insert(exercise(mobility, "Couch Stretch"))
        changeStarterExercise()
        database.categoryDao().deleteById(2)
        // Category management (schema version 3): a hand-made order of the categories.
        database.categoryDao().reorder(
            database
                .categoryDao()
                .observeAll()
                .first()
                .map { it.id }
                .reversed(),
        )
        populateWorkouts(stretch)
        populateComments()
        // Personal record marks (PRG-02) are stored data: they must come back exactly as they were.
        val marked = database.workoutSetDao().rebuildAllMarks(RecordRule(PersonalRecords::recordSetIds))
        check(marked > 0) { "the populated database should have record marks" }
        populateBody()
        populateRoutines(stretch)
        populateGoals(stretch)
        populatePlates(stretch)
        populateSettings()
    }

    /**
     * The plate calculator (TLS-03, schema version 14): a custom kilogram plate, a default plate with another colour,
     * quantity and switched off, a custom pound plate deleted again, the pound plates restored, and an exercise's own
     * bar weight.
     */
    private suspend fun populatePlates(stretch: Long) {
        val plates = database.plateDao
        checkNotNull(plates.insertIfValid(backupCustomPlate))
        val twenty = plates.getAll().single { it.unit == "kg" && it.weight == 20.0 }.toDomainOrNull()!!
        check(plates.updateIfValid(twenty.copy(color = backupCustomPlate.color, quantity = 3, isEnabled = false)))
        val pound = checkNotNull(plates.insertIfValid(backupCustomPlate.copy(unit = UnitSystem.IMPERIAL)))
        check(plates.deleteCustom(pound))
        plates.restoreDefaults(UnitSystem.IMPERIAL)
        check(database.exerciseDao().setBarWeight(stretch, 15.0) == 1)
    }

    /** A value other than the default for every setting. */
    private suspend fun populateSettings() {
        settings.setThemeMode(ThemeMode.DARK)
        settings.setUnitSystem(UnitSystem.IMPERIAL)
        settings.setSkipEmptyDays(true)
        settings.setCategoryOrder(CategoryOrder.MANUAL)
        settings.setMarkSetsComplete(true)
        settings.setAutoSelectNextSet(true)
        settings.setWeekStart(WeekStart.SATURDAY)
        settings.setCalendarDisplayOptions(
            CalendarDisplayOptions(
                CalendarView.LIST,
                oneDot = true,
                listShowDots = false,
                listShowCategoryNames = false,
                listShowSets = false,
            ),
        )
        settings.setTrackPersonalRecords(false)
        settings.setRecordRepCap(8)
        settings.setCalculatorRounding(RoundingStep.FIVE)
        settings.setShowExerciseUsage(true)
        settings.setPickerEquipment(EquipmentFilter(setOf(EquipmentChoice.DUMBBELL, EquipmentChoice.KETTLEBELL)))
        settings.setPickerRoutineId(7)
        settings.setWorkoutShareOptions(WorkoutShareOptions(includeVolume = true, includeSetCounts = false))
        settings.setGraphOptions(GraphOptions(showPoints = false, showTrendLine = true, startAtZero = true))
        settings.setWorkoutTimerOptions(WorkoutTimerOptions(autoStart = true, autoStop = true))
        settings.setRestTimerOptions(
            RestTimerOptions(autoStart = true, vibrate = false, beep = true, beepVolumePercent = 40),
        )
        settings.setLastRestSeconds(135)
        settings.setKeepScreenOn(true)
        settings.setConfirmBeforeExit(true)
        settings.setTrackEffort(false)
        settings.setDropSteps(checkNotNull(DropSteps.of(listOf(80, 60))))
        settings.setSuggestNextWeight(false)
        settings.setWeightIncrement(UnitSystem.METRIC, 1.25)
        settings.setWeightIncrement(UnitSystem.IMPERIAL, 3.0)
        settings.setDefaultBarWeight(UnitSystem.METRIC, 15.0)
        settings.setDefaultBarWeight(UnitSystem.IMPERIAL, 35.0)
        settings.setHomeDisplayOptions(
            HomeDisplayOptions(
                maxSets = 3,
                setsShown = SetsShown.LAST,
                showCategoryName = false,
                showCategoryColor = false,
            ),
        )
    }

    /**
     * The body tracker (schema version 2): a custom measurement, entries on it and on a built-in one, an edited and
     * a deleted entry, a built-in switched on and the order changed. Goals (schema version 15, BDY-02): body weight
     * decreases, the custom measurement has a specific value that starts from its latest entry, neck has a specific
     * value set before it had entries (no start value), body fat had a goal that was cleared again.
     */
    private suspend fun populateBody() {
        val measurements = database.measurementDao()
        val entries = database.measurementEntryDao()
        val bodyWeight = measurements.observeAll().first().single { it.builtIn == "BODY_WEIGHT" }
        val biceps = measurements.insertAtEnd(measurement(name = "Biceps (flexed)", unit = "cm")).id
        for (offset in 0L until 10L) {
            entries.insert(entry(bodyWeight.id, morning.plusDays(offset), value = 82.0 - offset / 10.0))
            entries.insert(entry(biceps, morning.plusDays(offset), value = 38.0 + offset / 20.0, comment = "Left arm"))
        }
        val edited = entries.getById(1)!!
        entries.update(edited.copy(value = 81.7, comment = "After breakfast"))
        entries.deleteById(2)
        val neck = measurements.observeAll().first().single { it.builtIn == "NECK" }
        measurements.setEnabled(neck.id, true)
        val bodyFat = measurements.observeAll().first().single { it.builtIn == "BODY_FAT" }
        check(measurements.setGoal(bodyWeight.id, "decrease", null) == 1)
        check(measurements.setGoal(biceps, "value", BACKUP_BICEPS_GOAL_CM) == 1)
        check(measurements.setGoal(bodyFat.id, "increase", null) == 1)
        check(measurements.setGoal(bodyFat.id, "none", null) == 1)
        check(measurements.setGoal(neck.id, "value", BACKUP_NECK_GOAL_CM) == 1)
        measurements.reorder(
            measurements
                .observeAll()
                .first()
                .map { it.id }
                .reversed(),
        )
    }

    /**
     * Routines (schema version 5): one with notes and two days, a starter exercise twice in the first day and the
     * user's own exercise in both, the days and the exercises reordered; a second routine copied from it. Predefined
     * sets (schema version 11): fixed, blank and mixed sets, a distance in miles, one set deleted and the sets
     * reordered, before the copy, so the copy has them too. A routine superset (schema version 12) of two of the
     * upper day's exercises, with a name, a colour and its rest option on, also before the copy.
     */
    private suspend fun populateRoutines(stretch: Long) {
        val routines = database.routineDao()
        val split = routines.insertIfNameFree(routine("Upper / Lower", notes = "Deload every 4th week\nno belt"))
        val upper = routines.insertDayAtEnd(split, "Upper")!!
        val lower = routines.insertDayAtEnd(split, "Lower")!!
        routines.appendExercises(upper, listOf(1, stretch, 1))
        routines.appendExercises(lower, listOf(stretch, 1))
        routines.reorderDays(split, listOf(lower, upper))
        routines.reorderExercises(upper, routines.exercisesOf(upper).map { it.id }.reversed())
        populatePredefinedSets(routines.exercisesOf(upper).first().id, routines.exercisesOf(lower).first().id)
        val (first, _, third) = routines.exercisesOf(upper).map { it.id }
        val settings = SupersetSettings("Press pair", CategoryRules.palette[3], restAfterFullRound = true)
        check(routines.createRoutineSupersetIn(upper, listOf(first, third), settings) is SupersetWriteResult.Done)
        routines.copy(split, "Upper / Lower (copy)")
    }

    /**
     * Exercise goals (PRG-07, schema version 13): a max weight goal in pounds' kilograms with both dates, an estimated
     * 1RM goal that is deleted again, and a workout reps goal without dates, moved before the first.
     */
    private suspend fun populateGoals(stretch: Long) {
        val goals = database.goalDao
        val weight = goals.insertAtEnd(backupWeightGoal.copy(exerciseId = stretch))!!
        val deleted =
            goals.insertAtEnd(Goal(exerciseId = stretch, type = GoalType.ESTIMATED_ONE_REP_MAX, target = 120.0))!!
        // The first starter exercise records reps only.
        val reps = goals.insertAtEnd(backupRepsGoal.copy(exerciseId = 1))!!
        goals.deleteById(deleted)
        goals.reorder(listOf(reps, weight))
    }

    /** Predefined sets of two routine exercises; see [populateRoutines]. */
    private suspend fun populatePredefinedSets(
        first: Long,
        second: Long,
    ) {
        val sets = database.routineDao()
        val lift = sets.insertPredefinedSetAtEnd(first, predefinedLift)!!
        // A plan (EFF-01, schema version 16): a target effort and two planned drops, copied with the routine.
        val plan = sets.updatePredefinedSetPlan(lift, predefinedLiftPlan, ExerciseType.WEIGHT)
        check(plan is PlanWriteResult.Saved) { "the predefined lift should hold a plan" }
        val deleted = sets.insertPredefinedSetAtEnd(first, PredefinedSetValues(weightKg = 60.0))!!
        val blank = sets.insertPredefinedSetAtEnd(first, PredefinedSetValues.Blank)!!
        sets.deletePredefinedSetById(deleted)
        sets.reorderPredefinedSets(first, listOf(blank))
        sets.insertPredefinedSetAtEnd(second, predefinedRun)
        sets.insertPredefinedSetAtEnd(second, PredefinedSetValues(reps = 12))
    }

    /** A set comment (with a line break) and a workout comment: both are compared after a restore. */
    private suspend fun populateComments() {
        val commented = database.workoutSetDao().insertAtEnd(set(1, date = day.plusDays(40), weightKg = 90.0, reps = 3))
        database.workoutSetDao().updateComment(commented.id, "Felt easy\nleft shoulder sore")
        // A ticked set (LOG-09): the completed flag is compared after a restore too.
        database.workoutSetDao().updateCompleted(commented.id, true)
        database.workoutCommentDao().upsert(WorkoutCommentEntity(day, "Felt strong, slept 8 hours"))
    }

    private suspend fun dumpTables(connection: androidx.room3.Transactor): Map<String, List<String>> {
        val tables =
            connection.usePrepared(
                "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_stat%' " +
                    "AND name NOT IN ('android_metadata') ORDER BY name",
            ) { statement -> buildList { while (statement.step()) add(statement.getText(0)) } }
        return tables.associateWith { table ->
            connection.usePrepared("SELECT * FROM `$table` ORDER BY rowid") { statement ->
                buildList {
                    while (statement.step()) {
                        add(
                            (0 until statement.getColumnCount()).joinToString("|") { column ->
                                "${statement.getColumnName(column)}=" +
                                    if (statement.isNull(column)) "NULL" else statement.getText(column)
                            },
                        )
                    }
                }
            }
        }
    }
}

internal data class DataSnapshot(
    val tables: Map<String, List<String>>,
    val settings: Map<String, Any>,
)

/** Removes everything the app keeps, like clearing its data or installing it on a new phone. */
internal fun wipeAppData() {
    val locations = BackupLocations.of(context)
    locations.liveFiles.values.forEach { it.delete() }
    locations.restoreDir.deleteRecursively()
}

/** Writes a zip with [manifest] (unless null) and [entries], to craft valid and invalid backup files. */
internal fun writeArchive(
    file: File,
    manifest: Properties?,
    entries: Map<String, ByteArray>,
) {
    ZipOutputStream(FileOutputStream(file)).use { zip ->
        if (manifest != null) {
            zip.putNextEntry(ZipEntry(BackupArchive.MANIFEST_ENTRY))
            manifest.store(zip, null)
            zip.closeEntry()
        }
        for ((name, bytes) in entries) {
            zip.putNextEntry(ZipEntry(name))
            zip.write(bytes)
            zip.closeEntry()
        }
    }
}

/** The manifest and entries of the backup [file]. */
internal fun readArchive(file: File): Pair<Properties, Map<String, ByteArray>> =
    ZipFile(file).use { zip ->
        val entries =
            zip.entries().toList().associate { entry ->
                entry.name to zip.getInputStream(entry).use { input -> input.readBytes() }
            }
        val manifest = Properties().apply { load(entries.getValue(BackupArchive.MANIFEST_ENTRY).inputStream()) }
        manifest to (entries - BackupArchive.MANIFEST_ENTRY)
    }

internal fun Properties.with(
    key: String,
    value: String,
): Properties = (clone() as Properties).apply { setProperty(key, value) }

/** The finished workout time `TestApp.populate` stores: past midnight, stopped one time zone further east. */
internal val finishedWorkoutTime =
    WorkoutTime(
        day.plusDays(2),
        TimePoint(Instant.parse("2026-01-17T22:40:00.125Z"), ZoneOffset.ofHours(1)),
        TimePoint(Instant.parse("2026-01-18T00:05:00Z"), ZoneOffset.ofHours(2)),
    )

/** The running workout timer `TestApp.populate` stores, on the last logged day. */
internal val runningWorkoutTime =
    WorkoutTime(day.plusDays(29), TimePoint(Instant.parse("2026-02-13T18:00:00Z"), ZoneOffset.ofHours(1)))

/** The fixed predefined set `TestApp.populate` stores: 102.0583 kg (225 lb) for a blank number of reps. */
internal val predefinedLift = PredefinedSetValues(weightKg = 102.0583)

/** The plan of [predefinedLift] (EFF-01): effort 8, drops at 70 and 50 percent. */
internal val predefinedLiftPlan =
    PredefinedSetPlan(effort = Effort.of(8), drops = checkNotNull(PlannedDrops.of(listOf(70, 50))))

/** The max weight goal of the populated database: 225 lb from its first day for sixty days. */
internal val backupWeightGoal =
    Goal(exerciseId = 0, type = GoalType.MAX_WEIGHT, target = 102.0583, start = day, end = day.plusDays(60))

/** The custom kilogram plate of the populated database: 7.5 kg, two of them, in the colour of the 10 kg plate. */
internal val backupCustomPlate =
    Plate(weight = 7.5, unit = UnitSystem.METRIC, color = DefaultPlates.kilograms[4].color, quantity = 2)

/** The goal of the custom measurement of the populated database: 15 inches, stored in centimetres to the last digit. */
internal const val BACKUP_BICEPS_GOAL_CM = 38.1000001

/** The start value of that goal: the custom measurement's latest entry when the goal was set (the tenth day). */
internal const val BACKUP_BICEPS_GOAL_START_CM = 38.0 + 9 / 20.0

/** The goal of neck in the populated database, set while it had no entry, so without a start value. */
internal const val BACKUP_NECK_GOAL_CM = 40.0

/** The workout reps goal of the populated database, without dates. */
internal val backupRepsGoal = Goal(exerciseId = 0, type = GoalType.WORKOUT_REPS, target = 40.0)

/** The predefined run `TestApp.populate` stores: 5 miles, the time blank. */
internal val predefinedRun = PredefinedSetValues(distanceMetres = 8046.72, distanceUnit = DistanceUnit.MILES)
