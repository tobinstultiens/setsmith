// Plain Kotlin (JVM): there is no Android, Room or Compose artifact on this classpath,
// so the compiler rejects any import of them.
plugins {
    alias(libs.plugins.kotlin.jvm)
    `java-library`
    `java-test-fixtures`
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    api(libs.kotlinx.coroutines.core)
    api(libs.javax.inject)

    testFixturesApi(libs.kotlinx.coroutines.test)

    testImplementation(libs.junit)
}
