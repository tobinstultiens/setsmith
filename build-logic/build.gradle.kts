plugins {
    `kotlin-dsl`
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
}

ktlint {
    version.set(libs.versions.ktlint)
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(file("../config/detekt/detekt.yml"))
}

dependencies {
    testImplementation(libs.junit)
}

gradlePlugin {
    plugins {
        register("release") {
            id = "setsmith.release"
            implementationClass = "io.github.tobinstultiens.setsmith.buildlogic.ReleasePlugin"
        }
    }
}
