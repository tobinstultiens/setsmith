import com.android.build.api.variant.HostTestBuilder
import javax.inject.Inject

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

kotlin {
    jvmToolchain(17)
}

android {
    namespace = "io.github.tobinstultiens.setsmith.core.data"
    // Dependencies (Compose 1.13) need API 37.1 to compile; the app target stays 37.
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        minSdk = 26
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

    testOptions {
        unitTests {
            // The Robolectric migration tests read the exported schemas as test assets.
            isIncludeAndroidResources = true
        }
    }

    sourceSets {
        // The Room plugin adds the schemas to instrumented-test assets only; the migration tests
        // run on the JVM, so add them to the unit-test assets too. They are not shipped.
        getByName("test").assets.directories.add("$projectDir/schemas")
    }
}

androidComponents {
    // The in-app update (UPD-01): the release variant's own unit test (src/testRelease) proves that it has no
    // update endpoint override. AGP runs unit tests for the debug build type only, so they are switched on for
    // release here, and only that test runs there (the module's other tests run once, with the debug variant).
    beforeVariants(selector().withBuildType("release")) { variant ->
        variant.hostTests[HostTestBuilder.UNIT_TEST_TYPE]?.enable = true
    }
}

tasks.withType<Test>().matching { it.name == "testReleaseUnitTest" }.configureEach {
    filter { includeTestsMatching("io.github.tobinstultiens.setsmith.core.data.update.BuildEndpointReleaseTest") }
}

room3 {
    // Exported schemas are checked in and used by migration tests.
    schemaDirectory("$projectDir/schemas")
}

// The app opens its database with the bundled SQLite driver, whose Android artifact only carries
// native libraries for Android. Its JVM artifact (same version, same SQLite build and options) carries
// them for the development machine; this puts the one for the host on the unit tests' library path,
// so BundledDriverForeignKeyTest can open the database exactly as the app does. Not shipped.
val bundledSqliteHostNatives: Configuration by configurations.creating {
    isCanBeConsumed = false
}

val hostNativesDirectory: String =
    run {
        val os = System.getProperty("os.name").lowercase()
        val arm = System.getProperty("os.arch").let { it == "aarch64" || it == "arm64" }
        when {
            os.contains("windows") -> "windows_x64"
            os.contains("mac") -> "osx_arm64"
            arm -> "linux_arm64"
            else -> "linux_x64"
        }
    }

interface InjectedArchiveOperations {
    @get:Inject
    val archives: ArchiveOperations
}

val extractBundledSqliteHostNatives =
    tasks.register<Sync>("extractBundledSqliteHostNatives") {
        val archives = objects.newInstance<InjectedArchiveOperations>().archives
        val pattern = "natives/$hostNativesDirectory/*"
        from(bundledSqliteHostNatives.elements.map { jars -> jars.map { archives.zipTree(it) } }) {
            include(pattern)
            eachFile { path = name }
            includeEmptyDirs = false
        }
        into(layout.buildDirectory.dir("bundled-sqlite-host-natives"))
    }

tasks.withType<Test>().configureEach {
    val natives = extractBundledSqliteHostNatives.map { it.destinationDir }
    dependsOn(extractBundledSqliteHostNatives)
    jvmArgumentProviders += CommandLineArgumentProvider { listOf("-Djava.library.path=${natives.get().absolutePath}") }
}

dependencies {
    implementation(project(":core:domain"))

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.sqlite.bundled)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    // FileProvider, to hand a backup file to the share sheet (DAT-01). Already in the app through Compose.
    implementation(libs.androidx.core.ktx)

    testImplementation(testFixtures(project(":core:domain")))
    testImplementation(libs.junit)
    // Database tests run on the JVM with Robolectric and the framework SQLite driver;
    // the bundled driver's native library is built for Android, not for the host.
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.androidx.sqlite.framework)
    bundledSqliteHostNatives(libs.androidx.sqlite.bundled.jvm) { isTransitive = false }
}
