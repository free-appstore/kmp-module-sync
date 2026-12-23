plugins {
    `java-gradle-plugin`
    `kotlin-dsl`
}

val kmpModuleSyncVersion = property("kmp-module-sync.version").toString()
val kmpModuleSyncAutomaticRelease = property("kmp-module-sync.automaticRelease").toString().toBoolean()

group = "io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin"
version = kmpModuleSyncVersion

kotlin {
    jvmToolchain(21)
}

gradlePlugin {
    plugins {
        create("kmpModuleSyncOhosTarget") {
            id = "io.github.free-appstore.kmp-module-sync.ohos-target"
            displayName = "KMP Module Sync Ohos Target Gradle Plugin"
            implementationClass = "io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin.OhosTargetGradlePlugin"
        }
    }
}

dependencies {
    implementation(projects.utilGradlePlugin)
    implementation(libs.bundles.ohos.target.gradle.plugin)
}