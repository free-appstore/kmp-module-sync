import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.targets.js.webpack.KotlinWebpackConfig
import org.jetbrains.kotlin.gradle.targets.js.webpack.WebpackDevtool

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

kotlin {
    @OptIn(ExperimentalWasmDsl::class)
    listOf(
        js(),
        wasmJs()
    ).forEach { target ->
        target.browser {
            webpackTask {
                mode = KotlinWebpackConfig.Mode.DEVELOPMENT
                devtool = WebpackDevtool.EVAL
            }
            runTask {
                devServerProperty = (devServerProperty.orNull ?: KotlinWebpackConfig.DevServer()).apply {
                    port = 80
                    open = false
                }
            }
        }
        target.useEsModules()
        target.binaries.executable()
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.kmpApp.shared)
            implementation(libs.bundles.web.app)
        }
    }
}

compose.resources {
    publicResClass = true
    packageOfResClass = "io.github.free_appstore.kmp_module_sync.generated.resources"
    generateResClass = always
}