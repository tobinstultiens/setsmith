package io.github.tobinstultiens.setsmith.core.domain.calc

import org.junit.Assert.assertEquals
import org.junit.Test

class ExerciseLinkTest {
    @Test
    fun `absolute http and https addresses with a host are accepted`() {
        val accepted =
            listOf(
                "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                "http://example.com",
                "https://example.com/",
                "HTTPS://Example.com/Path",
                "https://example.com:8443/a/b?c=d&e=f#part",
                "https://user@example.com/",
                "https://192.168.1.10/video.mp4",
                "https://[2001:db8::1]/",
                "https://bücher.de/übung",
                "https://my_host.example/clip",
                "https://example.com/%20encoded",
                "  https://example.com/padded  ",
                "\thttps://example.com/tab\n",
            )
        for (link in accepted) assertEquals(link, null, ExerciseLink.error(link))
    }

    @Test
    fun `other schemes and incomplete addresses are refused`() {
        val refused =
            mapOf(
                "javascript:alert(1)" to LinkError.NOT_WEB,
                "JavaScript:alert(1)" to LinkError.NOT_WEB,
                "file:///sdcard/video.mp4" to LinkError.NOT_WEB,
                "content://media/external/video/1" to LinkError.NOT_WEB,
                "intent://scan/#Intent;scheme=zxing;end" to LinkError.NOT_WEB,
                "ftp://example.com/file" to LinkError.NOT_WEB,
                "mailto:coach@example.com" to LinkError.NOT_WEB,
                "data:text/html,<b>hi</b>" to LinkError.NOT_WEB,
                "www.youtube.com/watch?v=1" to LinkError.NOT_WEB,
                "example.com" to LinkError.NOT_WEB,
                "/relative/path" to LinkError.NOT_WEB,
                "keep your back straight" to LinkError.NOT_WEB,
                "http://" to LinkError.MALFORMED,
                "https://" to LinkError.MALFORMED,
                "https:///path-only" to LinkError.MALFORMED,
                "https:example.com" to LinkError.MALFORMED,
                "https://:8080/" to LinkError.MALFORMED,
                "https://user@/" to LinkError.MALFORMED,
                "https://exa mple.com" to LinkError.MALFORMED,
                "https://example.com/a b" to LinkError.MALFORMED,
                "https://example.com/\u0000" to LinkError.MALFORMED,
                "https://example.com/<script>" to LinkError.MALFORMED,
            )
        for ((link, error) in refused) assertEquals(link, error, ExerciseLink.error(link))
    }

    @Test
    fun `an empty field means no link and is accepted`() {
        assertEquals(null, ExerciseLink.error(""))
        assertEquals(null, ExerciseLink.error("   \n"))
        assertEquals("", ExerciseLink.normalize("   \n"))
    }

    @Test
    fun `the link is stored as typed, only trimmed`() {
        assertEquals("HTTPS://Example.com/Path?Q=1", ExerciseLink.normalize("  HTTPS://Example.com/Path?Q=1 \n"))
    }
}
