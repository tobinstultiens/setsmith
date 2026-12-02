package io.github.tobinstultiens.setsmith.feature.exercises

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.tobinstultiens.setsmith.core.domain.calc.CategoryOrdering
import io.github.tobinstultiens.setsmith.core.domain.repository.CategoryRepository
import io.github.tobinstultiens.setsmith.core.domain.settings.CategoryOrder
import io.github.tobinstultiens.setsmith.core.domain.usecase.ObserveCategoriesInOrderUseCase
import io.github.tobinstultiens.setsmith.core.domain.usecase.SetCategoryOrderUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

/** Every category in the chosen order, and that order. Rows can be dragged while [order] is manual. */
data class ManageCategoriesUiState(
    val isLoading: Boolean = true,
    val order: CategoryOrder = CategoryOrder.Default,
    val categories: List<ManagedCategoryRow> = emptyList(),
) {
    val canReorder: Boolean get() = order == CategoryOrder.MANUAL
}

data class ManagedCategoryRow(
    val id: Long,
    val name: String,
    val color: Int,
)

/**
 * Lists the categories and changes their order. Order changes run one after the other, each on the stored
 * order, so a quick second drag or a mode switch during a drag is never lost or applied to a stale list.
 */
@HiltViewModel
class ManageCategoriesViewModel
    @Inject
    constructor(
        private val observeCategories: ObserveCategoriesInOrderUseCase,
        private val categories: CategoryRepository,
        private val setCategoryOrder: SetCategoryOrderUseCase,
    ) : ViewModel() {
        private val ordering = Mutex()

        val uiState: StateFlow<ManageCategoriesUiState> =
            observeCategories()
                .map { ordered ->
                    ManageCategoriesUiState(
                        isLoading = false,
                        order = ordered.order,
                        categories = ordered.categories.map { ManagedCategoryRow(it.id, it.name, it.color) },
                    )
                }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ManageCategoriesUiState())

        /** Lists the categories alphabetically or in the manual order; manual starts from the order shown. */
        fun onOrderChange(order: CategoryOrder) {
            viewModelScope.launch { ordering.withLock { setCategoryOrder(order) } }
        }

        /**
         * Stores [ids] as the manual order, in one transaction, after a drag. Ignored unless the categories are
         * ordered by hand.
         */
        fun onReorder(ids: List<Long>) {
            viewModelScope.launch {
                ordering.withLock {
                    val shown = observeCategories().first()
                    if (shown.order != CategoryOrder.MANUAL) return@withLock
                    if (ids != shown.categories.map { it.id }) categories.reorderCategories(ids)
                }
            }
        }

        /** Moves the category [id] [by] places (negative is up), for TalkBack's move actions. */
        fun onMove(
            id: Long,
            by: Int,
        ) {
            viewModelScope.launch {
                ordering.withLock {
                    val shown = observeCategories().first()
                    if (shown.order != CategoryOrder.MANUAL) return@withLock
                    val ids = shown.categories.map { it.id }
                    val from = ids.indexOf(id)
                    val moved = CategoryOrdering.move(ids, from, from + by)
                    if (moved != ids) categories.reorderCategories(moved)
                }
            }
        }
    }
