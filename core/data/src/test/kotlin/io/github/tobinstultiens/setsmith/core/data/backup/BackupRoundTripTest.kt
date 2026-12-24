package io.github.tobinstultiens.setsmith.core.data.backup

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.category
import io.github.tobinstultiens.setsmith.core.data.db.day
import io.github.tobinstultiens.setsmith.core.data.repository.RoomExerciseRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomGoalRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomMeasurementRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomPlateRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomPredefinedSetRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomRoutineRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomSupersetRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.data.repository.toDomain
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupRules
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupSummary
import io.github.tobinstultiens.setsmith.core.domain.backup.RestorePreparation
import io.github.tobinstultiens.setsmith.core.domain.calc.DefaultPlates
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentChoice
import io.github.tobinstultiens.setsmith.core.domain.calc.EquipmentFilter
import io.github.tobinstultiens.setsmith.core.domain.calc.PersonalRecords
import io.github.tobinstultiens.setsmith.core.domain.model.Equipment
import io.github.tobinstultiens.setsmith.core.domain.model.MeasurementGoal
import io.github.tobinstultiens.setsmith.core.domain.model.Plate
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSet
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.SetType
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import io.github.tobinstultiens.setsmith.core.domain.settings.CalendarDisplayOptions
import io.github.tobinstultiens.setsmith.core.domain.settings.CalendarView
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class BackupRoundTripTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `a populated database and settings are restored into an empty app and are identical`() =
        runBlocking {
            val original = TestApp()
            original.populate()
            val before = original.snapshot()
            assertEveryTableIsCompared(before.tables)
            val handMadeOrder = original.workoutOrderOfFirstDay()
            assertEquals("the starter exercise was moved before the stretch", 1L, handMadeOrder.first().first)
            // The latest writes are still in the WAL file: the backup must include them.
            assertTrue(File(original.locations.databaseFile.path + "-wal").length() > 0)
            val backup = folder.newFile("setsmith_backup.setsmith")
            assertTrue(original.backups.writeBackup(backup.absolutePath))
            original.stop()

            wipeAppData()
            val empty = TestApp()
            val fresh = empty.snapshot()
            assertNotEquals(before.tables, fresh.tables)
            assertEquals(emptyMap<String, Any>(), fresh.settings)

            val preparation = empty.backups.prepareRestore(backup.absolutePath)
            assertEquals(
                RestorePreparation.Ready(
                    BackupSummary(
                        createdAt = Instant.parse("2026-12-02T09:30:00Z"),
                        appVersion = "0.1.0-test",
                        schemaVersion = SetsmithDatabase.VERSION,
                        needsMigration = false,
                    ),
                ),
                preparation,
            )
            // Checking the file changes nothing; only the commit and the next start do.
            assertEquals(fresh, empty.snapshot())
            assertEquals(
                setOf(BackupLocations.DATABASE_NAME, BackupLocations.SETTINGS_NAME),
                empty.locations.stagingDir
                    .list()!!
                    .toSet(),
            )
            assertTrue(empty.backups.commitRestore())
            assertEquals(fresh, empty.snapshot())
            empty.stop()

            val restored = TestApp()
            assertEquals(RestoreInstaller.Outcome.INSTALLED, restored.installOutcome)
            assertEquals(before, restored.snapshot())
            assertPersonalRecordMarksSurvived(before.tables.getValue("workout_set"), restored)
            assertEquals("the hand-made workout order comes back", handMadeOrder, restored.workoutOrderOfFirstDay())
            assertSupersetCameBack(restored)
            assertWorkoutTimesCameBack(restored)
            assertPredefinedSetsCameBack(restored)
            assertChainsCameBack(restored)
            assertGoalsCameBack(restored)
            assertMeasurementGoalsCameBack(restored)
            assertPlatesCameBack(restored)
            assertEquipmentCameBack(restored)
            assertSettingsOfPopulatedApp(restored)
            assertNoRestoreFilesLeft(restored.locations)
            assertFalse(restored.backups.takeFailedRestore())
            restored.stop()
        }

    /**
     * Every table takes part, the body tracker's too: 11 built-in measurements and the custom one, 20 entries less
     * the deleted one, and the autoincrement counters.
     */
    private fun assertEveryTableIsCompared(tables: Map<String, List<String>>) {
        assertEquals(12, tables.getValue("measurement").size)
        assertEquals(19, tables.getValue("measurement_entry").size)
        assertTrue(tables.getValue("measurement").any { "Biceps (flexed)" in it })
        assertTrue(tables.getValue("measurement_entry").any { "value=81.7" in it && "After breakfast" in it })
        assertTrue(tables.getValue("measurement").any { "name=Body Weight" in it && "goal_kind=decrease" in it })
        assertTrue(tables.getValue("measurement").any { "name=Body Fat" in it && "goal_kind=none" in it })
        assertTrue("sqlite_sequence" in tables)
        assertCommentsAndExerciseFieldsAreCompared(tables)
        assertRoutinesAreCompared(tables)
        assertSupersetsAreCompared(tables)
        assertEquals("a finished and a running workout time", 2, tables.getValue("workout_time").size)
        assertEquals("two goals, the third was deleted", 2, tables.getValue("goal").size)
        assertEquals("both default sets and the custom plate", 24, tables.getValue("plate").size)
        assertTrue(tables.getValue("exercise").any { "name=Couch Stretch" in it && "bar_weight_kg=15" in it })
    }

    /**
     * The restored app reads the goals of the measurements back (BDY-02): body weight decreases, the custom measurement
     * keeps its specific value to the last digit with the start value it was saved with, neck's specific value keeps
     * having no start value, body fat's cleared goal stays cleared and the rest never had one.
     */
    private suspend fun assertMeasurementGoalsCameBack(restored: TestApp) {
        val measurements =
            RoomMeasurementRepository(
                restored.database.measurementDao(),
                restored.database.measurementEntryDao(),
                Dispatchers.IO,
            ).observeMeasurements().first()
        val goals = measurements.filter { it.goal != MeasurementGoal.None }.associate { it.name to it.goal }
        assertEquals(
            mapOf(
                "Body Weight" to MeasurementGoal.Decrease,
                "Biceps (flexed)" to MeasurementGoal.SpecificValue(BACKUP_BICEPS_GOAL_CM, BACKUP_BICEPS_GOAL_START_CM),
                "Neck" to MeasurementGoal.SpecificValue(BACKUP_NECK_GOAL_CM, start = null),
            ),
            goals,
        )
        assertEquals(12, measurements.size)
    }

    /**
     * The restored app reads the plates back (TLS-03): the custom kilogram plate, the 20 kg plate as it was changed,
     * the restored pound defaults, and the stretch's own bar weight.
     */
    private suspend fun assertPlatesCameBack(restored: TestApp) {
        val plates = RoomPlateRepository(restored.database.plateDao, Dispatchers.IO).observePlates().first()
        val kilograms = plates.filter { it.unit == UnitSystem.METRIC }
        assertEquals(
            backupCustomPlate.copy(position = 5),
            kilograms.single { it.weight == 7.5 }.copy(id = 0),
        )
        assertEquals(
            Plate(0, 20.0, UnitSystem.METRIC, backupCustomPlate.color, 3, isEnabled = false, isDefault = true),
            kilograms.single { it.weight == 20.0 }.copy(id = 0, position = 0),
        )
        assertEquals(
            DefaultPlates.pounds.map { it.weight },
            plates.filter { it.unit == UnitSystem.IMPERIAL }.map { it.weight },
        )
        val stretch =
            restored.database
                .exerciseDao()
                .observeAll()
                .first()
                .single { it.name == "Couch Stretch" }
        assertEquals(15.0, stretch.barWeightKg!!, 0.0)
    }

    /** The restored app reads the goals back in their hand-made order, with their dates (PRG-07). */
    private suspend fun assertGoalsCameBack(restored: TestApp) {
        val goals = RoomGoalRepository(restored.database.goalDao, Dispatchers.IO).observeGoals().first()
        val stretch =
            restored.database
                .exerciseDao()
                .observeAll()
                .first()
                .single { it.name == "Couch Stretch" }
                .id
        assertEquals(
            listOf(backupRepsGoal.copy(exerciseId = 1), backupWeightGoal.copy(exerciseId = stretch)),
            goals.map { it.copy(id = 0, position = 0) },
        )
        assertEquals(listOf(0, 1), goals.map { it.position })
        // Their current values are computed from the restored sets of both exercises.
        val sets = RoomGoalRepository(restored.database.goalDao, Dispatchers.IO).observeGoalSets().first()
        assertEquals(setOf(1L, stretch), sets.map { it.exerciseId }.toSet())
    }

    /** Supersets (schema version 8) are in the compared data: one superset of two exercises on the second day. */
    private fun assertSupersetsAreCompared(tables: Map<String, List<String>>) {
        assertEquals(1, tables.getValue("superset").size)
        assertTrue(
            tables.getValue("superset").single().let {
                "name=Warm-up pair" in it && "jump_between_exercises=0" in it && "rest_after_full_round=1" in it
            },
        )
        assertEquals(2, tables.getValue("superset_exercise").size)
    }

    /** The restored app reads the superset back, with its members, name, colour and both options. */
    private suspend fun assertSupersetCameBack(restored: TestApp) {
        val supersets =
            RoomSupersetRepository(
                restored.database.supersetDao(),
                restored.database.workoutTransferDao(),
                Dispatchers.IO,
            )
        val superset = supersets.observeSupersetsOn(day.plusDays(1)).first().single()
        assertEquals(
            listOf("Warm-up pair", false, true, 2),
            listOf(
                superset.name,
                superset.jumpBetweenExercises,
                superset.restAfterFullRound,
                superset.exerciseIds.size,
            ),
        )
    }

    /** The restored app reads the predefined sets back in their order, in both routines (RTN-02). */
    private suspend fun assertPredefinedSetsCameBack(restored: TestApp) {
        val routines = RoomRoutineRepository(restored.database.routineDao(), Dispatchers.IO)
        val sets = RoomPredefinedSetRepository(restored.database.routineDao(), Dispatchers.IO)
        for (routine in routines.observeRoutines().first()) {
            val days = routines.observeDays(routine.routine.id).first().map { it.day.id }
            assertEquals(
                routine.routine.name,
                // The days were reordered: "Lower" comes first, then "Upper".
                listOf(
                    listOf(predefinedRun, PredefinedSetValues(reps = 12)),
                    listOf(PredefinedSetValues.Blank, predefinedLift),
                ),
                days.map { day -> sets.observeDayPredefinedSets(day).first().map(PredefinedSet::values) },
            )
        }
    }

    /**
     * The restored app reads both workout times back (schema version 9): the finished one to the millisecond with
     * both offsets, and the running one still running from its stored start.
     */
    private suspend fun assertWorkoutTimesCameBack(restored: TestApp) {
        val times = RoomWorkoutTimeRepository(restored.database.workoutTimeDao(), Dispatchers.IO)
        assertEquals(
            listOf(finishedWorkoutTime, runningWorkoutTime),
            times.getWorkoutTimesBetween(LocalDate.MIN, LocalDate.MAX),
        )
        assertEquals(listOf(runningWorkoutTime), times.observeRunningWorkoutTimes().first())
    }

    /**
     * Effort, drops, plans and planned sets (EFF-01) are compared with the rest of the tables; read back, the planned
     * set is still planned with its drop under it, and the lift's plan is in the routine and in its copy.
     */
    private suspend fun assertChainsCameBack(restored: TestApp) {
        val tables = restored.snapshot().tables
        val sets = tables.getValue("workout_set")
        assertTrue(sets.any { "effort=9" in it && "plan_reps_min=6" in it && "plan_effort=8" in it })
        assertTrue(sets.any { "set_type=DROP" in it && "drop_percent=70" in it })
        // A drop has no effort of its own.
        assertTrue(sets.filter { "set_type=DROP" in it }.all { "|effort=NULL|" in it })
        assertEquals(2, sets.count { "is_planned=1" in it })
        assertEquals(2, tables.getValue("predefined_set").count { "effort=8" in it && "drops=70,50" in it })
        val stored =
            restored.database
                .workoutSetDao()
                .getByDateAndExercise(day.plusDays(2), 1)
                .map { it.toDomain() }
        val planned = stored.filter { it.isPlanned }
        assertEquals(listOf(SetType.NORMAL, SetType.DROP), planned.map { it.setType })
        assertEquals(planned[0].id, planned[1].parentSetId)
    }

    /**
     * Routines (schema version 5) are in the compared data: two routines, four days and ten day exercises; and their
     * predefined sets (schema version 11): four in the routine and four in its copy, blank fields as NULL.
     */
    private fun assertRoutinesAreCompared(tables: Map<String, List<String>>) {
        assertEquals(2, tables.getValue("routine").size)
        assertEquals(4, tables.getValue("routine_day").size)
        assertEquals(10, tables.getValue("routine_exercise").size)
        assertEquals(8, tables.getValue("predefined_set").size)
        // A routine superset and its copy (schema version 12), two members each.
        assertEquals(2, tables.getValue("routine_superset").size)
        assertTrue(
            tables.getValue("routine_superset").all { "name=Press pair" in it && "rest_after_full_round=1" in it },
        )
        assertEquals(4, tables.getValue("routine_superset_exercise").size)
        assertTrue(tables.getValue("predefined_set").any { "distance_unit=mi" in it && "duration_s=NULL" in it })
        assertTrue(tables.getValue("predefined_set").any { "weight_kg=NULL" in it && "reps=NULL" in it })
        assertTrue(
            tables
                .getValue(
                    "routine",
                ).any { "name=Upper / Lower" in it && "notes=Deload every 4th week\nno belt" in it },
        )
    }

    @Test
    fun `restoring replaces data entered after the backup instead of merging with it`() =
        runBlocking {
            val app = TestApp()
            app.populate()
            val before = app.snapshot()
            val backup = folder.newFile("backup.setsmith")
            assertTrue(app.backups.writeBackup(backup.absolutePath))

            app.database.categoryDao().insert(category("Added after the backup"))
            app.settings.setThemeMode(ThemeMode.LIGHT)
            assertNotEquals(before, app.snapshot())

            assertTrue(app.backups.prepareRestore(backup.absolutePath) is RestorePreparation.Ready)
            assertTrue(app.backups.commitRestore())
            app.stop()

            val restarted = TestApp()
            assertEquals(before, restarted.snapshot())
            restarted.stop()
        }

    @Test
    fun `the backup file holds a manifest, the database and the settings`() =
        runBlocking {
            val app = TestApp()
            app.populate()
            val backup = folder.newFile("backup.setsmith")
            assertTrue(app.backups.writeBackup(backup.absolutePath))
            app.stop()

            val (manifest, entries) = readArchive(backup)
            assertEquals(BackupRules.FORMAT, manifest.getProperty("format"))
            assertEquals(BackupRules.FORMAT_VERSION.toString(), manifest.getProperty("formatVersion"))
            assertEquals(SetsmithDatabase.VERSION.toString(), manifest.getProperty("schemaVersion"))
            assertEquals("0.1.0-test", manifest.getProperty("appVersion"))
            assertEquals("2026-12-02T09:30:00Z", manifest.getProperty("createdAt"))
            assertEquals(setOf(BackupArchive.DATABASE_ENTRY, BackupArchive.SETTINGS_ENTRY), entries.keys)
            val database = entries.getValue(BackupArchive.DATABASE_ENTRY)
            assertEquals("SQLite format 3", String(database, 0, 15, Charsets.US_ASCII))
            assertTrue(entries.getValue(BackupArchive.SETTINGS_ENTRY).isNotEmpty())
        }

    @Test
    fun `a shared backup is a complete backup that restores`() =
        runBlocking {
            val app = TestApp()
            app.populate()
            val before = app.snapshot()
            val uri = app.backups.writeShareableBackup("setsmith_backup_2026-12-02_0930.setsmith")!!
            val shared = File(uri)
            assertEquals(File(app.locations.shareDir, "setsmith_backup_2026-12-02_0930.setsmith"), shared)

            // A second share replaces the first instead of piling up copies.
            val second = app.backups.writeShareableBackup("setsmith_backup_2026-12-02_0931.setsmith")!!
            assertEquals(
                listOf(File(second).name),
                app.locations.shareDir
                    .list()!!
                    .toList(),
            )
            // A name cannot place the file outside the shared directory.
            val escaped = app.backups.writeShareableBackup("../../escape.setsmith")!!
            assertEquals(app.locations.shareDir, File(escaped).parentFile)
            val latest = app.backups.writeShareableBackup("setsmith_backup_2026-12-02_0931.setsmith")!!
            assertEquals(second, latest)

            assertTrue(app.backups.prepareRestore(second) is RestorePreparation.Ready)
            assertTrue(app.backups.commitRestore())
            app.stop()
            val restarted = TestApp()
            assertEquals(before, restarted.snapshot())
            restarted.stop()
        }

    @Test
    fun `a backup that cannot be written reports a failure and leaves no temporary files`() =
        runBlocking {
            val failing =
                object : FileDocuments() {
                    override fun openOutput(uri: String): OutputStream =
                        object : OutputStream() {
                            private var written = 0

                            override fun write(b: Int) {
                                if (++written >
                                    1_000
                                ) {
                                    throw IOException("write failed: ENOSPC (No space left on device)")
                                }
                            }
                        }
                }
            val app = TestApp(documents = failing)
            app.populate()
            val before = app.snapshot()

            assertFalse(app.backups.writeBackup(folder.root.resolve("never.setsmith").absolutePath))
            assertFalse(app.locations.scratchDir.exists())
            assertEquals(before, app.snapshot())
            app.stop()
        }

    @Test
    fun `a checked but not committed restore is dropped at the next start`() =
        runBlocking {
            val app = TestApp()
            app.populate()
            val backup = folder.newFile("backup.setsmith")
            assertTrue(app.backups.writeBackup(backup.absolutePath))
            app.database.categoryDao().insert(category("Current"))
            val current = app.snapshot()

            assertTrue(app.backups.prepareRestore(backup.absolutePath) is RestorePreparation.Ready)
            assertTrue(app.locations.stagedDatabase.exists())
            app.stop()

            val restarted = TestApp()
            assertEquals(RestoreInstaller.Outcome.NOTHING_PENDING, restarted.installOutcome)
            assertEquals(current, restarted.snapshot())
            assertNoRestoreFilesLeft(restarted.locations)
            // Nothing is prepared in this process, so there is nothing to commit.
            assertFalse(restarted.backups.commitRestore())
            restarted.stop()
        }

    @Test
    fun `a discarded restore cannot be committed and changes nothing`() =
        runBlocking {
            val app = TestApp()
            app.populate()
            val backup = folder.newFile("backup.setsmith")
            assertTrue(app.backups.writeBackup(backup.absolutePath))
            app.database.categoryDao().insert(category("Current"))
            val current = app.snapshot()

            assertTrue(app.backups.prepareRestore(backup.absolutePath) is RestorePreparation.Ready)
            app.backups.discardPreparedRestore()
            assertFalse(app.locations.stagingDir.exists())
            assertFalse(app.backups.commitRestore())
            app.stop()

            val restarted = TestApp()
            assertEquals(RestoreInstaller.Outcome.NOTHING_PENDING, restarted.installOutcome)
            assertEquals(current, restarted.snapshot())
            restarted.stop()
        }

    private fun assertCommentsAndExerciseFieldsAreCompared(tables: Map<String, List<String>>) {
        // Both kinds of comment are in the compared data.
        assertTrue(tables.getValue("workout_set").any { "comment=Felt easy\nleft shoulder sore" in it })
        assertTrue(tables.getValue("workout_comment").any { "comment=Felt strong, slept 8 hours" in it })
        // An exercise's notes and its own weight unit (schema version 4) are in the compared data.
        assertTrue(
            tables.getValue("exercise").any {
                "name=Renamed starter exercise" in it && "notes=Slow negatives\nno belt" in it &&
                    "weight_unit=lb" in it
            },
        )
        // And its permanent extras (schema version 7, EXR-03), every one of them set.
        assertTrue(
            tables.getValue("exercise").any {
                "name=Renamed starter exercise" in it && "link=https://example.com/watch?v=bench&t=42" in it &&
                    "weight_increment_kg=1.134" in it && "rest_seconds=150" in it &&
                    "default_graph=estimated_1rm" in it && "is_favourite=1" in it
            },
        )
        // And its equipment (schema version 18, EQP-01), changed from the library's; the library's of the others.
        assertTrue(
            tables
                .getValue(
                    "exercise",
                ).any { "name=Renamed starter exercise" in it && "equipment=dumbbell,cable" in it },
        )
        assertTrue(
            tables.getValue("exercise").any { "name=Farmer's Walk" in it && "equipment=dumbbell,kettlebell" in it },
        )
    }

    /** The restored app reads every exercise's equipment back (EQP-01): the changed set and the library's. */
    private suspend fun assertEquipmentCameBack(restored: TestApp) {
        val exercises = RoomExerciseRepository(restored.database.exerciseDao(), Dispatchers.IO)
        val byName = exercises.observeExercises().first().associate { it.name to it.equipment }
        assertEquals(setOf(Equipment.DUMBBELL, Equipment.CABLE), byName["Renamed starter exercise"])
        assertEquals(setOf(Equipment.DUMBBELL, Equipment.KETTLEBELL), byName["Farmer's Walk"])
        assertEquals(emptySet<Equipment>(), byName["Couch Stretch"])
    }

    /** The first populated day as the app shows it: (exercise id, set id) in workout order (LOG-07). */
    private suspend fun TestApp.workoutOrderOfFirstDay(): List<Pair<Long, Long>> =
        database
            .workoutSetDao()
            .observeByDate(day)
            .first()
            .map { it.exerciseId to it.id }

    /** The personal record marks travel in the backup and are still what the rule says after the restore. */
    private suspend fun assertPersonalRecordMarksSurvived(
        workoutSetRows: Collection<*>,
        restored: TestApp,
    ) {
        assertTrue(workoutSetRows.any { "is_personal_record=1" in it.toString() })
        assertEquals(0, restored.database.workoutSetDao().rebuildAllMarks(RecordRule(PersonalRecords::recordSetIds)))
    }

    /** The settings `TestApp.populate` wrote, read back through the repository, and every key the app has today. */
    private suspend fun assertSettingsOfPopulatedApp(app: TestApp) {
        assertEquals(ThemeMode.DARK, app.settings.themeMode.first())
        assertEquals(UnitSystem.IMPERIAL, app.settings.unitSystem.first())
        assertEquals(true, app.settings.skipEmptyDays.first())
        assertEquals(CategoryOrder.MANUAL, app.settings.categoryOrder.first())
        assertEquals(true, app.settings.markSetsComplete.first())
        assertEquals(true, app.settings.autoSelectNextSet.first())
        assertEquals(WeekStart.SATURDAY, app.settings.weekStart.first())
        assertEquals(
            CalendarDisplayOptions(CalendarView.LIST, true, false, false, false),
            app.settings.calendarDisplayOptions.first(),
        )
        assertEquals(false, app.settings.trackPersonalRecords.first())
        assertEquals(8, app.settings.recordRepCap.first())
        assertEquals(RoundingStep.FIVE, app.settings.calculatorRounding.first())
        assertEquals(true, app.settings.showExerciseUsage.first())
        assertEquals(
            EquipmentFilter(setOf(EquipmentChoice.DUMBBELL, EquipmentChoice.KETTLEBELL)),
            app.settings.pickerEquipment.first(),
        )
        assertEquals(7L, app.settings.pickerRoutineId.first())
        assertEquals(
            WorkoutShareOptions(includeVolume = true, includeSetCounts = false),
            app.settings.workoutShareOptions.first(),
        )
        assertEquals(
            GraphOptions(showPoints = false, showTrendLine = true, startAtZero = true),
            app.settings.graphOptions.first(),
        )
        assertEquals(WorkoutTimerOptions(autoStart = true, autoStop = true), app.settings.workoutTimerOptions.first())
        assertEquals(
            RestTimerOptions(autoStart = true, vibrate = false, beep = true, beepVolumePercent = 40),
            app.settings.restTimerOptions.first(),
        )
        assertEquals(135L, app.settings.lastRestSeconds.first())
        assertEquals(1.25, app.settings.weightIncrement(UnitSystem.METRIC).first(), 0.0)
        assertEquals(3.0, app.settings.weightIncrement(UnitSystem.IMPERIAL).first(), 0.0)
        assertEquals(15.0, app.settings.defaultBarWeight(UnitSystem.METRIC).first(), 0.0)
        assertEquals(35.0, app.settings.defaultBarWeight(UnitSystem.IMPERIAL).first(), 0.0)
        assertEquals(
            HomeDisplayOptions(3, SetsShown.LAST, showCategoryName = false, showCategoryColor = false),
            app.settings.homeDisplayOptions.first(),
        )
        assertEquals(true, app.settings.keepScreenOn.first())
        assertEquals(true, app.settings.confirmBeforeExit.first())
        assertEquals(false, app.settings.trackEffort.first())
        assertEquals(
            listOf(80, 60),
            app.settings.dropSteps
                .first()
                .percents,
        )
        assertEquals(false, app.settings.suggestNextWeight.first())
        assertSettingKeys(app)
    }

    /** Every key of the settings store a backup carries: a new setting must be added here on purpose. */
    private suspend fun assertSettingKeys(app: TestApp) {
        assertEquals(
            setOf(
                "theme_mode",
                "unit_system",
                "skip_empty_days",
                "home_max_sets",
                "home_sets_shown",
                "home_show_category_name",
                "home_show_category_color",
                "weight_increment_metric",
                "weight_increment_imperial",
                "bar_weight_metric",
                "bar_weight_imperial",
                "category_order",
                "mark_sets_complete",
                "auto_select_next_set",
                "week_start",
                "calendar_view",
                "calendar_one_dot",
                "calendar_list_dots",
                "calendar_list_category_names",
                "calendar_list_sets",
                "track_personal_records",
                "record_rep_cap",
                "calculator_rounding",
                "picker_show_usage",
                "picker_equipment",
                "picker_routine_id",
                "share_include_volume",
                "share_include_set_counts",
                "graph_show_points",
                "graph_show_trend_line",
                "graph_start_at_zero",
                "timer_auto_start",
                "timer_auto_stop",
                "rest_timer_auto_start",
                "rest_timer_vibrate",
                "rest_timer_beep",
                "rest_timer_beep_volume",
                "rest_timer_last_seconds",
                "keep_screen_on",
                "confirm_before_exit",
                "track_effort",
                "drop_steps",
                "suggest_next_weight",
            ),
            app.snapshot().settings.keys,
        )
    }
}

internal fun assertNoRestoreFilesLeft(locations: BackupLocations) {
    assertFalse("staging left", locations.stagingDir.exists())
    assertFalse("previous left", locations.previousDir.exists())
    assertFalse("state left", locations.stateFile.exists())
}
