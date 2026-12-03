package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.dao.WorkoutSetDao
import io.github.tobinstultiens.setsmith.core.data.db.marksAreCurrent
import io.github.tobinstultiens.setsmith.core.data.db.rebuildAndStampMarks
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordMarkRepository
import io.github.tobinstultiens.setsmith.core.domain.repository.RecordRule
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

internal class RoomRecordMarkRepository
    @Inject
    constructor(
        private val dao: WorkoutSetDao,
        private val database: SetsmithDatabase,
        @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : RecordMarkRepository {
        override suspend fun rebuildMarks(
            exerciseId: Long,
            rule: RecordRule,
        ) {
            withContext(ioDispatcher) { dao.rebuildMarks(exerciseId, rule) }
        }

        override suspend fun rebuildAllMarks(rule: RecordRule): Int =
            withContext(ioDispatcher) { dao.rebuildAllMarks(rule) }

        override suspend fun rebuildAllMarksIfStale(rule: RecordRule): Boolean =
            withContext(ioDispatcher) {
                if (database.marksAreCurrent()) {
                    false
                } else {
                    database.rebuildAndStampMarks(rule)
                    true
                }
            }
    }
