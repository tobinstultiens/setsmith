package io.github.tobinstultiens.setsmith.core.data.backup

import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.tobinstultiens.setsmith.core.data.db.MeasurementStorageCodes
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.day
import io.github.tobinstultiens.setsmith.core.data.db.marksAreCurrent
import io.github.tobinstultiens.setsmith.core.data.db.recordRule
import io.github.tobinstultiens.setsmith.core.data.db.seed.StarterMeasurements
import io.github.tobinstultiens.setsmith.core.data.repository.RoomExerciseRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomGoalRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomPlateRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomPredefinedSetRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomRoutineRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomRoutineSupersetRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomSupersetRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutTimeRepository
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupManifest
import io.github.tobinstultiens.setsmith.core.domain.backup.BackupRules
import io.github.tobinstultiens.setsmith.core.domain.backup.RestorePreparation
import io.github.tobinstultiens.setsmith.core.domain.calc.DefaultPlates
import io.github.tobinstultiens.setsmith.core.domain.calc.ExerciseLink
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalType
import io.github.tobinstultiens.setsmith.core.domain.calc.GoalValues
import io.github.tobinstultiens.setsmith.core.domain.model.BuiltInMeasurement
import io.github.tobinstultiens.setsmith.core.domain.model.DistanceUnit
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.Goal
import io.github.tobinstultiens.setsmith.core.domain.model.Plate
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSet
import io.github.tobinstultiens.setsmith.core.domain.model.PredefinedSetValues
import io.github.tobinstultiens.setsmith.core.domain.model.RoutineSuperset
import io.github.tobinstultiens.setsmith.core.domain.model.Superset
import io.github.tobinstultiens.setsmith.core.domain.model.TimePoint
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutTime
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * A backup made by an older app version is restored through Room's registered migrations.
 *
 * For every schema version from the first up to the app's own, a database is created from the exported
 * schema in `core/data/schemas` (exactly what that app version wrote), filled with rows, packed into a
 * backup file with that version in its manifest, and restored. Every later schema version is covered as soon
 * as its schema JSON and migration exist.
 *
 * The built-in measurements (version 2) come either from the seed, when Room creates a new database, or
 * from `Migration1To2`, when it upgrades a version 1 one. A restore never creates a database: the staged
 * file is opened (and migrated) while the backup is checked, and the installer puts it in place before
 * Room opens the live one. So a version 1 backup gets the built-ins from the migration, a version 2 backup
 * keeps the ones it has, and neither ends with two sets.
 */
@RunWith(AndroidJUnit4::class)
class RestoreMigrationTest {
    /** The schema version that added an exercise's link, increment, rest time, default graph and star (EXR-03). */
    private val extrasVersion = 7

    /** The schema version that added supersets (LOG-11). */
    private val supersetVersion = 8

    /** The schema version that added the workout timer (LOG-10). */
    private val workoutTimeVersion = 9

    /** The schema version that added a superset's rest timer option (TLS-01). */
    private val restAfterRoundVersion = 10

    /** The schema version that added routines (RTN-01). */
    private val routineVersion = 5

    /** The schema version that added the predefined sets of routine exercises (RTN-02). */
    private val predefinedSetVersion = 11

    /** The schema version that added the supersets of routine days (RTN-03). */
    private val routineSupersetVersion = 12

    /** The schema version that added exercise goals (PRG-07). */
    private val goalVersion = 13

    /** The schema version that added plates and an exercise's bar weight (TLS-03). */
    private val plateVersion = 14

    /** The schema version whose migration adds the larger built-in exercise library (LIB-01). */
    private val libraryVersion = 17

    /** The workout time every backup from [workoutTimeVersion] on holds: finished, past midnight. */
    private val finished =
        WorkoutTime(
            day,
            TimePoint(Instant.parse("2026-01-15T22:30:00.250Z"), ZoneOffset.ofHours(1)),
            TimePoint(Instant.parse("2026-01-16T00:15:00Z"), ZoneOffset.ofHours(1)),
        )

