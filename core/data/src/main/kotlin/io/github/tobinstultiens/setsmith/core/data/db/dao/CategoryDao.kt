package io.github.tobinstultiens.setsmith.core.data.db.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
import io.github.tobinstultiens.setsmith.core.data.db.entity.CategoryEntity
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryRules
import io.github.tobinstultiens.setsmith.core.domain.repository.CategoryNameTakenException
import kotlinx.coroutines.flow.Flow

/** What a category holds: its exercises, the sets logged for them and their goals, counted at one moment. */
internal data class CategoryContentsRow(
    val exerciseCount: Int,
    val setCount: Int,
    val goalCount: Int = 0,
)

/**
 * Categories. The writes the app makes ([insertAtEnd], [rename], [reorder], [deleteIfContentsAre]) each run in
 * one write transaction; Room runs write transactions one at a time, so what such a method reads cannot change
 * before it writes.
 */
@Dao
internal interface CategoryDao {
    @Query("SELECT * FROM category ORDER BY name COLLATE NOCASE, id")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM category WHERE id = :id")
    suspend fun getById(id: Long): CategoryEntity?

    @Query("SELECT name FROM category WHERE id != :id")
    suspend fun namesExcept(id: Long): List<String>

    @Query("SELECT MAX(position) FROM category")
    suspend fun lastPosition(): Int?

    /** Stores [category] as it is, position included. The app uses [insertAtEnd]. */
    @Insert
    suspend fun insert(category: CategoryEntity): Long

    /** Replaces the whole row, position included. The app uses [rename] and [reorder]. */
    @Update
    suspend fun update(category: CategoryEntity)

    @Query("UPDATE category SET name = :name, color = :color WHERE id = :id")
    suspend fun setNameAndColor(
        id: Long,
        name: String,
        color: Int,
    )

    @Query("UPDATE category SET position = :position WHERE id = :id")
    suspend fun setPosition(
        id: Long,
        position: Int,
    )

    /**
     * How many exercises the category [id] has and how many sets and goals they have, in one statement so
     * the numbers describe the same moment; null if there is no such category. Sets are counted as everywhere
     * (EFF-01, [COUNTED_SET]): done sets, a set with its drops once.
     */
    @Query(
        """
        SELECT
            (SELECT COUNT(*) FROM exercise WHERE category_id = :id) AS exerciseCount,
            (SELECT COUNT(*) FROM workout_set
                WHERE exercise_id IN (SELECT id FROM exercise WHERE category_id = :id) AND $COUNTED_SET) AS setCount,
            (SELECT COUNT(*) FROM goal
                WHERE exercise_id IN (SELECT id FROM exercise WHERE category_id = :id)) AS goalCount
        FROM category WHERE id = :id
        """,
    )
    suspend fun contentsOf(id: Long): CategoryContentsRow?

    /** Also deletes the category's exercises and their sets, through the foreign keys. */
    @Query("DELETE FROM category WHERE id = :id")
    suspend fun deleteById(id: Long)

    /**
     * Stores [category] after all others in the manual order and returns its id, unless another category has
     * the same name ignoring case. Ids start at 1, so `namesExcept(0)` is every name.
     *
     * @throws CategoryNameTakenException if the name is taken; nothing is stored.
     */
    @Transaction
    suspend fun insertAtEnd(category: CategoryEntity): Long {
        if (CategoryRules.isNameTaken(category.name, namesExcept(id = 0))) {
            throw CategoryNameTakenException(category.name)
        }
        return insert(category.copy(id = 0, position = (lastPosition() ?: -1) + 1))
    }

    /**
     * Gives the category [id] a new [name] and [color], keeping its position, unless another category has the
     * same name ignoring case.
     *
     * @throws CategoryNameTakenException if the name is taken; nothing is changed.
     */
    @Transaction
    suspend fun rename(
        id: Long,
        name: String,
        color: Int,
    ) {
        if (CategoryRules.isNameTaken(name, namesExcept(id))) throw CategoryNameTakenException(name)
        setNameAndColor(id, name, color)
    }

    /** Gives the categories in [ids] the positions 0, 1, 2, ... in list order. */
    @Transaction
    suspend fun reorder(ids: List<Long>) {
        ids.forEachIndexed { index, id -> setPosition(id, index) }
    }

    /**
     * Deletes the category [id], and through the foreign keys its exercises and their sets, if it holds exactly
     * [confirmed]. Counting and deleting are one transaction, so the rows removed are the rows counted.
     *
     * @return what the category held when this ran: equal to [confirmed] if it was deleted, different if it was
     * kept because it changed; null if there is no such category.
     */
    @Transaction
    suspend fun deleteIfContentsAre(
        id: Long,
        confirmed: CategoryContentsRow,
    ): CategoryContentsRow? {
        val current = contentsOf(id)
        if (current == confirmed) deleteById(id)
        return current
    }
}
