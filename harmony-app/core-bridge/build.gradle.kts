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
            implementation(projects.baseBridge)
            implementation(libs.bundles.core.bridge.common)
        }
        ohosMain.dependencies {
            api(libs.bundles.core.bridge.ohos.api)
        }
    }
}

compose.resources {
    publicResClass = false
    packageOfResClass = "io.github.free_appstore.kmp_module_sync.core.resources"
    nameOfResClass = "CoreRes"
    generateResClass = always
}

moduleSyncOhosTarget {
    locale = Locale.CHINESE
    sourceProjectPath = "../../kmp-app/core"
//    cinterop {
//        enabled = true
//        packageName = "io.github.free_appstore.kmp_module_sync.core"
//    }
}