    /** The running timer every backup from [workoutTimeVersion] on holds, the day after [finished]. */
    private val running =
        WorkoutTime(day.plusDays(1), TimePoint(Instant.parse("2026-01-16T17:00:00Z"), ZoneOffset.ofHours(-5)))

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `a backup from every exported schema version is restored and migrated to the current one`() =
        runBlocking {
            for (version in BackupRules.FIRST_SCHEMA_VERSION..SetsmithDatabase.VERSION) {
                val backup = backupAtVersion(version)

                wipeAppData()
                val app = TestApp()
                val preparation = app.backups.prepareRestore(backup.absolutePath)
                assertTrue("version $version: $preparation", preparation is RestorePreparation.Ready)
                assertEquals(
                    version < SetsmithDatabase.VERSION,
                    (preparation as RestorePreparation.Ready).summary.needsMigration,
                )
                assertTrue(app.backups.commitRestore())
                app.stop()

                val restored = TestApp()
                assertEquals(RestoreInstaller.Outcome.INSTALLED, restored.installOutcome)
                val database = restored.database
                // A backup from before version 17 gets Forearms and Glutes from Migration16To17 (LIB-01).
                assertEquals(
                    "version $version",
                    if (version < libraryVersion) listOf("Forearms", "Glutes", "Legacy Chest") else listOf("Legacy Chest"),
                    database
                        .categoryDao()
                        .observeAll()
                        .first()
                        .map { it.name },
                )
                val bench = database.exerciseDao().getById(7)!!
                assertEquals("Legacy Bench", bench.name)
                // A backup from before version 7 has no extras; one at 7 keeps them (EXR-03).
                assertEquals(
                    "version $version",
                    if (version >= extrasVersion) {
                        listOf("https://example.com/legacy", 2.5, 90L, "max_weight", true)
                    } else {
                        listOf("", null, null, null, false)
                    },
                    with(bench) { listOf(link, weightIncrementKg, restSeconds, defaultGraph, isFavourite) },
                )
                val sets = database.workoutSetDao().observeByDate(day).first()
                assertEquals(listOf(80.0, 85.0), sets.map { it.weightKg })
                // No backup of any version has marks of this app's rule; the restore rebuilt them before installing:
                // 80 x 8 and 85 x 6 are each the heaviest at their rep count and neither is beaten at more reps.
                assertEquals("version $version", listOf(true, true), sets.map { it.isPersonalRecord })
                assertTrue(database.marksAreCurrent())
                assertEquals(
                    "Old comment",
                    database
                        .workoutCommentDao()
                        .observe(day)
                        .first()!!
                        .comment,
                )
                assertWorkoutTimesRestored(version, database)
                // Room opened the restored file at the app's version without falling back to an empty database.
                assertEquals(SetsmithDatabase.VERSION, SqliteHeader.userVersion(restored.locations.databaseFile))
                restored.stop()
            }
        }

    @Test
    fun `a version 1 backup gets the built-in measurements from the migration exactly once`() =
        runBlocking {
            val backup = backupAtVersion(1)
            wipeAppData()
            // A new installation: the seed has given the live database its own built-in measurements.
            val app = TestApp()
            val seeded = app.snapshot().tables.getValue("measurement")
            assertEquals(StarterMeasurements.measurements.size, seeded.size)

            val preparation = app.backups.prepareRestore(backup.absolutePath)
            assertTrue((preparation as RestorePreparation.Ready).summary.needsMigration)
            // The migration ran while the backup was checked: the staged file is already at the app's version.
            assertEquals(SetsmithDatabase.VERSION, SqliteHeader.userVersion(app.locations.stagedDatabase))
            assertTrue(app.backups.commitRestore())
            app.stop()

            val restored = TestApp()
            assertEquals(RestoreInstaller.Outcome.INSTALLED, restored.installOutcome)
            val measurements =
                restored.database
                    .measurementDao()
                    .observeAll()
                    .first()
            assertEquals(StarterMeasurements.measurements.map { it.name }, measurements.map { it.name })
            assertEquals(
                BuiltInMeasurement.entries.map { MeasurementStorageCodes.of(it) }.sorted(),
                measurements.map { it.builtIn }.sortedBy { it },
            )
            // Row for row what a new installation has: the replaced database's seed did not survive next to them.
            assertEquals(seeded, restored.snapshot().tables.getValue("measurement"))
            assertEquals(emptyList<String>(), restored.snapshot().tables.getValue("measurement_entry"))
            assertEquals(
                "Legacy Bench",
                restored.database
                    .exerciseDao()
                    .getById(7)!!
                    .name,
            )
            restored.stop()
        }

