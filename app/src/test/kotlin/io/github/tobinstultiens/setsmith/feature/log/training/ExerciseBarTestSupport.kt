package io.github.tobinstultiens.setsmith.feature.log.training

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.performClick

/** What the title button of the training screen's top bar offers as its action (TalkBack: "double tap to ..."). */
const val SHOW_EXERCISES_LABEL = "show today's exercises"

/** The title button of the training screen's top bar: the exercise's name and caret, which opens the day's list. */
val isTitleButton: SemanticsMatcher =
    SemanticsMatcher("is the title button that shows today's exercises") { node: SemanticsNode ->
        node.config.getOrNull(SemanticsActions.OnClick)?.label == SHOW_EXERCISES_LABEL
    }

fun ComposeTestRule.titleButton(): SemanticsNodeInteraction = onNode(isTitleButton)

/** Opens the list of the day's exercises with the title of the top bar. */
fun ComposeTestRule.openExerciseList() {
    titleButton().performClick()
}
