package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization

/**
 * What the on-screen keyboard proposes in the app's free-text fields: one place, so a field says which kind of text
 * it holds and does not pick a capitalisation itself (the style guide's "Text fields" rule). It only sets what the
 * keyboard offers; the user can still type lower case and stored text is never changed. Add what a field needs on
 * top with `copy`, for example `TextKeyboard.FreeText.copy(imeAction = ImeAction.Done)`.
 */
object TextKeyboard {
    /** The name of an exercise: the first letter of every word ("Barbell Bench Press"). */
    val ExerciseName = KeyboardOptions(capitalization = KeyboardCapitalization.Words)

    /**
     * Every other free text (the names of a category, routine, day, superset or measurement, notes, comments): the
     * first letter of the first word and of each sentence.
     */
    val FreeText = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
}
