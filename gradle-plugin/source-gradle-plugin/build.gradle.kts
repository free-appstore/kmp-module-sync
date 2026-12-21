plugins {
    `java-gradle-plugin`
    `kotlin-dsl`
}

val projectVersion = property("project.version").toString()
val projectAutomaticRelease = property("project.automaticRelease").toString().toBoolean()

group = "io.github.free_appstore.kmp.module_sync.publisher.gradle.plugin"
version = projectVersion

kotlin {
    jvmToolchain(21)
}

gradlePlugin {
    plugins {
        create("kmpModuleSyncSource") {
            id = "io.github.free-appstore.kmp.module-sync.source"
            displayName = "KMP Module Sync Source Gradle Plugin"
            implementationClass = "io.github.free_appstore.kmp.module_sync.source.gradle.plugin.SourceGradlePlugin"
        }
    }
}

dependencies {
    implementation(projects.utilGradlePlugin)
    implementation(libs.kotlin.multiplatform.gradle.plugin)
    implementation(libs.ksp)
}