package io.github.tobinstultiens.setsmith.core.data.db

import androidx.room3.ColumnTypeConverters
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteDriver
import io.github.tobinstultiens.setsmith.core.data.db.dao.CategoryDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.ExerciseDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.MeasurementDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.MeasurementEntryDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.RoutineDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.WorkoutCommentDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.WorkoutSetDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.WorkoutTransferDao
import io.github.tobinstultiens.setsmith.core.data.db.entity.CategoryEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.ExerciseEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.MeasurementEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.MeasurementEntryEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.RoutineDayEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.RoutineEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.RoutineExerciseEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutCommentEntity
import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutSetEntity
import io.github.tobinstultiens.setsmith.core.data.db.migration.ALL_MIGRATIONS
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

    abstract fun routineDao(): RoutineDao

    companion object {
        const val VERSION = 6
        const val FILE_NAME = "setsmith.db"
    }
}

/**
 * The configuration every [SetsmithDatabase] gets, in the app and in tests alike: the driver,
 * the migrations and the one-time seed.
 */
internal fun RoomDatabase.Builder<SetsmithDatabase>.applySetsmithConfiguration(
    driver: SQLiteDriver,
): RoomDatabase.Builder<SetsmithDatabase> =
    setDriver(driver)
        .apply { ALL_MIGRATIONS.forEach { addMigrations(it) } }
        .addCallback(SeedCallback())
