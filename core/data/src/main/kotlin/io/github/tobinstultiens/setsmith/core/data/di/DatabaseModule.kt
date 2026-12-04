package io.github.tobinstultiens.setsmith.core.data.di

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.tobinstultiens.setsmith.core.data.backup.AppProcess
import io.github.tobinstultiens.setsmith.core.data.backup.RestoreInstaller
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.applySetsmithConfiguration
import io.github.tobinstultiens.setsmith.core.data.db.dao.CategoryDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.ExerciseDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.PredefinedSetDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.RoutineDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.RoutineSupersetDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.WorkoutCommentDao
import io.github.tobinstultiens.setsmith.core.data.db.dao.WorkoutSetDao
import io.github.tobinstultiens.setsmith.core.data.repository.BackupSchedulingExerciseRepository
import io.github.tobinstultiens.setsmith.core.data.repository.BackupSchedulingHistoryDeletionRepository
import io.github.tobinstultiens.setsmith.core.data.repository.BackupSchedulingWorkoutRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomCategoryRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomExerciseRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomHistoryDeletionRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomPredefinedSetRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomRecordMarkRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomRoutineRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomRoutineSupersetRepository
import io.github.tobinstultiens.setsmith.core.data.repository.RoomWorkoutRepository
import io.github.tobinstultiens.setsmith.core.domain.backup.AutomaticBackupScheduler
import io.github.tobinstultiens.setsmith.core.domain.repository.CategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseHistoryRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.HistoryDeletionRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.PredefinedSetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordMarkRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineDayRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineExerciseRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RoutineSupersetRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRangeRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.WorkoutRepository
import javax.inject.Singleton

/** The Room database, its DAOs, and the Room implementations of the domain repositories. */
@Module
@InstallIn(SingletonComponent::class)
internal abstract class DatabaseModule {
    @Binds
    abstract fun bindCategoryRepository(repository: RoomCategoryRepository): CategoryRepository

    @Binds
    abstract fun bindExerciseHistoryRepository(repository: RoomExerciseHistoryRepository): ExerciseHistoryRepository

    /** The calendar's range reads; reads never change the data, so they skip the backup wrapper. */
    @Binds
    abstract fun bindWorkoutRangeRepository(repository: RoomWorkoutRepository): WorkoutRangeRepository

    // Routines (RTN-01): one implementation for the three interfaces. Routine changes are not part of the workout
    // log, so they do not reschedule the automatic backup; the next backup includes them.
    @Binds
    abstract fun bindRoutineRepository(repository: RoomRoutineRepository): RoutineRepository

    @Binds
    abstract fun bindRoutineDayRepository(repository: RoomRoutineRepository): RoutineDayRepository

    @Binds
    abstract fun bindRoutineExerciseRepository(repository: RoomRoutineRepository): RoutineExerciseRepository

    /** The predefined sets of routine exercises (RTN-02) are routine data too: no backup reschedule, as above. */
    @Binds
    abstract fun bindPredefinedSetRepository(repository: RoomPredefinedSetRepository): PredefinedSetRepository

    /** The supersets of routine days (RTN-03) are routine data too: no backup reschedule, as above. */
    @Binds
    abstract fun bindRoutineSupersetRepository(repository: RoomRoutineSupersetRepository): RoutineSupersetRepository

    /** Marks are derived data, rebuilt after the set change that was already scheduled for backup. */
    @Binds
    abstract fun bindRecordMarkRepository(repository: RoomRecordMarkRepository): RecordMarkRepository

    companion object {
        /** Every change to the logged workouts reschedules the automatic backup (DAT-02). */
        @Provides
        fun provideWorkoutRepository(
            repository: RoomWorkoutRepository,
            scheduler: AutomaticBackupScheduler,
        ): WorkoutRepository = BackupSchedulingWorkoutRepository(repository, scheduler)

        /** Exercise management rewrites logged sets too, so its writes reschedule the backup as well. */
        @Provides
        fun provideExerciseRepository(
            repository: RoomExerciseRepository,
            scheduler: AutomaticBackupScheduler,
        ): ExerciseRepository = BackupSchedulingExerciseRepository(repository, scheduler)

        /** A bulk delete of workout history (DAT-04) is a change to logged sets, so it reschedules the backup too. */
        @Provides
        fun provideHistoryDeletionRepository(
            repository: RoomHistoryDeletionRepository,
            scheduler: AutomaticBackupScheduler,
        ): HistoryDeletionRepository = BackupSchedulingHistoryDeletionRepository(repository, scheduler)

        @Provides
        @Singleton
        fun provideDatabase(
            @ApplicationContext context: Context,
            restoreInstaller: RestoreInstaller,
        ): SetsmithDatabase {
            AppProcess.requireDataProcess()
            // A committed restore replaces the database file before anything opens it (DAT-01).
            restoreInstaller.installPendingRestore()
            return Room
                .databaseBuilder(context, SetsmithDatabase::class.java, SetsmithDatabase.FILE_NAME)
                .applySetsmithConfiguration(BundledSQLiteDriver())
                .build()
        }

        @Provides
        fun provideCategoryDao(database: SetsmithDatabase): CategoryDao = database.categoryDao()

        @Provides
        fun provideExerciseDao(database: SetsmithDatabase): ExerciseDao = database.exerciseDao()

        @Provides
        fun provideWorkoutSetDao(database: SetsmithDatabase): WorkoutSetDao = database.workoutSetDao()

        @Provides
        fun provideRoutineDao(database: SetsmithDatabase): RoutineDao = database.routineDao()

        @Provides
        fun providePredefinedSetDao(database: SetsmithDatabase): PredefinedSetDao = database.routineDao()

        @Provides
        fun provideRoutineSupersetDao(database: SetsmithDatabase): RoutineSupersetDao = database.routineDao()

        @Provides
        fun provideWorkoutCommentDao(database: SetsmithDatabase): WorkoutCommentDao = database.workoutCommentDao()
    }
}
