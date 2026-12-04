package io.github.tobinstultiens.setsmith.buildlogic

import java.io.File

/** The key that signs a release build (REL-01). The values are never logged. */
class ReleaseSigning(
    val storeFile: File,
    val storePassword: String,
    val keyAlias: String,
    val keyPassword: String,
) {
    override fun toString(): String = "ReleaseSigning(storeFile=$storeFile, keyAlias=<hidden>, passwords=<hidden>)"
}

/**
 * Where the release key comes from (REL-01).
 *
 * - CI: four environment variables ([ENVIRONMENT_VARIABLES]); the release workflow decodes the keystore from a secret
 *   into the runner's temporary folder and points [ENV_STORE_FILE] at it.
 * - A local build: the untracked `keystore.properties` in the project root, with the keys [PROPERTY_KEYS]. A
 *   relative `storeFile` is relative to the project root.
 * - Neither: the release APK is built unsigned. It is never signed with the debug key.
 *
 * The environment wins when any of its variables is set. A source that has some values but not all is
 * [Incomplete]: the release build fails and names what is missing, instead of quietly building an unsigned APK.
 */
sealed interface SigningSetup {
    data class Complete(
        val signing: ReleaseSigning,
    ) : SigningSetup

    data object Absent : SigningSetup

    data class Incomplete(
        val source: String,
        val missing: List<String>,
    ) : SigningSetup {
        val message: String
            get() =
                "The release signing setup from $source is incomplete; missing: ${missing.joinToString()}. " +
                    "Set all four values, or none of them to build an unsigned APK (see README.md, Releases)."
    }

    companion object {
        const val ENV_STORE_FILE = "RELEASE_KEYSTORE_FILE"
        const val ENV_STORE_PASSWORD = "RELEASE_KEYSTORE_PASSWORD"
        const val ENV_KEY_ALIAS = "RELEASE_KEY_ALIAS"
        const val ENV_KEY_PASSWORD = "RELEASE_KEY_PASSWORD"
        val ENVIRONMENT_VARIABLES = listOf(ENV_STORE_FILE, ENV_STORE_PASSWORD, ENV_KEY_ALIAS, ENV_KEY_PASSWORD)

        const val PROPERTIES_FILE = "keystore.properties"
        val PROPERTY_KEYS = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")

        /**
         * The setup from the environment [environment] (variable name to value) and the contents of
         * `keystore.properties` [properties] (null when there is no such file); a relative store file is resolved
         * against [rootDirectory]. Blank values count as missing.
         */
        fun resolve(
            environment: Map<String, String?>,
            properties: Map<String, String>?,
            rootDirectory: File,
        ): SigningSetup {
            val fromEnvironment = ENVIRONMENT_VARIABLES.map { environment[it]?.takeIf(String::isNotBlank) }
            val fromFile = properties?.let { values -> PROPERTY_KEYS.map { values[it]?.takeIf(String::isNotBlank) } }
            return when {
                fromEnvironment.any { it != null } -> {
                    of("the environment", ENVIRONMENT_VARIABLES, fromEnvironment, rootDirectory)
                }

                fromFile != null -> {
                    of(PROPERTIES_FILE, PROPERTY_KEYS, fromFile, rootDirectory)
                }

                else -> {
                    Absent
                }
            }
        }

        private fun of(
            source: String,
            names: List<String>,
            values: List<String?>,
            rootDirectory: File,
        ): SigningSetup {
            val missing = names.filterIndexed { index, _ -> values[index] == null }
            if (missing.isNotEmpty()) return Incomplete(source, missing)
            val present = values.requireNoNulls()
            return Complete(
                ReleaseSigning(
                    storeFile = rootDirectory.resolve(present[0]),
                    storePassword = present[1],
                    keyAlias = present[2],
                    keyPassword = present[3],
                ),
            )
        }
    }
}
