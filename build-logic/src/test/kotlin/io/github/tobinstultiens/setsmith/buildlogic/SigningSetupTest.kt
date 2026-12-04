package io.github.tobinstultiens.setsmith.buildlogic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SigningSetupTest {
    private val root = File("/project")

    private val fullEnvironment =
        mapOf(
            "RELEASE_KEYSTORE_FILE" to "/tmp/runner/release.jks",
            "RELEASE_KEYSTORE_PASSWORD" to "store-secret",
            "RELEASE_KEY_ALIAS" to "setsmith",
            "RELEASE_KEY_PASSWORD" to "key-secret",
        )

    private val fullProperties =
        mapOf(
            "storeFile" to "keys/release.jks",
            "storePassword" to "file-store-secret",
            "keyAlias" to "local",
            "keyPassword" to "file-key-secret",
        )

    @Test
    fun `nothing set gives an unsigned build`() {
        assertEquals(SigningSetup.Absent, SigningSetup.resolve(emptyMap(), null, root))
        assertEquals(
            SigningSetup.Absent,
            SigningSetup.resolve(fullEnvironment.mapValues { null }, null, root),
        )
    }

    @Test
    fun `the environment gives the key`() {
        val signing = (SigningSetup.resolve(fullEnvironment, null, root) as SigningSetup.Complete).signing
        assertEquals(File("/tmp/runner/release.jks"), signing.storeFile)
        assertEquals("store-secret", signing.storePassword)
        assertEquals("setsmith", signing.keyAlias)
        assertEquals("key-secret", signing.keyPassword)
    }

    @Test
    fun `keystore properties give the key, a relative store file against the project root`() {
        val signing = (SigningSetup.resolve(emptyMap(), fullProperties, root) as SigningSetup.Complete).signing
        assertEquals(File("/project/keys/release.jks"), signing.storeFile)
        assertEquals("file-store-secret", signing.storePassword)
        assertEquals("local", signing.keyAlias)
        assertEquals("file-key-secret", signing.keyPassword)
    }

    @Test
    fun `the environment wins over the properties file`() {
        val signing = (SigningSetup.resolve(fullEnvironment, fullProperties, root) as SigningSetup.Complete).signing
        assertEquals("setsmith", signing.keyAlias)
    }

    @Test
    fun `a partial environment is incomplete and names what is missing, never falls back to the file`() {
        val partial = fullEnvironment + ("RELEASE_KEY_PASSWORD" to " ") + ("RELEASE_KEYSTORE_FILE" to null)
        val setup = SigningSetup.resolve(partial, fullProperties, root)
        assertEquals(
            SigningSetup.Incomplete("the environment", listOf("RELEASE_KEYSTORE_FILE", "RELEASE_KEY_PASSWORD")),
            setup,
        )
    }

    @Test
    fun `a partial properties file is incomplete`() {
        val setup = SigningSetup.resolve(emptyMap(), fullProperties - "keyPassword", root)
        assertEquals(SigningSetup.Incomplete("keystore.properties", listOf("keyPassword")), setup)
        assertTrue((setup as SigningSetup.Incomplete).message.contains("missing: keyPassword"))
    }

    @Test
    fun `an empty properties file is incomplete, not unsigned`() {
        val setup = SigningSetup.resolve(emptyMap(), emptyMap(), root)
        assertEquals(SigningSetup.Incomplete("keystore.properties", SigningSetup.PROPERTY_KEYS), setup)
    }

    @Test
    fun `neither the passwords nor the alias show in messages or toString`() {
        val signing = (SigningSetup.resolve(fullEnvironment, null, root) as SigningSetup.Complete).signing
        val text = signing.toString() + SigningSetup.resolve(fullEnvironment - "RELEASE_KEY_ALIAS", null, root)
        listOf("store-secret", "key-secret", "setsmith").forEach { assertFalse(text, text.contains(it)) }
    }
}
