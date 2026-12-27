import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.*


plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.multiplatform.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    id("io.github.free-appstore.kmp-module-sync.source")
}

kotlin {
    iosArm64()
    iosSimulatorArm64()
    jvm("desktop")
    js {
        browser()
    }
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser()
    }
    android {
        namespace = "io.github.free_appstore.kmp_module_sync.app.core"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions {
            jvmTarget = JvmTarget.JVM_21
        }
        androidResources {
            enable = true
        }
        withHostTest {
            isIncludeAndroidResources = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.kmpApp.base)
            implementation(libs.bundles.core.common)
        }
    }
}

compose.resources {
    publicResClass = false
    packageOfResClass = "io.github.free_appstore.kmp_module_sync.core.generated.resources"
    nameOfResClass = "CoreRes"
    generateResClass = always
}

moduleSyncSource {
    locale = Locale.CHINESE
    targetProjectPath = "../../harmony-app/core-bridge"
}