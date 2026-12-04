package io.github.tobinstultiens.setsmith.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.provider.ValueSource
import org.gradle.api.provider.ValueSourceParameters
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import java.io.ByteArrayOutputStream
import java.io.StringReader
import java.util.Properties
import javax.inject.Inject

/**
 * The release build's version and signing (REL-01), for `app/build.gradle.kts`, which applies them to the release
 * build type. Everything is read through Gradle providers, so the configuration cache sees every input.
 *
 * - Version: the Gradle property [TAG_PROPERTY] (`-PreleaseTag=v1.2.3`, passed by the release workflow) or else
 *   `git describe`; see [ReleaseVersion]. Evaluated only when a release task needs it, so a bad tag fails the release
 *   build and nothing else.
 * - Signing: see [SigningSetup]. An incomplete setup fails the release build (`preReleaseBuild`), not the others.
 */
class ReleasePlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val providers = project.providers
        val rootDirectory = project.rootDir
        val describe =
            providers.of(GitDescribe::class.java) {
                parameters.directory.set(rootDirectory)
            }
        val version: Provider<ReleaseVersion> =
            providers
                .gradleProperty(TAG_PROPERTY)
                .map { ReleaseVersion.fromTag(it.trim()) }
                .orElse(describe.map { ReleaseVersion.fromDescribe(it) })
                .orElse(ReleaseVersion.DEVELOPMENT)

        val environment = SigningSetup.ENVIRONMENT_VARIABLES.associateWith { providers.environmentVariable(it).orNull }
        val properties =
            providers
                .fileContents(
                    project.rootProject.layout.projectDirectory
                        .file(SigningSetup.PROPERTIES_FILE),
                ).asText
                .orNull
                ?.let { text -> Properties().apply { load(StringReader(text)) } }
                ?.let { loaded -> loaded.stringPropertyNames().associateWith { loaded.getProperty(it) } }
        val signing = SigningSetup.resolve(environment, properties, rootDirectory)

        if (signing is SigningSetup.Incomplete) {
            val check =
                project.tasks.register("checkReleaseSigning", FailingTask::class.java) {
                    message.set(signing.message)
                }
            project.tasks.named { it == "preReleaseBuild" }.configureEach { dependsOn(check) }
        }

        project.extensions.add(
            SetsmithRelease::class.java,
            "setsmithRelease",
            SetsmithRelease(
                versionName = version.map { it.name },
                versionCode = version.map { it.code },
                signing = (signing as? SigningSetup.Complete)?.signing,
            ),
        )
    }

    companion object {
        /** The Gradle property that gives the release tag explicitly, for example `-PreleaseTag=v1.2.3`. */
        const val TAG_PROPERTY = "releaseTag"
    }
}

/** What `app/build.gradle.kts` applies to the release build type. */
class SetsmithRelease(
    /** The release version name, from the tag. */
    val versionName: Provider<String>,
    /** The release version code, from the tag. */
    val versionCode: Provider<Int>,
    /** The key to sign the release APK with, or null to build it unsigned. */
    val signing: ReleaseSigning?,
)

/** Runs `git describe` in the project; null when git is missing, fails, or this is not a git checkout. */
abstract class GitDescribe : ValueSource<String, GitDescribe.Parameters> {
    interface Parameters : ValueSourceParameters {
        val directory: DirectoryProperty
    }

    @get:Inject
    abstract val execOperations: ExecOperations

    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    override fun obtain(): String? {
        val output = ByteArrayOutputStream()
        return try {
            val result =
                execOperations.exec {
                    workingDir = parameters.directory.get().asFile
                    commandLine("git", "describe", "--tags", "--match", "v*", "--always", "--dirty")
                    standardOutput = output
                    errorOutput = ByteArrayOutputStream()
                    isIgnoreExitValue = true
                }
            if (result.exitValue == 0) output.toString().trim().ifEmpty { null } else null
        } catch (failure: Exception) {
            // No git on the path: a development version, like a checkout without tags.
            null
        }
    }
}

/** A task that fails with [message]; makes a configuration problem fail only the builds that need it. */
abstract class FailingTask : DefaultTask() {
    @get:Input
    abstract val message: Property<String>

    @TaskAction
    fun fail(): Unit = throw GradleException(message.get())
}