    @Test
    fun `a backup at the app's version keeps its own measurements and gets no second set of built-ins`() =
        runBlocking {
            val original = TestApp()
            original.populate()
            val before = original.snapshot()
            val backup = folder.newFile("current.setsmith")
            assertTrue(original.backups.writeBackup(backup.absolutePath))
            original.stop()

            wipeAppData()
            val app = TestApp()
            val preparation = app.backups.prepareRestore(backup.absolutePath)
            assertFalse((preparation as RestorePreparation.Ready).summary.needsMigration)
            assertTrue(app.backups.commitRestore())
            app.stop()

            val restored = TestApp()
            assertEquals(RestoreInstaller.Outcome.INSTALLED, restored.installOutcome)
            val measurements =
                restored.database
                    .measurementDao()
                    .observeAll()
                    .first()
            // The 11 built-ins once each, the custom one, and the changes made to them in the backed-up app.
            assertEquals(StarterMeasurements.measurements.size + 1, measurements.size)
            assertEquals(
                StarterMeasurements.measurements.size,
                measurements.mapNotNull { it.builtIn }.distinct().size,
            )
            assertTrue(measurements.single { it.builtIn == "NECK" }.isEnabled)
            assertEquals("Biceps (flexed)", measurements.first().name)
            assertEquals(before.tables.getValue("measurement"), restored.snapshot().tables.getValue("measurement"))
            assertEquals(
                before.tables.getValue("measurement_entry"),
                restored.snapshot().tables.getValue("measurement_entry"),
            )
            restored.stop()
        }

    @Test
    fun `a backup with deliberately wrong marks is corrected before the restored data is seen`() =
        runBlocking {
            val backup = backupAtVersion(SetsmithDatabase.VERSION, wrongMarks = true)
            wipeAppData()
            val app = TestApp()
            assertTrue(app.backups.prepareRestore(backup.absolutePath) is RestorePreparation.Ready)
            assertTrue(app.backups.commitRestore())
            app.stop()

            val restored = TestApp()
            assertEquals(RestoreInstaller.Outcome.INSTALLED, restored.installOutcome)
            val sets =
                restored.database
                    .workoutSetDao()
                    .observeByDate(day)
                    .first()
            // 85 x 6 was marked wrong (no trophy) and 60 x 8 too (it is beaten by 80 x 8); both are put right.
            assertEquals(listOf(80.0, 85.0, 60.0), sets.map { it.weightKg })
            assertEquals(listOf(true, true, false), sets.map { it.isPersonalRecord })
            // Nothing is left to rebuild when the app starts: the stamp came along in the installed file.
            assertTrue(restored.database.marksAreCurrent())
            assertEquals(0, restored.database.workoutSetDao().rebuildAllMarks(recordRule))
            restored.stop()
        }

    /**
     * A backup with a superset (LOG-11), from every version that has them, comes back with it. The file is made from
     * the exported schema, which holds tables and indices but no triggers (like a backup written by another tool): the
     * app creates the triggers when it opens the restored database, so a superset left with one member still dissolves
     * itself. From version 10 on the superset's rest timer option (TLS-01) comes back as stored; an older backup has
     * it off.
     */
    @Test
    fun `a backup with supersets keeps them, their options and gets the triggers that keep them whole`() =
        runBlocking {
            for (version in supersetVersion..SetsmithDatabase.VERSION) {
                restoresSupersets(version)
            }
        }

