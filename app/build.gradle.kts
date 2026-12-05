import com.android.build.api.artifact.SingleArtifact

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    // The release version from the git tag and the release signing key (REL-01); see build-logic/.
    id("setsmith.release")
}

kotlin {
    jvmToolchain(17)
}

val releaseSigning = setsmithRelease.signing

android {
    namespace = "io.github.tobinstultiens.setsmith"
    // Dependencies (Compose 1.13) need API 37.1 to compile; the app target stays 37.
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "io.github.tobinstultiens.setsmith"
        minSdk = 26
        targetSdk = 37
        // The debug build's version. The release build's comes from the git tag (androidComponents below).
        versionCode = 1
        versionName = "0.1.0"
    }

    signingConfigs {
        // Only when the release key is set up (CI secrets or keystore.properties, see README.md, Releases).
        if (releaseSigning != null) {
            create("release") {
                storeFile = releaseSigning.storeFile
                storePassword = releaseSigning.storePassword
                keyAlias = releaseSigning.keyAlias
                keyPassword = releaseSigning.keyPassword
            }
        }
    }

    buildTypes {
        release {
            // R8 (code shrinking, optimisation, obfuscation) and resource shrinking, with the default Android
            // rules. Libraries bring their own keep rules; the project's own are in <module>/src/main/keepRules/.
            optimization {
                enable = true
            }
            isDebuggable = false
            // Signed with the release key when there is one, else an unsigned APK; never with the debug key.
            signingConfig = signingConfigs.findByName("release")
        }
    }

    lint {
        // assembleRelease would otherwise run lint's fatal checks on the release variant (lintVital, about 5
        // minutes of CI). The full lint of the debug variant, which CI and the release workflow both run, already
        // covers those checks. `./gradlew lintRelease` still runs when asked for.
        checkReleaseBuilds = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            // Robolectric needs merged resources and the manifest to run Compose tests on the JVM.
            isIncludeAndroidResources = true
        }
    }
}

/**
 * The in-app update (UPD-01) is the app's only network use, over HTTPS. This fails the release build when its merged
 * manifest allows cleartext traffic or does not use the network security configuration, or when a network security
 * configuration the release build uses (`src/main`, or an overlay in `src/release`) permits cleartext anywhere.
 */
abstract class VerifyReleaseNetworkPolicy : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val networkConfigs: ConfigurableFileCollection

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val manifest = mergedManifest.get().asFile.readText()
        check(manifest.contains("android:usesCleartextTraffic=\"false\"")) {
            "The release manifest must set android:usesCleartextTraffic=\"false\" (UPD-01)."
        }
        check(manifest.contains("android:networkSecurityConfig=\"@xml/network_security_config\"")) {
            "The release manifest must use @xml/network_security_config (UPD-01)."
        }
        check(!networkConfigs.isEmpty) { "No network security configuration found for the release build." }
        networkConfigs.files.forEach { config ->
            check(!config.readText().contains("cleartextTrafficPermitted=\"true\"")) {
                "$config permits cleartext traffic, which the release build must not (UPD-01)."
            }
        }
        report.get().asFile.writeText("Release network policy: no cleartext traffic.\n")
    }
}

androidComponents {
    // The release version comes from the git tag: -PreleaseTag=v1.2.3 (the release workflow), else `git describe`
    // (rules and limits in build-logic/.../ReleaseVersion.kt). Evaluated only when a release task runs.
    onVariants(selector().withBuildType("release")) { variant ->
        variant.outputs.forEach { output ->
            output.versionName.set(setsmithRelease.versionName)
            output.versionCode.set(setsmithRelease.versionCode)
        }
        val verify =
            tasks.register<VerifyReleaseNetworkPolicy>("verifyReleaseNetworkPolicy") {
                mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
                networkConfigs.from(
                    fileTree("src") {
                        include("main/res/xml/network_security_config.xml", "release/**/network_security_config.xml")
                    },
                )
                report.set(layout.buildDirectory.file("reports/verifyReleaseNetworkPolicy.txt"))
            }
        tasks.matching { it.name == "assembleRelease" }.configureEach { dependsOn(verify) }
    }
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:ui"))
    // For dependency-injection wiring only: everything but the Hilt modules is internal.
    implementation(project(":core:data"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.kotlinx.serialization.core)

    // Automatic backup (DAT-02) runs as deferred work that survives the app being closed and a reboot.
    implementation(libs.androidx.work.runtime)

    implementation(libs.hilt.android)
    implementation(libs.androidx.hilt.navigation.compose)
    ksp(libs.hilt.compiler)

    testImplementation(testFixtures(project(":core:domain")))
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.androidx.work.testing)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
