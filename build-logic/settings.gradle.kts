// Build logic of the release build (REL-01): the version from the git tag and the signing setup.
// An included build, so the logic is plain Kotlin with unit tests (`./gradlew test` runs them).
dependencyResolutionManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
    }
    versionCatalogs {
        create("libs") {
            from(files("../gradle/libs.versions.toml"))
        }
    }
}

rootProject.name = "build-logic"