    private suspend fun restoresSupersets(version: Int) {
        val withOption = version >= restAfterRoundVersion
        val backup =
            backupAtVersion(version) { connection ->
                connection.execSQL(
                    "INSERT INTO exercise (id, name, category_id, type) VALUES (8, 'Legacy Row', 3, 'WEIGHT_AND_REPS')",
                )
                connection.execSQL(
                    "INSERT INTO workout_set (exercise_id, date, set_order, weight_kg, reps, exercise_position) " +
                        "VALUES (8, '$day', 1, 60, 10, 1)",
                )
                connection.execSQL(
                    "INSERT INTO superset (id, date, name, color, jump_between_exercises) " +
                        "VALUES (4, '$day', 'Legacy pair', -1, 0)",
                )
                if (withOption) connection.execSQL("UPDATE superset SET rest_after_full_round = 1 WHERE id = 4")
                connection.execSQL(
                    "INSERT INTO superset_exercise (superset_id, date, exercise_id) " +
                        "VALUES (4, '$day', 7), (4, '$day', 8)",
                )
            }
        wipeAppData()
        val app = TestApp()
        assertTrue(app.backups.prepareRestore(backup.absolutePath) is RestorePreparation.Ready)
        assertTrue(app.backups.commitRestore())
        app.stop()

        val restored = TestApp()
        assertEquals(RestoreInstaller.Outcome.INSTALLED, restored.installOutcome)
        val supersets =
            RoomSupersetRepository(
                restored.database.supersetDao(),
                restored.database.workoutTransferDao(),
                Dispatchers.IO,
            )
        assertEquals(
            "version $version",
            listOf(Superset(4, day, "Legacy pair", -1, false, listOf(7L, 8L), restAfterFullRound = withOption)),
            supersets.observeSupersetsOn(day).first(),
        )
        val row =
            restored.database
                .workoutSetDao()
                .observeByDate(day)
                .first()
                .single { it.exerciseId == 8L }
        restored.database.workoutSetDao().deleteById(row.id)
        assertEquals("version $version", emptyList<Superset>(), supersets.observeSupersetsOn(day).first())
        restored.stop()
    }

    /**
     * A backup with a routine, from every version that has routines, comes back with it; from version 11 on its
     * exercises' predefined sets come back with their order, blank fields and units, and an older backup has none.
     * From version 12 on the day's superset comes back with its name, colour and rest option. The restored sets
     * still belong to their routine exercise: removing it from the day deletes them, and the superset left with one
     * member dissolves (the file has no triggers; the app creates them when it opens the restored database).
     */
    @Test
    fun `a backup with routines keeps them, from version 11 their predefined sets and from 12 their supersets`() =
        runBlocking {
            for (version in routineVersion..SetsmithDatabase.VERSION) {
                restoresRoutines(version)
            }
        }

    private suspend fun restoresRoutines(version: Int) {
        val withSets = version >= predefinedSetVersion
        val withSupersets = version >= routineSupersetVersion
        val backup =
            backupAtVersion(version) { connection -> insertLegacyRoutine(connection, withSets, withSupersets) }
        wipeAppData()
        val app = TestApp()
        assertTrue(app.backups.prepareRestore(backup.absolutePath) is RestorePreparation.Ready)
        assertTrue(app.backups.commitRestore())
        app.stop()

        val restored = TestApp()
        assertEquals(RestoreInstaller.Outcome.INSTALLED, restored.installOutcome)
        val routines = RoomRoutineRepository(restored.database.routineDao(), Dispatchers.IO)
        val sets = RoomPredefinedSetRepository(restored.database.routineDao(), Dispatchers.IO)
        val routineSupersets = RoomRoutineSupersetRepository(restored.database.routineDao(), Dispatchers.IO)
        assertEquals(
            "version $version",
            if (withSupersets) listOf(7L, 7L) else listOf(7L),
            routines.observeDayExercises(5).first().map { it.exerciseId },
        )
        val legacyPair = RoutineSuperset(3, 5, "Legacy pair", -1, listOf(9L, 10L), restAfterFullRound = true)
        assertEquals(
            "version $version",
            listOfNotNull(legacyPair.takeIf { withSupersets }),
            routineSupersets.observeDaySupersets(5).first(),
        )
        assertEquals(
            "version $version",
            if (withSets) {
                listOf(
                    PredefinedSet(20, 9, 0, PredefinedSetValues(weightKg = 102.0583)),
                    PredefinedSet(21, 9, 1, PredefinedSetValues(reps = 5)),
                    PredefinedSet(
                        22,
                        9,
                        2,
                        PredefinedSetValues(
                            distanceMetres = 1609.344,
                            distanceUnit = DistanceUnit.MILES,
                            durationSeconds = 90,
                        ),
                    ),
                )
            } else {
                emptyList()
            },
            sets.observePredefinedSets(9).first(),
        )
        routines.removeExerciseFromDay(9)
        assertEquals("version $version", emptyList<PredefinedSet>(), sets.observeDayPredefinedSets(5).first())
        assertEquals("version $version", emptyList<RoutineSuperset>(), routineSupersets.observeDaySupersets(5).first())
        restored.stop()
    }

