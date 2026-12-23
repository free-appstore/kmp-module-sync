plugins {
    `java-gradle-plugin`
    `kotlin-dsl`
}

val kmpModuleSyncVersion = property("kmp-module-sync.version").toString()
val kmpModuleSyncAutomaticRelease = property("kmp-module-sync.automaticRelease").toString().toBoolean()

group = "io.github.free_appstore.kmp_module_sync.source.gradle.plugin"
version = kmpModuleSyncVersion

kotlin {
    jvmToolchain(21)
}

gradlePlugin {
    plugins {
        create("kmpModuleSyncSource") {
            id = "io.github.free-appstore.kmp-module-sync.source"
            displayName = "KMP Module Sync Source Gradle Plugin"
            implementationClass = "io.github.free_appstore.kmp_module_sync.source.gradle.plugin.SourceGradlePlugin"
        }
    }
}

dependencies {
    implementation(projects.utilGradlePlugin)
    implementation(libs.bundles.source.gradle.plugin)
}