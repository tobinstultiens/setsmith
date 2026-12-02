package io.github.tobinstultiens.setsmith.core.domain.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CommentTextTest {
    @Test
    fun `surrounding whitespace is removed`() {
        assertEquals("felt easy", CommentText.normalize("  felt easy \n"))
    }

    @Test
    fun `empty and blank text mean no comment`() {
        assertNull(CommentText.normalize(""))
        assertNull(CommentText.normalize("   "))
        assertNull(CommentText.normalize(" \n\t \n"))
    }

    @Test
    fun `line breaks and spaces inside the text are kept`() {
        assertEquals("first line\n\nsecond  line", CommentText.normalize("\nfirst line\n\nsecond  line\n"))
    }

    @Test
    fun `text is plain, so links and markup are stored as typed`() {
        val text = "see https://example.org *bold* <b>x</b>"
        assertEquals(text, CommentText.normalize(text))
    }

    @Test
    fun `text of exactly the maximum length is kept`() {
        val text = "a".repeat(CommentText.MAX_LENGTH)
        assertEquals(text, CommentText.normalize(text))
    }

    @Test
    fun `longer text is cut to the maximum length`() {
        val longer = "a".repeat(CommentText.MAX_LENGTH + 50)
        assertEquals("a".repeat(CommentText.MAX_LENGTH), CommentText.normalize(longer))
    }

    @Test
    fun `cutting never leaves trailing whitespace`() {
        val text = "a".repeat(CommentText.MAX_LENGTH - 1) + " " + "b".repeat(10)
        assertEquals("a".repeat(CommentText.MAX_LENGTH - 1), CommentText.normalize(text))
    }

    @Test
    fun `a field is limited without trimming what is being typed`() {
        assertEquals("  hello ", CommentText.limit("  hello "))
        assertEquals(CommentText.MAX_LENGTH, CommentText.limit("a".repeat(CommentText.MAX_LENGTH + 1)).length)
    }
}
