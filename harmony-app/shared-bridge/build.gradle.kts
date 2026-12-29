import org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType
import java.util.*

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    id("io.github.free-appstore.kmp-module-sync.ohos-target")
}

kotlin {
    listOf(
        ohosArm64(),
        // ohosX64()    // If your computer is not x64, you can comment it out.
    ).forEach { ohosTarget ->
        ohosTarget.binaries.sharedLib {
            baseName = "kn"
            when (buildType) {
                NativeBuildType.RELEASE -> {
                    optimized = true
                    debuggable = false
                }

                NativeBuildType.DEBUG -> {
                    optimized = false
                    debuggable = true
                }
            }
            export(libs.compose.multiplatform.export)
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.coreBridge)
            implementation(libs.bundles.shared.bridge.common)
        }
        commonTest.dependencies {
            implementation(libs.bundles.shared.bridge.common.test)
        }
        ohosMain.dependencies {
            implementation(libs.bundles.shared.bridge.ohos)
            api(libs.bundles.shared.bridge.ohos.api)
        }
    }
}

compose.resources {
    publicResClass = true
    packageOfResClass = "io.github.free_appstore.kmp_module_sync.shared.generated.resources"
    nameOfResClass = "SharedRes"
    generateResClass = always
}

moduleSyncOhosTarget {
    locale = Locale.CHINESE
    sourceProjectPath = "../../kmp-app/shared"
    harmonyApp {
        enabled = true
        projectPath = "../harmonyApp"
    }
    cinterop {
        create("resource") {
            defFile("src/ohosMain/cinterop/resource.def")
            includeDirs("src/ohosMain/cinterop/include")
        }
    }
}