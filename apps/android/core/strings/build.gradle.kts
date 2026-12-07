plugins {
    alias(libs.plugins.apex.android.library)
}

android {
    namespace = "dev.apex.strings"

    lint {
        warningsAsErrors = true
        // Strings are consumed by other modules; unused-in-this-module is expected.
        disable += "UnusedResources"
    }
}
