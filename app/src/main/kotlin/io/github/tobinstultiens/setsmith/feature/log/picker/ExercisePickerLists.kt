package io.github.tobinstultiens.setsmith.feature.log.picker

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import io.github.tobinstultiens.setsmith.R
import io.github.tobinstultiens.setsmith.core.ui.component.CategoryMarker
import io.github.tobinstultiens.setsmith.core.ui.component.SectionHeader
import io.github.tobinstultiens.setsmith.core.ui.theme.Spacing

/** Test tags of a category's row (48 dp, one touch target) and of its colour dot. */
internal fun categoryRowTag(categoryId: Long) = "picker-category-row-$categoryId"

internal fun categoryMarkerTag(categoryId: Long) = "picker-category-marker-$categoryId"

/** The category list, below a "Favourites" section when at least one exercise is starred (EXR-03). */
@Composable
internal fun CategoryList(
    state: ExercisePickerUiState,
    onCategoryClick: (Long) -> Unit,
    rowActions: PickerRowActions,
) {
    if (state.categories.isEmpty() && state.favourites.isEmpty()) {
        EmptyMessage(stringResource(R.string.picker_no_categories))
        return
    }
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        if (state.favourites.isNotEmpty()) {
            item(key = "favourites") { SectionHeader(stringResource(R.string.picker_favourites)) }
            items(state.favourites, key = { "favourite-${it.id}" }) { exercise ->
                ExerciseRow(exercise, state.showUsage, rowActions)
            }
        }
        item(key = "header") { SectionHeader(stringResource(R.string.picker_categories)) }
        items(state.categories, key = { it.id }) { category ->
            PickerRow(
                onClick = { onCategoryClick(category.id) },
                modifier = Modifier.testTag(categoryRowTag(category.id)),
            ) {
                CategoryMarker(
                    color = Color(category.color),
                    modifier = Modifier.testTag(categoryMarkerTag(category.id)),
                )
                Text(
                    text = category.name,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                CategoryCount(category.count)
            }
        }
    }
}

/**
 * The number at the end of a category row (EQP-03): how many of its exercises the chosen chips accept, in small
 * tabular figures. TalkBack reads it with the row's name as "Chest, 21 exercises".
 */
@Composable
private fun CategoryCount(count: Int) {
    val spoken = pluralStringResource(R.plurals.picker_category_count, count, count)
    Text(
        text = count.toString(),
        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        modifier = Modifier.clearAndSetSemantics { text = AnnotatedString(spoken) },
    )
}

@Composable
internal fun ExerciseList(
    header: String,
    emptyText: String,
    exercises: List<PickerExerciseUi>,
    showUsage: Boolean,
    rowActions: PickerRowActions,
) {
    if (exercises.isEmpty()) {
        EmptyMessage(emptyText)
        return
    }
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item(key = "header") { SectionHeader(header) }
        items(exercises, key = { it.id }) { exercise -> ExerciseRow(exercise, showUsage, rowActions) }
    }
}

@Composable
private fun EmptyMessage(text: String) {
    Box(modifier = Modifier.fillMaxSize().padding(Spacing.Lg), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