    /** The legacy routine of [restoresRoutines]: with predefined sets from version 11, a superset from 12. */
    private fun insertLegacyRoutine(
        connection: SQLiteConnection,
        withSets: Boolean,
        withSupersets: Boolean,
    ) {
        connection.execSQL("INSERT INTO routine (id, name) VALUES (2, 'Legacy split')")
        connection.execSQL("INSERT INTO routine_day (id, routine_id, name, position) VALUES (5, 2, 'A', 0)")
        connection.execSQL(
            "INSERT INTO routine_exercise (id, routine_day_id, exercise_id, position) VALUES (9, 5, 7, 0)",
        )
        if (withSets) {
            connection.execSQL(
                "INSERT INTO predefined_set (id, routine_exercise_id, position, weight_kg, reps, distance_m, " +
                    "distance_unit, duration_s) VALUES (21, 9, 1, NULL, 5, NULL, NULL, NULL), " +
                    "(20, 9, 0, 102.0583, NULL, NULL, NULL, NULL), " +
                    "(22, 9, 2, NULL, NULL, 1609.344, 'mi', 90)",
            )
        }
        if (withSupersets) {
            connection.execSQL(
                "INSERT INTO routine_exercise (id, routine_day_id, exercise_id, position) VALUES (10, 5, 7, 1)",
            )
            connection.execSQL(
                "INSERT INTO routine_superset (id, routine_day_id, name, color, rest_after_full_round) " +
                    "VALUES (3, 5, 'Legacy pair', -1, 1)",
            )
            connection.execSQL(
                "INSERT INTO routine_superset_exercise (routine_exercise_id, superset_id) " +
                    "VALUES (9, 3), (10, 3)",
            )
        }
    }

    /**
     * A backup with goals (PRG-07), from the version that added them, comes back with them in their order, with their
     * open and set dates, and their current values computed from the restored sets; a goal type this version does not
     * know is left out of the list instead of failing it. A backup from the version before has no goals. The goals
     * still belong to their exercise: deleting it deletes them through the foreign key.
     */
    @Test
    fun `a backup with goals keeps them in order and they still go with their exercise`() =
        runBlocking {
            for (version in goalVersion - 1..SetsmithDatabase.VERSION) {
                restoresGoals(version)
            }
        }

    private suspend fun restoresGoals(version: Int) {
        val withGoals = version >= goalVersion
        val backup =
            backupAtVersion(version) { connection ->
                if (withGoals) {
                    connection.execSQL(
                        "INSERT INTO goal (id, exercise_id, goal_type, target, start_date, end_date, position) " +
                            "VALUES (4, 7, 'MAX_WEIGHT', 102.0583, '2026-01-01', NULL, 1), " +
                            "(3, 7, 'WORKOUT_REPS', 30.0, NULL, '2026-12-31', 0), " +
                            "(5, 7, 'A_LATER_TYPE', 1.0, NULL, NULL, 2)",
                    )
                }
            }
        wipeAppData()
        val app = TestApp()
        assertTrue(app.backups.prepareRestore(backup.absolutePath) is RestorePreparation.Ready)
        assertTrue(app.backups.commitRestore())
        app.stop()

        val restored = TestApp()
        assertEquals(RestoreInstaller.Outcome.INSTALLED, restored.installOutcome)
        val goals = RoomGoalRepository(restored.database.goalDao, Dispatchers.IO)
        val reps = Goal(3, 7, GoalType.WORKOUT_REPS, 30.0, end = LocalDate.of(2026, 12, 31), position = 0)
        val weight = Goal(4, 7, GoalType.MAX_WEIGHT, 102.0583, start = LocalDate.of(2026, 1, 1), position = 1)
        assertEquals(
            "version $version",
            if (withGoals) listOf(reps, weight) else emptyList(),
            goals.observeGoals().first(),
        )
        if (withGoals) {
            val sets = goals.observeGoalSets().first()
            // 80 x 8 and 85 x 6 on one day: 85 kg is the heaviest, 14 the day's reps.
            assertEquals(85.0, GoalValues.current(weight, ExerciseType.WEIGHT_AND_REPS, sets, 15)?.value)
            assertEquals(14.0, GoalValues.current(reps, ExerciseType.WEIGHT_AND_REPS, sets, 15)?.value)
            assertEquals(
                3,
                restored.database
                    .goalDao
                    .getAll()
                    .size,
            )
        }
        restored.database.exerciseDao().deleteById(7)
        assertEquals(
            "version $version",
            0,
            restored.database
                .goalDao
                .getAll()
                .size,
        )
        restored.stop()
    }

