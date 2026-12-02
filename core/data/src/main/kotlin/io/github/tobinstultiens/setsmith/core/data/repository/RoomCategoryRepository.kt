package io.github.tobinstultiens.setsmith.core.data.repository

import io.github.tobinstultiens.setsmith.core.data.db.dao.CategoryDao
import io.github.tobinstultiens.setsmith.core.domain.di.IoDispatcher
import io.github.tobinstultiens.setsmith.core.domain.model.Category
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
                dao.insert(category.toEntity().copy(id = 0))
            }

        override suspend fun updateCategory(category: Category) =
            withContext(ioDispatcher) {
                dao.update(category.toEntity())
            }

        override suspend fun deleteCategory(id: Long) =
            withContext(ioDispatcher) {
                dao.deleteById(id)
            }
    }
