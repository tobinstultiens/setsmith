package io.github.tobinstultiens.setsmith.feature.log.copy

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.tobinstultiens.setsmith.core.domain.model.ExerciseType
import io.github.tobinstultiens.setsmith.core.domain.model.SetValues
import io.github.tobinstultiens.setsmith.core.domain.model.WorkoutSet
import io.github.tobinstultiens.setsmith.core.domain.settings.UnitSystem
import io.github.tobinstultiens.setsmith.core.ui.theme.SetsmithTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** The copy screen (LOG-08) on the tick list it shares with the share review (GAP-01): same boxes, same taps. */
@Config(qualifiers = "w360dp-h800dp-xxhdpi")
@RunWith(RobolectricTestRunner::class)
class CopyWorkoutScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val day = LocalDate.of(2026, 11, 30)
    private val ticked = mutableListOf<Pair<Long, Boolean>>()
    private val toggled = mutableListOf<Long>()
    private val opened = mutableListOf<Long>()

    private fun set(
        id: Long,
        weightKg: Double,
    ) = CopySetUi(
        number = id.toInt(),
        logged = WorkoutSet(id = id, exerciseId = 1, date = day, weightKg = weightKg, reps = 5),
        values = SetValues(weightKg = weightKg, reps = 5),
        isTicked = true,
        isChanged = id == 2L,
    )

    @Test
    fun `the sets are listed in columns with a box each, the exercise box toggles, a tap on the row edits`() {
        composeRule.setContent {
            SetsmithTheme {
                CopyWorkoutScreen(
                    state =
                        CopyWorkoutUiState(
                            source = day,
                            target = day.plusDays(2),
                            isLoading = false,
                            exercises =
                                listOf(
                                    CopyExerciseUi(
                                        1,
                                        "Bench Press",
                                        ExerciseType.WEIGHT_AND_REPS,
                                        UnitSystem.METRIC,
                                        listOf(set(1, 100.0), set(2, 102.5)),
                                    ),
                                ),
                        ),
                    actions =
                        CopyWorkoutActions(
                            onSetTickChange = { id, on -> ticked += id to on },
                            onExerciseTickToggle = { toggled += it },
                            onSetClick = { opened += it },
                        ),
                )
            }
        }

        composeRule.onNodeWithText("Bench Press").assertExists()
        composeRule.onNodeWithText("102.5").assertExists()
        composeRule.onNodeWithText("Changed for the copy").assertExists()
        composeRule.onNodeWithContentDescription("Copy Bench Press", substring = true).assertIsOn().performClick()
        composeRule.onNodeWithContentDescription("Copy set 2").performClick()
        composeRule.onNodeWithText("102.5").performClick()

        assertEquals(listOf(1L), toggled)
        assertEquals(listOf(2L to false), ticked)
        assertEquals(listOf(2L), opened)
    }
}