    /**
     * Plates (TLS-03, version 14). A backup from before version 14 gets the default plates of both units from the
     * migration, exactly once, and every exercise reads as "default bar". A backup at version 14 keeps its own plates
     * and bar weights and gets no second set of defaults; a plate of a unit this version does not know is left out of
     * the list instead of failing it.
     */
    @Test
    fun `a backup from before plates gets the default plates once, a later one keeps its own`() =
        runBlocking {
            for (version in plateVersion - 1..SetsmithDatabase.VERSION) {
                restoresPlates(version)
            }
        }

    private suspend fun restoresPlates(version: Int) {
        val withPlates = version >= plateVersion
        val backup =
            backupAtVersion(version) { connection ->
                if (withPlates) {
                    connection.execSQL(
                        "INSERT INTO plate (id, weight, unit, color, quantity, is_enabled, position, is_default) " +
                            "VALUES (1, 20.0, 'kg', -14776091, 4, 1, 0, 1), (2, 7.5, 'kg', -1754827, 2, 0, 1, 0), " +
                            "(3, 6.35, 'st', -1754827, 2, 1, 0, 0)",
                    )
                    connection.execSQL("UPDATE exercise SET bar_weight_kg = 15.0 WHERE id = 7")
                }
            }
        wipeAppData()
        val app = TestApp()
        assertTrue(app.backups.prepareRestore(backup.absolutePath) is RestorePreparation.Ready)
        assertTrue(app.backups.commitRestore())
        app.stop()

        val restored = TestApp()
        assertEquals(RestoreInstaller.Outcome.INSTALLED, restored.installOutcome)
        val plates = RoomPlateRepository(restored.database.plateDao, Dispatchers.IO).observePlates().first()
        val bench = restored.database.exerciseDao().getById(7)!!
        if (withPlates) {
            assertEquals(
                "version $version",
                listOf(
                    Plate(1, 20.0, UnitSystem.METRIC, -14776091, 4, isEnabled = true, position = 0, isDefault = true),
                    Plate(2, 7.5, UnitSystem.METRIC, -1754827, 2, isEnabled = false, position = 1, isDefault = false),
                ),
                plates,
            )
            assertEquals(
                3,
                restored.database.plateDao
                    .getAll()
                    .size,
            )
            assertEquals(15.0, bench.barWeightKg!!, 0.0)
        } else {
            assertEquals("version $version", DefaultPlates.all, plates.map { it.copy(id = 0) })
            assertNull(bench.barWeightKg)
        }
        restored.stop()
    }

    /**
     * The larger library (LIB-01). A restore runs the registered migrations while the backup is checked, so a backup
     * from before version 17 gets what an update gives an installed app, once: Forearms and Glutes, and the list's
     * exercises for the categories it has under those names (here its own "Legs", where an own "goblet squat" keeps
     * the list's Goblet Squat out), and nothing for the ones it lacks (no Chest: the list's chest exercises are not
     * added). A backup at version 17 is installed as it is: nothing is added, so exercises deleted before it was made
     * stay deleted.
     */
    @Test
    fun `a backup from before the larger library gets it once, a later one keeps exactly its own exercises`() =
        runBlocking {
            for (version in libraryVersion - 1..SetsmithDatabase.VERSION) {
                restoresLibrary(version)
            }
        }

