package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Update
import io.github.tobinstultiens.setsmith.core.data.db.entity.ExerciseEntity
import kotlinx.coroutines.flow.Flow

@Dao
internal interface ExerciseDao {
    @Query("SELECT * FROM exercise ORDER BY name COLLATE NOCASE, id")
    fun observeAll(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercise WHERE category_id = :categoryId ORDER BY name COLLATE NOCASE, id")
    fun observeByCategory(categoryId: Long): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercise WHERE id = :id")
    suspend fun getById(id: Long): ExerciseEntity?

    @Insert
    suspend fun insert(exercise: ExerciseEntity): Long

    @Update
    suspend fun update(exercise: ExerciseEntity)

    /** Also deletes the exercise's sets, through the foreign key. */
    @Query("DELETE FROM exercise WHERE id = :id")
    suspend fun deleteById(id: Long)
}
