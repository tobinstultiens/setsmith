package io.github.tobinstultiens.setsmith

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.xmlpull.v1.XmlPullParser

/**
 * Android's own backup (DAT-02) holds exactly the database, with its log and journal, and the settings. Nothing of
 * the restore machinery (staging, journal, previous/), the automatic backup state, caches or shared backups.
 */
@RunWith(RobolectricTestRunner::class)
class AndroidBackupRulesTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private val expected =
        setOf(
            "database" to "setsmith.db",
            "database" to "setsmith.db-wal",
            "database" to "setsmith.db-journal",
            "file" to "datastore/settings.preferences_pb",
        )

    /** The `include` and `exclude` rules per section (the root element for the pre-Android 12 file). */
    private fun rules(resource: Int): Map<String, Set<Triple<String, String, String>>> {
        val parser = context.resources.getXml(resource)
        val sections = mutableMapOf<String, MutableSet<Triple<String, String, String>>>()
        var section = ""
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType != XmlPullParser.START_TAG) continue
            when (parser.name) {
                "include", "exclude" -> {
                    sections.getOrPut(section) { mutableSetOf() } +=
                        Triple(
                            parser.name,
                            parser.getAttributeValue(null, "domain"),
                            parser.getAttributeValue(null, "path"),
                        )
                }

                else -> {
                    section = parser.name
                }
            }
        }
        return sections
    }

    @Test
    fun `Android's backup is on`() {
        assertTrue(context.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP != 0)
    }

    @Test
    fun `up to Android 11 only the database and the settings are backed up`() {
        val rules = rules(R.xml.backup_rules)
        assertEquals(setOf("full-backup-content"), rules.keys)
        assertEquals(
            expected.map { Triple("include", it.first, it.second) }.toSet(),
            rules.getValue("full-backup-content"),
        )
    }

    @Test
    fun `from Android 12 the same holds for cloud backup and for moving to a new phone`() {
        val rules = rules(R.xml.data_extraction_rules)
        assertEquals(setOf("cloud-backup", "device-transfer"), rules.keys)
        for (section in rules.values) {
            assertEquals(expected.map { Triple("include", it.first, it.second) }.toSet(), section)
        }
    }

    @Test
    fun `no rule reaches the restore files, the automatic backup state, caches or shared backups`() {
        val paths =
            (rules(R.xml.backup_rules).values + rules(R.xml.data_extraction_rules).values)
                .flatten()
                .filter { it.first == "include" }
                .map { "${it.second}/${it.third}" }
        for (path in paths) {
            for (forbidden in listOf("no_backup", "restore", "staging", "previous", "automatic", "cache", "shared")) {
                assertTrue("$path must not be backed up", forbidden !in path)
            }
        }
    }
}
