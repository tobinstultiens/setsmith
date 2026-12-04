package io.github.tobinstultiens.setsmith.buildlogic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseVersionTest {
    @Test
    fun `a release tag gives its numbers as name and code`() {
        assertEquals(ReleaseVersion("1.2.3", 1_002_003), ReleaseVersion.fromTag("v1.2.3"))
        assertEquals(ReleaseVersion("0.1.0", 1_000), ReleaseVersion.fromTag("v0.1.0"))
        assertEquals(ReleaseVersion("0.0.1", 1), ReleaseVersion.fromTag("v0.0.1"))
        assertEquals(ReleaseVersion("10.20.30", 10_020_030), ReleaseVersion.fromTag("v10.20.30"))
    }

    @Test
    fun `the largest tag stays below the largest version code Android allows`() {
        val largest = ReleaseVersion.fromTag("v2099.999.999")
        assertEquals(2_099_999_999, largest.code)
        assertTrue(largest.code <= 2_100_000_000)
    }

    @Test
    fun `a later version always has a higher code`() {
        val ordered = listOf("v0.0.1", "v0.0.999", "v0.1.0", "v0.999.999", "v1.0.0", "v1.0.1", "v1.1.0", "v2.0.0")
        val codes = ordered.map { ReleaseVersion.fromTag(it).code }
        assertEquals(codes.sorted(), codes)
        assertEquals(codes.size, codes.toSet().size)
    }

    @Test
    fun `anything that is not vMAJOR_MINOR_PATCH is refused with a message`() {
        val refused =
            listOf(
                "",
                "1.2.3",
                "v1.2",
                "v1",
                "v1.2.3.4",
                "v1.2.3-rc1",
                "v1.2.3-beta",
                "V1.2.3",
                "v01.2.3",
                "v1.02.3",
                "v1.2.03",
                "v1.1000.0",
                "v1.0.1000",
                "v2100.0.0",
                "v0.0.0",
                "v-1.2.3",
                "v1.2.3 ",
                "release-1.2.3",
                "v99999999999.0.0",
            )
        refused.forEach { tag ->
            val failure = assertThrows(tag, IllegalArgumentException::class.java) { ReleaseVersion.fromTag(tag) }
            assertTrue(failure.message, failure.message!!.contains("'$tag' is not a release tag"))
            assertTrue(failure.message, failure.message!!.contains("vMAJOR.MINOR.PATCH"))
        }
    }

    @Test
    fun `git describe on the tagged commit gives the release version`() {
        assertEquals(ReleaseVersion("1.2.3", 1_002_003), ReleaseVersion.fromDescribe("v1.2.3\n"))
    }

    @Test
    fun `git describe after the tag gives a development name with the tag's code`() {
        assertEquals(
            ReleaseVersion("1.2.3-dev.4-gabc1234", 1_002_003),
            ReleaseVersion.fromDescribe("v1.2.3-4-gabc1234"),
        )
        assertEquals(
            ReleaseVersion("1.2.3-dev.4-gabc1234-dirty", 1_002_003),
            ReleaseVersion.fromDescribe("v1.2.3-4-gabc1234-dirty"),
        )
        assertEquals(ReleaseVersion("1.2.3-dev-dirty", 1_002_003), ReleaseVersion.fromDescribe("v1.2.3-dirty"))
    }

    @Test
    fun `without any tag the build is a development version with code 1`() {
        assertEquals(ReleaseVersion.DEVELOPMENT, ReleaseVersion.fromDescribe(null))
        assertEquals(ReleaseVersion.DEVELOPMENT, ReleaseVersion.fromDescribe(""))
        assertEquals(ReleaseVersion("0.0.0-dev-g4ad91f0", 1), ReleaseVersion.fromDescribe("4ad91f0"))
        assertEquals(ReleaseVersion("0.0.0-dev-g4ad91f0-dirty", 1), ReleaseVersion.fromDescribe("4ad91f0-dirty"))
    }

    @Test
    fun `a malformed nearest tag fails like an explicit one`() {
        listOf("v1.2", "v1.2-3-gabc1234", "v1.2.3-rc1", "v1.2.3-rc1-2-gabc1234-dirty").forEach { describe ->
            assertThrows(describe, IllegalArgumentException::class.java) { ReleaseVersion.fromDescribe(describe) }
        }
    }
}
