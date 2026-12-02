package io.github.tobinstultiens.setsmith.core.domain.calc

/**
 * The rule for the text of a set comment or a workout comment: surrounding whitespace is removed, line breaks inside
 * the text are kept, at most [MAX_LENGTH] characters are stored, and a text with nothing left means "no comment".
 */
object CommentText {
    /** The longest comment that is stored, in characters. Longer input is cut off. */
    const val MAX_LENGTH = 1000

    /** [raw] as it is stored, or null when it is empty or blank and so means no comment. */
    fun normalize(raw: String): String? =
        raw
            .trim()
            .take(MAX_LENGTH)
            .trimEnd()
            .ifEmpty { null }

    /** [raw] cut to [MAX_LENGTH] characters, for a field the user is still typing in. Nothing is trimmed. */
    fun limit(raw: String): String = raw.take(MAX_LENGTH)
}
