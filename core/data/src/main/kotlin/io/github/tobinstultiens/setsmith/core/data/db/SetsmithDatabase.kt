package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.ColumnTypeConverters
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.execSQL
import io.github.tobinstultiens.setsmith.core.data.db.dao.CategoryDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.ExerciseDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.GoalDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.MeasurementDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.MeasurementEntryDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.PlateDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.RoutineDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.SupersetDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.WorkoutCommentDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.WorkoutSetDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.WorkoutTimeDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.WorkoutTransferDao
import io.github.tobinstultiens.setsmith.core.data.db.entity.CategoryEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.ExerciseEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.GoalEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.MeasurementEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.MeasurementEntryEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.PlateEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.PredefinedSetEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.RoutineDayEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.RoutineEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.RoutineExerciseEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.RoutineSupersetEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.RoutineSupersetExerciseEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.SupersetEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.SupersetExerciseEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutCommentEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutSetEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutTimeEntity
import io.github.tobinstultiens.setsmith.core.data.db.migration.ALL_MIGRATIONS
import io.github.tobinstultiens.setsmith.core.data.db.migration.SupersetTriggers
import io.github.tobinstultiens.setsmith.core.data.db.seed.SeedCallback

@Database(
    entities = [
        CategoryEntity::class,
        ExerciseEntity::class,
        WorkoutSetEntity::class,
        WorkoutCommentEntity::class,
        MeasurementEntity::class,
        MeasurementEntryEntity::class,
        RoutineEntity::class,
        RoutineDayEntity::class,
        RoutineExerciseEntity::class,
        SupersetEntity::class,
        SupersetExerciseEntity::class,
        WorkoutTimeEntity::class,
        PredefinedSetEntity::class,
        RoutineSupersetEntity::class,
        RoutineSupersetExerciseEntity::class,
        GoalEntity::class,
        PlateEntity::class,
    ],
    version = SetsmithDatabase.VERSION,
    exportSchema = true,
)
@ColumnTypeConverters(Converters::class)
internal abstract class SetsmithDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao

    abstract fun exerciseDao(): ExerciseDao

    abstract fun workoutSetDao(): WorkoutSetDao

    abstract fun workoutCommentDao(): WorkoutCommentDao

    /** Copying and moving a day's workout (LOG-08); a DAO of its own, no tables of its own. */
    abstract fun workoutTransferDao(): WorkoutTransferDao

    abstract fun measurementDao(): MeasurementDao

    abstract fun measurementEntryDao(): MeasurementEntryDao

    /** Routines, their days and exercises, and the exercises' predefined sets (RTN-01, RTN-02). */
    abstract fun routineDao(): RoutineDao

    /** Supersets of the logged workouts (LOG-11). */
    abstract fun supersetDao(): SupersetDao

    /** The workout time of each day (LOG-10). */
    abstract fun workoutTimeDao(): WorkoutTimeDao

    /**
     * Exercise goals (PRG-07). A property, which Room accepts like a getter, so the class stays below detekt's
     * function count without a suppression.
     */
    abstract val goalDao: GoalDao

    /** The plates of the plate calculator (TLS-03); a property like [goalDao], for the same reason. */
    abstract val plateDao: PlateDao

    companion object {
        const val VERSION = 17
        const val FILE_NAME = "setsmith.db"
    }
}

/**
 * The configuration every [SetsmithDatabase] gets, in the app and in tests alike: the driver,
 * the migrations, the triggers a new database is created with, and the one-time seed.
 */
internal fun RoomDatabase.Builder<SetsmithDatabase>.applySetsmithConfiguration(
    driver: SQLiteDriver,
): RoomDatabase.Builder<SetsmithDatabase> =
    setDriver(driver)
        .apply { ALL_MIGRATIONS.forEach { addMigrations(it) } }
        .addCallback(TriggerCallback())
        .addCallback(SeedCallback())

/**
 * Creates the triggers of the current schema ([SupersetTriggers]) when the database is opened and they are not there:
 * on a new installation, where Room creates only tables and indices from the entities, so it ends with the same
 * schema as an upgraded one (whose migration created them); and on a database of the current version that lacks them
 * (a backup file not written by this app), so the rules they keep hold on every database the app uses. Each statement
 * is `CREATE TRIGGER IF NOT EXISTS`, so an open of a complete database changes nothing.
 */
internal class TriggerCallback : RoomDatabase.Callback() {
    override suspend fun onOpen(connection: SQLiteConnection) {
        SupersetTriggers.current.forEach { connection.execSQL(it) }
    }
}
