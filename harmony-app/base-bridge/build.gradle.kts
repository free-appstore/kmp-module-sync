import java.util.*

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    id("io.github.free-appstore.kmp-module-sync.ohos-target")
}

kotlin {
    ohosArm64()

    sourceSets {
        commonMain.dependencies {
            implementation(libs.bundles.base.bridge.common)
        }
        ohosMain.dependencies {
            api(libs.bundles.base.bridge.ohos.api)
        }
    }
}

compose.resources {
    publicResClass = true
    packageOfResClass = "io.github.free_appstore.kmp_module_sync.base.resources"
    nameOfResClass = "BaseRes"
    generateResClass = always
}

moduleSyncOhosTarget {
    locale = Locale.CHINESE
    sourceProjectPath = "../../kmp-app/base"
    packageName = "io.github.free_appstore.kmp_module_sync.base"
}