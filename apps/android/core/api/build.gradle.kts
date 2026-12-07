plugins {
    alias(libs.plugins.apex.android.library)
    alias(libs.plugins.apex.hilt)
    alias(libs.plugins.apex.openapi)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "dev.apex.api"
}

apexOpenApi {
    backendProject.set(rootProject.layout.projectDirectory.dir("../api"))
    packageName.set("dev.apex.api.generated")
    // Binary, multipart or streaming operations: hand-written in BinaryEndpoints / Coil / Media3 / EventsClient.
    excludedOperations.set(
        setOf(
            "uploadAsset",
            "assetThumbnail",
            "assetPreview",
            "assetContent",
            "downloadAsset",
            "avatar",
            "libraryEvents"
        )
    )
}

dependencies {
    api(project(":core:engine"))
    api(libs.okhttp)
    api(libs.kotlinx.serialization.json)
    api(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    api(libs.media3.datasource.okhttp)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(project(":core:testing"))
    testImplementation(libs.okhttp.mockwebserver)
}
