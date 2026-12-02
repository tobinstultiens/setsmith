package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.data.db.dao.WorkoutSetDao
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseWorkout
import io.github.tobinstultiens.setsmith.core.domain.repository.ExerciseHistoryRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject

internal class RoomExerciseHistoryRepository
    @Inject
    constructor(
        private val setDao: WorkoutSetDao,
        @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : ExerciseHistoryRepository {
        override suspend fun getHistoryPage(
            exerciseId: Long,
            before: LocalDate?,
            limit: Int,
        ): List<ExerciseWorkout> =
            withContext(ioDispatcher) {
                // ISO dates sort as text, so a date after every real one stands for "no cursor".
                val cursor = before ?: NO_CURSOR
                ExerciseWorkout.group(setDao.getHistoryPage(exerciseId, cursor, limit).map { it.toDomain() })
            }

        private companion object {
            val NO_CURSOR: LocalDate = LocalDate.of(9999, 12, 31)
        }
    }
