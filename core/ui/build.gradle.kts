plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

kotlin {
    jvmToolchain(17)
}

android {
    namespace = "io.github.tobinstultiens.setsmith.core.ui"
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
            // Robolectric needs merged resources and the manifest to run Compose tests on the JVM.
            isIncludeAndroidResources = true
        }
    }
}

dependencies {
    implementation(project(":core:domain"))

    api(platform(libs.androidx.compose.bom))
    api(libs.androidx.compose.material3)
    api(libs.androidx.compose.ui)
    api(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.ext.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
