plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    id("io.github.free-appstore.kmp-module-sync.source")
}

kotlin {
    jvm("desktop")

    sourceSets {
        val desktopMain = getByName("desktopMain")
        commonMain.dependencies {
            implementation(libs.bundles.multi.test.common)
        }
    }
}

compose.resources {
    publicResClass = true
    packageOfResClass = "io.github.free_appstore.kmp_module_sync.multi_test.resources"
    nameOfResClass = "MultiTestRes"
    generateResClass = always
}

moduleSyncSource {
    targetProjectPath = "../../harmony-app/multi-test-bridge"
}