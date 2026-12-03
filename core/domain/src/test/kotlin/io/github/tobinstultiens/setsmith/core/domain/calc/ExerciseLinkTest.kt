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
    fun `the scheme and the host are stored in lower case and everything else as typed`() {
        val stored =
            mapOf(
                "  HTTPS://Example.com/Path?Q=1 \n" to "https://example.com/Path?Q=1",
                "https://www.youtube.com/watch?v=dQw4w9WgXcQ" to "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                "Http://WWW.YouTube.COM/Watch?V=AbC#T=1M" to "http://www.youtube.com/Watch?V=AbC#T=1M",
                "HTTPS://Example.COM:8443/A/B?C=D&E=F#Part" to "https://example.com:8443/A/B?C=D&E=F#Part",
                "HTTPS://User:PassWord@Example.COM/" to "https://User:PassWord@example.com/",
                "https://Me@Mail@Example.COM/" to "https://Me@Mail@example.com/",
                "HTTPS://[2001:DB8::1]:443/Clip" to "https://[2001:db8::1]:443/Clip",
                "https://BÜCHER.de/Übung" to "https://bücher.de/Übung",
                "https://My_Host.Example/Clip" to "https://my_host.example/Clip",
                "HTTPS://192.168.1.10/Video.MP4" to "https://192.168.1.10/Video.MP4",
                "https://Example.com/%2F%c3%bc" to "https://example.com/%2F%c3%bc",
                "HTTPS://EXAMPLE.COM" to "https://example.com",
            )
        for ((typed, expected) in stored) assertEquals(typed, expected, ExerciseLink.normalize(typed))
    }

    @Test
    fun `a stored link is still accepted and stores the same again`() {
        val typed =
            listOf(
                "HTTPS://Example.com/Path",
                "Http://User@EXAMPLE.com:80/x",
                "https://[2001:DB8::1]/",
                "https://BÜCHER.de/übung",
                "https://My_Host.example/clip",
            )
        for (link in typed) {
            val stored = ExerciseLink.normalize(link)
            assertEquals(link, null, ExerciseLink.error(stored))
            assertEquals(link, stored, ExerciseLink.normalize(stored))
        }
    }

    @Test
    fun `only a stored link the rule accepts may be opened`() {
        // As a restored backup could hold them: never checked by the field.
        val stored =
            mapOf(
                "javascript:alert(1)" to false,
                "JAVASCRIPT:alert(document.cookie)" to false,
                "intent://scan/#Intent;scheme=zxing;package=com.example;end" to false,
                "content://com.android.contacts/contacts" to false,
                "file:///sdcard/Download/video.mp4" to false,
                "FILE:///data/data/io.github.tobinstultiens.setsmith/databases/setsmith.db" to false,
                "data:text/html,<script>alert(1)</script>" to false,
                "/relative/path" to false,
                "videos/bench.mp4" to false,
                "keep your back straight" to false,
                "https://exa mple.com/bench" to false,
                "https://" to false,
                "" to false,
                "   \n" to false,
                "HTTPS://Example.COM/Bench?V=AbC" to true,
                "HTTP://WWW.EXAMPLE.COM/SQUAT" to true,
                "https://example.com/bench" to true,
                "http://example.com" to true,
                " https://example.com/padded \n" to true,
            )
        for ((link, canOpen) in stored) assertEquals(link, canOpen, ExerciseLink.canOpen(link))
    }

    @Test
    fun `a refused text is only trimmed`() {
        assertEquals("JavaScript:Alert(1)", ExerciseLink.normalize(" JavaScript:Alert(1) "))
        assertEquals("HTTPS://Exa mple.com", ExerciseLink.normalize("HTTPS://Exa mple.com\n"))
        assertEquals("HTTPS://", ExerciseLink.normalize("HTTPS://"))
    }
}
