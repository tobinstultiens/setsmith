package io.github.tobinstultiens.setsmith.core.ui.component

import androidx.compose.ui.text.input.KeyboardCapitalization
import org.junit.Assert.assertEquals
import org.junit.Test

/** The named keyboard options of the free-text fields (#192): one capitalisation each. */
class TextKeyboardTest {
    @Test
    fun `an exercise name capitalises every word`() {
        assertEquals(KeyboardCapitalization.Words, TextKeyboard.ExerciseName.capitalization)
    }

    @Test
    fun `other free text capitalises sentences`() {
        assertEquals(KeyboardCapitalization.Sentences, TextKeyboard.FreeText.capitalization)
    }
}