    private suspend fun restoresLibrary(version: Int) {
        val backup =
            backupAtVersion(version) { connection ->
                connection.execSQL("INSERT INTO category (id, name, color, position) VALUES (4, 'Legs', -1, 1)")
                connection.execSQL(
                    "INSERT INTO exercise (id, name, category_id, type) VALUES (8, 'goblet squat', 4, 'WEIGHT_AND_REPS')",
                )
            }
        wipeAppData()
        val app = TestApp()
        assertTrue(app.backups.prepareRestore(backup.absolutePath) is RestorePreparation.Ready)
        assertTrue(app.backups.commitRestore())
        app.stop()

        val restored = TestApp()
        assertEquals(RestoreInstaller.Outcome.INSTALLED, restored.installOutcome)
        val categories = restored.database.categoryDao().observeAll().first()
        val exercises = restored.database.exerciseDao().observeAll().first()
        val perCategory = exercises.groupingBy { exercise -> categories.single { it.id == exercise.categoryId }.name }
        if (version < libraryVersion) {
            assertEquals(listOf("Forearms", "Glutes", "Legacy Chest", "Legs"), categories.map { it.name })
            // After the backup's own categories in the manual order.
            assertEquals(listOf(2, 3), categories.filter { it.name in listOf("Forearms", "Glutes") }.map { it.position })
            assertEquals(
                mapOf("Forearms" to 7, "Glutes" to 8, "Legacy Chest" to 1, "Legs" to 22),
                perCategory.eachCount(),
            )
            assertEquals(1, exercises.count { it.name.trim().equals("goblet squat", ignoreCase = true) })
        } else {
            assertEquals("version $version", listOf("Legacy Chest", "Legs"), categories.map { it.name })
            assertEquals(listOf("goblet squat", "Legacy Bench"), exercises.map { it.name })
        }
        restored.stop()
    }

    @Test
    fun `a backup with links the link rule refuses restores and keeps them as stored`() =
        runBlocking {
            // A hand-made backup: links no screen would store, put into the file's database directly (#73).
            val links =
                mapOf(
                    7L to "javascript:alert(document.cookie)",
                    8L to "intent://scan/#Intent;scheme=zxing;package=com.example;end",
                    9L to "content://com.android.contacts/contacts",
                    10L to "file:///sdcard/Download/video.mp4",
                )
            val backup =
                backupAtVersion(SetsmithDatabase.VERSION) { connection ->
                    for ((id, link) in links) {
                        if (id != 7L) {
                            connection.execSQL(
                                "INSERT INTO exercise (id, name, category_id, type) " +
                                    "VALUES ($id, 'Legacy $id', 3, 'WEIGHT_AND_REPS')",
                            )
                        }
                        connection.execSQL("UPDATE exercise SET link = '$link' WHERE id = $id")
                    }
                }
            wipeAppData()
            val app = TestApp()
            assertTrue(app.backups.prepareRestore(backup.absolutePath) is RestorePreparation.Ready)
            assertTrue(app.backups.commitRestore())
            app.stop()

            val restored = TestApp()
            assertEquals(RestoreInstaller.Outcome.INSTALLED, restored.installOutcome)
            // Neither rewritten nor dropped: the app reads each one back exactly as the file held it.
            val exercises = RoomExerciseRepository(restored.database.exerciseDao(), Dispatchers.IO)
            for ((id, link) in links) {
                assertEquals(link, exercises.getExercise(id)!!.link)
                assertFalse(link, ExerciseLink.canOpen(exercises.getExercise(id)!!.link))
            }
            assertEquals("Legacy Bench", exercises.getExercise(7)!!.name)
            restored.stop()
        }

