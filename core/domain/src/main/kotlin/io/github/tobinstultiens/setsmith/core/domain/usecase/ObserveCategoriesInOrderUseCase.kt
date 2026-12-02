package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryOrdering
import io.github.tobinstultiens.setsmith.core.domain.model.Category
import io.github.tobinstultiens.setsmith.core.domain.repository.CategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

/** The categories in the order the user chose, and that choice. */
data class OrderedCategories(
    val order: CategoryOrder,
    val categories: List<Category>,
)

/**
 * All categories in the stored [CategoryOrder] ([CategoryOrdering.sorted]); emits again when a category or the
 * choice changes. Every list of categories the user sees comes from here, so they all follow the same order.
 */
class ObserveCategoriesInOrderUseCase
    @Inject
    constructor(
        private val categories: CategoryRepository,
        private val settings: SettingsRepository,
    ) {
        operator fun invoke(): Flow<OrderedCategories> =
            combine(categories.observeCategories(), settings.categoryOrder) { all, order ->
                OrderedCategories(order, CategoryOrdering.sorted(all, order))
            }
    }
