package io.github.tobinstultiens.setsmith.core.domain.export

/**
 * CSV in the form RFC 4180 describes: fields separated by commas, records ended by CRLF, a field quoted when it
 * holds a comma, a double quote, a carriage return or a line feed (quotes inside are doubled).
 *
 * One addition: a field with a space or tab at either end is quoted too, so no reader is tempted to trim it.
 */
object Csv {
    const val LINE_END = "\r\n"

    private val formulaStarts = charArrayOf('=', '+', '-', '@', '\t', '\r')

    /** [field] as it is written: in quotes when it needs them, unchanged otherwise. */
    fun field(field: String): String = if (needsQuotes(field)) "\"" + field.replace("\"", "\"\"") + "\"" else field

    /** Writes one record, with its line end, to [out]. */
    fun writeRecord(
        out: Appendable,
        fields: List<String>,
    ) {
        fields.forEachIndexed { index, value ->
            if (index > 0) out.append(',')
            out.append(field(value))
        }
        out.append(LINE_END)
    }

    private fun needsQuotes(field: String): Boolean =
        field.any { it == ',' || it == '"' || it == '\r' || it == '\n' } ||
            field.startsWith(' ') ||
            field.endsWith(' ') ||
            field.startsWith('\t') ||
            field.endsWith('\t')

    /**
     * Text for a text column. A spreadsheet runs a cell that starts with `=`, `+`, `-` or `@` (or a tab or
     * carriage return) as a formula, so such text gets a single quote in front, the usual defence. Used for names
     * and comments only, never for numbers, where a leading minus is a real sign.
     */
    fun text(value: String): String = if (value.isNotEmpty() && value[0] in formulaStarts) "'" + value else value
}
