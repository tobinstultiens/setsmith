package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.data.db.dao.CategoryDao
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.model.CategoryContents
import io.github.tobinstultiens.setsmith.core.domain.model.CategoryDeletion
import io.github.tobinstultiens.setsmith.core.domain.repository.CategoryRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject

internal class RoomCategoryRepository
    @Inject
    constructor(
        private val dao: CategoryDao,
        @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    ) : CategoryRepository {
        override fun observeCategories(): Flow<List<Category>> =
            dao
                .observeAll()
                .map { entities -> entities.map { it.toDomain() } }
                .flowOn(ioDispatcher)

        override suspend fun getCategory(id: Long): Category? =
            withContext(ioDispatcher) {
                dao.getById(id)?.toDomain()
            }

        override suspend fun addCategory(category: Category): Long =
            withContext(ioDispatcher) {
                dao.insertAtEnd(category.toEntity())
            }

        override suspend fun updateCategory(category: Category) =
            withContext(ioDispatcher) {
                dao.rename(category.id, category.name, category.color)
            }

        override suspend fun reorderCategories(ids: List<Long>) =
            withContext(ioDispatcher) {
                dao.reorder(ids)
            }

        override suspend fun getCategoryContents(id: Long): CategoryContents? =
            withContext(ioDispatcher) {
                dao.contentsOf(id)?.toDomain()
            }

        override suspend fun deleteCategory(
            id: Long,
            confirmed: CategoryContents,
        ): CategoryDeletion =
            withContext(ioDispatcher) {
                val current = dao.deleteIfContentsAre(id, confirmed.toRow())?.toDomain()
                when (current) {
                    null -> CategoryDeletion.NotFound
                    confirmed -> CategoryDeletion.Deleted(current)
                    else -> CategoryDeletion.Changed(current)
                }
            }
    }
