package io.github.tobinstultiens.setsmith

import android.Manifest
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.xmlpull.v1.XmlPullParser
import java.io.File

/**
 * The app's network rules (UPD-01). No cleartext traffic: not in the manifest, not in the network security
 * configuration of the release build (`src/main` is all it has; there is no release overlay), and in the debug
 * build only to this device for a test endpoint. The permissions of the update are declared. The release variant
 * is checked again on its merged manifest by `verifyReleaseNetworkPolicy`, which `assembleRelease` runs.
 */
@RunWith(RobolectricTestRunner::class)
class NetworkPolicyTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    /** Each `domain-config`'s cleartext flag and domains, and the base config's flag under the key "base". */
    private fun cleartext(resource: Int): Map<String, Pair<String?, List<String>>> {
        val parser = context.resources.getXml(resource)
        val configs = mutableMapOf<String, Pair<String?, List<String>>>()
        var current: String? = null
        var flag: String? = null
        val domains = mutableListOf<String>()
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "base-config" -> {
                            configs["base"] =
                                parser.getAttributeValue(null, "cleartextTrafficPermitted") to listOf()
                        }

                        "domain-config" -> {
                            current = "domain-${configs.size}"
                            flag = parser.getAttributeValue(null, "cleartextTrafficPermitted")
                            domains.clear()
                        }

                        "domain" -> {
                            domains += parser.nextText()
                        }
                    }
                }

                XmlPullParser.END_TAG -> {
                    if (parser.name == "domain-config") {
                        configs[current!!] = flag to domains.toList()
                    }
                }
            }
        }
        return configs
    }

    @Test
    fun `the manifest switches cleartext traffic off`() {
        assertEquals(0, context.applicationInfo.flags and ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC)
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("""android:usesCleartextTraffic="false""""))
        assertTrue(manifest.contains("""android:networkSecurityConfig="@xml/network_security_config""""))
    }

    @Test
    fun `the release configuration permits no cleartext at all and has no overlay`() {
        val main = File("src/main/res/xml/network_security_config.xml").readText()
        assertTrue(main.contains("""<base-config cleartextTrafficPermitted="false">"""))
        assertFalse(main.contains("""cleartextTrafficPermitted="true""""))
        assertFalse(main.contains("domain-config"))
        assertFalse(File("src/release").walkTopDown().any { it.name == "network_security_config.xml" })
    }

    @Test
    fun `the debug configuration permits cleartext only to this device`() {
        val configs = cleartext(R.xml.network_security_config)
        assertEquals("false", configs.getValue("base").first)
        configs.filterKeys { it != "base" }.values.forEach { (flag, domains) ->
            if (flag == "true") assertEquals(setOf("localhost", "127.0.0.1"), domains.toSet())
        }
    }

    @Test
    fun `the update's permissions are declared`() {
        @Suppress("DEPRECATION")
        val requested =
            context.packageManager
                .getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
                .requestedPermissions
                .orEmpty()
                .toSet()
        assertTrue(
            requested.containsAll(
                setOf(
                    Manifest.permission.INTERNET,
                    Manifest.permission.ACCESS_NETWORK_STATE,
                    Manifest.permission.REQUEST_INSTALL_PACKAGES,
                    Manifest.permission.UPDATE_PACKAGES_WITHOUT_USER_ACTION,
                ),
            ),
        )
    }
}
