plugins {
    `kotlin-dsl`
}

group = "dev.apex.buildlogic"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    // Only AGP's public API is referenced; Kotlin/KSP/Hilt plugins are applied by id so the build-logic
    // compiler (Gradle's embedded Kotlin) never reads Kotlin 2.4 plugin metadata.
    compileOnly(libs.android.gradle.plugin)
    testImplementation(libs.junit4)
}

gradlePlugin {
    plugins {
        register("androidApplication") {
            id = "apex.android.application"
            implementationClass = "dev.apex.buildlogic.AndroidApplicationConventionPlugin"
        }
        register("androidLibrary") {
            id = "apex.android.library"
            implementationClass = "dev.apex.buildlogic.AndroidLibraryConventionPlugin"
        }
        register("androidCompose") {
            id = "apex.android.compose"
            implementationClass = "dev.apex.buildlogic.AndroidComposeConventionPlugin"
        }
        register("hilt") {
            id = "apex.hilt"
            implementationClass = "dev.apex.buildlogic.HiltConventionPlugin"
        }
        register("openApi") {
            id = "apex.openapi"
            implementationClass = "dev.apex.buildlogic.OpenApiConventionPlugin"
        }
    }
}
