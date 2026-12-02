package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.tobinstultiens.setsmith.core.data.db.SetsmithDatabase
import io.github.tobinstultiens.setsmith.core.data.db.day
import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutCommentEntity
import io.github.tobinstultiens.setsmith.core.data.db.inMemoryDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkoutCommentDaoTest {
    private lateinit var database: SetsmithDatabase
    private lateinit var dao: WorkoutCommentDao

    @Before
    fun setUp() {
        database = inMemoryDatabase()
        dao = database.workoutCommentDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun commentIsKeptPerDateAndReplacedOnSave() =
        runTest {
            dao.upsert(WorkoutCommentEntity(day, "short on time"))
            dao.upsert(WorkoutCommentEntity(day.plusDays(1), "felt strong"))
            dao.upsert(WorkoutCommentEntity(day, "short on time, skipped legs"))

            assertEquals("short on time, skipped legs", dao.observe(day).first()?.comment)
            assertEquals("felt strong", dao.observe(day.plusDays(1)).first()?.comment)
        }

    @Test
    fun deleteRemovesOnlyThatDate() =
        runTest {
            dao.upsert(WorkoutCommentEntity(day, "short on time"))
            dao.upsert(WorkoutCommentEntity(day.plusDays(1), "felt strong"))

            dao.delete(day)

            assertNull(dao.observe(day).first())
            assertEquals("felt strong", dao.observe(day.plusDays(1)).first()?.comment)
        }
}
