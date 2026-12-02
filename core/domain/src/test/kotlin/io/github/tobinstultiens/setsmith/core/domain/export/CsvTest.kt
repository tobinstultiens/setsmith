package io.github.tobinstultiens.setsmith.core.domain.export

import org.junit.Assert.assertEquals
import org.junit.Test

class CsvTest {
    @Test
    fun `plain text is not quoted`() {
        assertEquals("Bench Press", Csv.field("Bench Press"))
        assertEquals("", Csv.field(""))
    }

    @Test
    fun `a comma, a double quote and line breaks quote the field, quotes are doubled`() {
        assertEquals("\"a,b\"", Csv.field("a,b"))
        assertEquals("\"say \"\"hi\"\"\"", Csv.field("say \"hi\""))
        assertEquals("\"two\nlines\"", Csv.field("two\nlines"))
        assertEquals("\"two\r\nlines\"", Csv.field("two\r\nlines"))
        assertEquals("\"a\rb\"", Csv.field("a\rb"))
        assertEquals("\"\"\"\"", Csv.field("\""))
    }

    @Test
    fun `leading and trailing spaces are kept by quoting`() {
        assertEquals("\" x\"", Csv.field(" x"))
        assertEquals("\"x \"", Csv.field("x "))
        assertEquals("\" \"", Csv.field(" "))
        assertEquals("a b", Csv.field("a b"))
    }

    @Test
    fun `a record ends with CRLF and joins fields with commas`() {
        val out = StringBuilder()
        Csv.writeRecord(out, listOf("a", "b,c", ""))
        assertEquals("a,\"b,c\",\r\n", out.toString())
    }

    @Test
    fun `text that a spreadsheet would run as a formula gets a leading single quote`() {
        listOf("=1+1", "+1", "-1", "@SUM(A1)", "\tx", "\rx").forEach {
            assertEquals("'$it", Csv.text(it))
        }
        assertEquals("'=HYPERLINK(\"x\")", Csv.text("=HYPERLINK(\"x\")"))
    }

    @Test
    fun `other text is untouched`() {
        listOf("", "Squat", "a=b", "1-2", "'x", " =x").forEach { assertEquals(it, Csv.text(it)) }
    }

    @Test
    fun `a neutralised cell that also needs quoting is both`() {
        assertEquals("\"'=a,b\"", Csv.field(Csv.text("=a,b")))
    }
}
