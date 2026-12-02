package io.github.tobinstultiens.setsmith.core.domain.usecase

import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryOrdering
import io.github.tobinstultiens.setsmith.core.domain.repository.CategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import io.github.tobinstultiens.setsmith.core.domain.settings.SettingsRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Stores how categories are ordered. Switching to [CategoryOrder.MANUAL] starts from the order shown until then:
 * the categories first get the positions of that order (one transaction), then the choice is stored. If the
 * second write never happens the list still shows the previous order, so nothing visible is half done.
 */
class SetCategoryOrderUseCase
    @Inject
    constructor(
        private val categories: CategoryRepository,
        private val settings: SettingsRepository,
    ) {
        suspend operator fun invoke(order: CategoryOrder) {
            val current = settings.categoryOrder.first()
            if (order == current) return
            if (order == CategoryOrder.MANUAL) {
                val shown = CategoryOrdering.sorted(categories.observeCategories().first(), current)
                categories.reorderCategories(shown.map { it.id })
            }
            settings.setCategoryOrder(order)
        }
    }
