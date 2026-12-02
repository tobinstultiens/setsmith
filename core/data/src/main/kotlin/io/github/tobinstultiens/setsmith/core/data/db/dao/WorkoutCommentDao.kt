package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import io.github.tobinstultiens.setsmith.core.data.db.entity.WorkoutCommentEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
internal interface WorkoutCommentDao {
    @Query("SELECT * FROM workout_comment WHERE date = :date")
    fun observe(date: LocalDate): Flow<WorkoutCommentEntity?>

    /** The comments from [from] to [to], both included. Dates are stored as ISO text, which sorts by date. */
    @Query("SELECT * FROM workout_comment WHERE date BETWEEN :from AND :to ORDER BY date")
    suspend fun getBetween(
        from: LocalDate,
        to: LocalDate,
    ): List<WorkoutCommentEntity>

    @Upsert
    suspend fun upsert(comment: WorkoutCommentEntity)

    @Query("DELETE FROM workout_comment WHERE date = :date")
    suspend fun delete(date: LocalDate)
}
