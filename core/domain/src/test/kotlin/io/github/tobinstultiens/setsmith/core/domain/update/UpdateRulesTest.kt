package io.github.tobinstultiens.setsmith.core.domain.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

class UpdateRulesTest {
    private val v100 = AppVersion(1, 0, 0).versionCode

    @Test
    fun `release tags parse with the release build's limits`() {
        assertEquals(AppVersion(1, 2, 3), AppVersion.parseTag("v1.2.3"))
        assertEquals(AppVersion(0, 0, 0), AppVersion.parseTag("v0.0.0"))
        assertEquals(AppVersion(2099, 999, 999), AppVersion.parseTag("v2099.999.999"))
        assertEquals(1_002_003L, AppVersion(1, 2, 3).versionCode)
    }

    @Test
    fun `malformed tags are refused`() {
        listOf(
            "",
            "1.2.3",
            "v1.2",
            "v1.2.3.4",
            "v1.2.3-rc1",
            "v01.2.3",
            "v1.02.3",
            "v1.2.03",
            "v1.2.1000",
            "v2100.0.0",
            "V1.2.3",
            " v1.2.3",
            "v1.2.3 ",
            "v1.2.x",
            "v-1.2.3",
            "v1..3",
            "vv1.2.3",
            "v١.2.3",
        ).forEach { assertNull(it, AppVersion.parseTag(it)) }
    }

    @Test
    fun `versions compare by major, minor and patch`() {
        assertTrue(AppVersion(1, 0, 0) > AppVersion(0, 999, 999))
        assertTrue(AppVersion(1, 2, 0) > AppVersion(1, 1, 999))
        assertTrue(AppVersion(1, 2, 4) > AppVersion(1, 2, 3))
        assertEquals(0, AppVersion(1, 2, 3).compareTo(AppVersion(1, 2, 3)))
    }

    @Test
    fun `a version code maps back to its version, and a code no release has to null`() {
        assertEquals(AppVersion(1, 2, 3), AppVersion.fromVersionCode(1_002_003))
        assertEquals(AppVersion(0, 0, 1), AppVersion.fromVersionCode(1))
        assertNull(AppVersion.fromVersionCode(0))
        assertNull(AppVersion.fromVersionCode(-5))
        assertNull(AppVersion.fromVersionCode(2_100_000_000))
    }

    @Test
    fun `a higher tag with both files is newer`() {
        val decision = UpdateRules.evaluate(UpdateFixtures.release("v1.0.1"), v100)
        val update = (decision as ReleaseDecision.Newer).update
        assertEquals(AppVersion(1, 0, 1), update.version)
        assertEquals("setsmith-1.0.1.apk", update.apk.name)
        assertEquals("setsmith-1.0.1.apk.sha256", update.checksum.name)
    }

    @Test
    fun `an equal or lower tag is not newer`() {
        assertEquals(ReleaseDecision.NotNewer, UpdateRules.evaluate(UpdateFixtures.release("v1.0.0"), v100))
        assertEquals(ReleaseDecision.NotNewer, UpdateRules.evaluate(UpdateFixtures.release("v0.9.9"), v100))
    }

    @Test
    fun `drafts and pre-releases are never newer`() {
        assertEquals(
            ReleaseDecision.NotNewer,
            UpdateRules.evaluate(UpdateFixtures.release("v2.0.0", draft = true), v100),
        )
        assertEquals(
            ReleaseDecision.NotNewer,
            UpdateRules.evaluate(UpdateFixtures.release("v2.0.0", prerelease = true), v100),
        )
    }

    @Test
    fun `a malformed tag is unusable`() {
        assertEquals(
            ReleaseDecision.Unusable(ReleaseDecision.Reason.MALFORMED_TAG),
            UpdateRules.evaluate(UpdateFixtures.release("v2.0", assets = emptyList()), v100),
        )
    }

    @Test
    fun `a missing or misnamed file makes the release unusable`() {
        val apk = ReleaseAsset("setsmith-2.0.0.apk", 10, "https://github.com/a")
        val sum = ReleaseAsset("setsmith-2.0.0.apk.sha256", 10, "https://github.com/b")
        val missing = ReleaseDecision.Unusable(ReleaseDecision.Reason.MISSING_ASSET)
        assertEquals(missing, UpdateRules.evaluate(UpdateFixtures.release("v2.0.0", assets = listOf(apk)), v100))
        assertEquals(missing, UpdateRules.evaluate(UpdateFixtures.release("v2.0.0", assets = listOf(sum)), v100))
        val wrong = apk.copy(name = "setsmith-1.9.0.apk")
        assertEquals(missing, UpdateRules.evaluate(UpdateFixtures.release("v2.0.0", assets = listOf(wrong, sum)), v100))
        assertEquals(
            missing,
            UpdateRules.evaluate(UpdateFixtures.release("v2.0.0", assets = listOf(apk, apk, sum)), v100),
        )
    }

    @Test
    fun `an APK above the size limit is unusable`() {
        assertEquals(
            ReleaseDecision.Unusable(ReleaseDecision.Reason.TOO_LARGE),
            UpdateRules.evaluate(UpdateFixtures.release("v2.0.0", apkSize = UpdateRules.MAX_APK_BYTES + 1), v100),
        )
    }

    @Test
    fun `the automatic check is due after 24 hours, never with the switch off`() {
        val now = Instant.parse("2026-12-05T10:00:00Z")
        assertTrue(UpdateRules.isCheckDue(true, null, now))
        assertTrue(UpdateRules.isCheckDue(true, now - Duration.ofHours(24), now))
        assertFalse(UpdateRules.isCheckDue(true, now - Duration.ofHours(23), now))
        assertFalse(UpdateRules.isCheckDue(false, null, now))
        assertFalse(UpdateRules.isCheckDue(false, now - Duration.ofDays(30), now))
        // A clock set back does not block the check for ever.
        assertFalse(UpdateRules.isCheckDue(true, now + Duration.ofHours(2), now))
        assertTrue(UpdateRules.isCheckDue(true, now + Duration.ofDays(3), now))
    }

    @Test
    fun `the checksum is the first token of the file, 64 hex digits`() {
        val hex = "533606f6790329f8d0e5da8a12679e1af32a3aa526535421241712fe126b6366"
        assertEquals(hex, UpdateRules.parseChecksum("$hex  setsmith-0.2.0.apk\n"))
        assertEquals(hex, UpdateRules.parseChecksum(hex.uppercase()))
        assertNull(UpdateRules.parseChecksum(""))
        assertNull(UpdateRules.parseChecksum("setsmith-0.2.0.apk  $hex"))
        assertNull(UpdateRules.parseChecksum(hex.dropLast(1)))
        assertNull(UpdateRules.parseChecksum(hex + "0"))
        assertNull(UpdateRules.parseChecksum(hex.replaceFirst('5', 'g')))
    }

    @Test
    fun `release notes become plain text and are shortened at a word`() {
        val notes = "## What's Changed\r\n* UI-09: Routines\u0007 by someone\n\n\n\n- Second\n"
        assertEquals("What's Changed\n• UI-09: Routines by someone\n\n• Second", UpdateRules.shortenNotes(notes))
        val long = "word ".repeat(1000)
        val short = UpdateRules.shortenNotes(long, maxChars = 100)
        assertTrue(short.length <= 101)
        assertTrue(short.endsWith("word…"))
        assertEquals("short", UpdateRules.shortenNotes("short", maxChars = 100))
    }
}
