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

room3 {
    // Exported schemas are checked in and used by migration tests.
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(project(":core:domain"))

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.sqlite.bundled)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)

    testImplementation(testFixtures(project(":core:domain")))
    testImplementation(libs.junit)
    // Database tests run on the JVM with Robolectric and the framework SQLite driver;
    // the bundled driver's native library is built for Android, not for the host.
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.androidx.sqlite.framework)
}