    /**
     * A backup from before version 9 has no workout times; one from 9 on keeps both, the running one still running
     * from its stored start (LOG-10).
     */
    private suspend fun assertWorkoutTimesRestored(
        version: Int,
        database: SetsmithDatabase,
    ) {
        val times = RoomWorkoutTimeRepository(database.workoutTimeDao(), Dispatchers.IO)
        assertEquals(
            "version $version",
            if (version >= workoutTimeVersion) listOf(finished, running) else emptyList(),
            times.getWorkoutTimesBetween(LocalDate.MIN, LocalDate.MAX),
        )
        assertEquals(
            "version $version",
            if (version >= workoutTimeVersion) listOf(running) else emptyList(),
            times.observeRunningWorkoutTimes().first(),
        )
    }

    /** The workout times of the backup, from version 9 on: a finished one and a running one. */
    private fun insertWorkoutTimes(connection: SQLiteConnection) {
        for (time in listOf(finished, running)) {
            connection.execSQL(
                "INSERT INTO workout_time (date, start_utc_ms, start_offset_s, end_utc_ms, end_offset_s) " +
                    "VALUES ('${time.date}', ${time.start.instant.toEpochMilli()}, " +
                    "${time.start.offset.totalSeconds}, ${time.end?.instant?.toEpochMilli()}, " +
                    "${time.end?.offset?.totalSeconds})",
            )
        }
    }

    /**
     * A backup file whose database was created from the exported schema of [version]; [extra] writes more rows into
     * it before it is packed.
     */
    private suspend fun backupAtVersion(
        version: Int,
        wrongMarks: Boolean = false,
        extra: (SQLiteConnection) -> Unit = {},
    ): File {
        val databaseFile = folder.root.resolve("v$version.db")
        val helper =
            MigrationTestHelper(
                instrumentation = InstrumentationRegistry.getInstrumentation(),
                file = databaseFile,
                driver = AndroidSQLiteDriver(),
                databaseClass = SetsmithDatabase::class,
            )
        helper.createDatabase(version).use { connection ->
            connection.execSQL("INSERT INTO category (id, name, color) VALUES (3, 'Legacy Chest', -1)")
            connection.execSQL(
                "INSERT INTO exercise (id, name, category_id, type) VALUES (7, 'Legacy Bench', 3, 'WEIGHT_AND_REPS')",
            )
            connection.execSQL(
                "INSERT INTO workout_set (exercise_id, date, set_order, weight_kg, reps) VALUES " +
                    "(7, '$day', 1, 80, 8), (7, '$day', 2, 85, 6)",
            )
            if (version >= extrasVersion) {
                connection.execSQL(
                    "UPDATE exercise SET link = 'https://example.com/legacy', weight_increment_kg = 2.5, " +
                        "rest_seconds = 90, default_graph = 'max_weight', is_favourite = 1 WHERE id = 7",
                )
            }
            if (wrongMarks) {
                connection.execSQL(
                    "INSERT INTO workout_set (exercise_id, date, set_order, weight_kg, reps, is_personal_record) " +
                        "VALUES (7, '$day', 3, 60, 8, 1)",
                )
                connection.execSQL("UPDATE workout_set SET is_personal_record = 0 WHERE set_order = 2")
                connection.execSQL("UPDATE workout_set SET is_personal_record = 0 WHERE set_order = 1")
            }
            connection.execSQL("INSERT INTO workout_comment (date, comment) VALUES ('$day', 'Old comment')")
            if (version >= workoutTimeVersion) insertWorkoutTimes(connection)
            extra(connection)
            // Everything into the main file, so the file alone is the whole database.
            connection.execSQL("PRAGMA wal_checkpoint(TRUNCATE)")
        }
        assertEquals(version, SqliteHeader.userVersion(databaseFile))

        val manifest =
            BackupManifest(
                format = BackupRules.FORMAT,
                formatVersion = BackupRules.FORMAT_VERSION,
                schemaVersion = version,
                appVersion = "0.0.$version",
                createdAt = Instant.parse("2026-06-01T08:00:00Z"),
            )
        return folder.newFile("v$version.setsmith").also { file ->
            writeArchive(
                file,
                BackupArchive.encodeManifest(manifest),
                mapOf(
                    BackupArchive.DATABASE_ENTRY to databaseFile.readBytes(),
                    // Settings never stored: an empty settings file.
                    BackupArchive.SETTINGS_ENTRY to ByteArray(0),
                ),
            )
        }
    }
}
