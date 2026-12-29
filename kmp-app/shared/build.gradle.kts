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
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }
    jvm("desktop")

    @OptIn(ExperimentalWasmDsl::class)
    listOf(
        js(),
        wasmJs()
    ).forEach { target ->
        target.browser()
        target.useEsModules()
        target.binaries.executable()
    }

    android {
        namespace = "io.github.free_appstore.kmp_module_sync.app.shared"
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
        androidMain.dependencies {
            implementation(libs.bundles.shared.android)
        }
        val desktopMain = getByName("desktopMain")
        desktopMain.dependencies {
            implementation(libs.bundles.shared.desktop)
        }
        iosMain.dependencies {
            implementation(libs.bundles.shared.ios)
        }
        commonMain.dependencies {
            implementation(projects.kmpApp.core)
            implementation(libs.bundles.shared.common)
        }
        commonTest.dependencies {
            implementation(libs.bundles.shared.common.test)
        }
        jsMain.dependencies {
            implementation(libs.bundles.shared.js)
        }
    }
}

dependencies {
    androidRuntimeClasspath(libs.bundles.shared.android.runtime)
}

compose.resources {
    publicResClass = true
    packageOfResClass = "io.github.free_appstore.kmp_module_sync.shared.generated.resources"
    nameOfResClass = "SharedRes"
    generateResClass = always
}

moduleSyncSource {
    locale = Locale.CHINESE
    targetProjectPath = "../../harmony-app/shared-bridge"

    commonExtra {

    }
}