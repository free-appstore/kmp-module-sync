plugins {
    `java-gradle-plugin`
    `kotlin-dsl`
}

val projectVersion = property("project.version").toString()
val projectAutomaticRelease = property("project.automaticRelease").toString().toBoolean()

group = "io.github.free_appstore.kmp.module_sync.cpf_consumer.gradle.plugin"
version = projectVersion

kotlin {
    jvmToolchain(21)
}

gradlePlugin {
    plugins {
        create("kmpModuleSyncOhosTarget") {
            id = "io.github.free-appstore.kmp.module-sync.ohos-target"
            displayName = "KMP Module Sync Ohos Target Gradle Plugin"
            implementationClass = "io.github.free_appstore.kmp.module_sync.ohos_target.gradle.plugin.OhosTargetGradlePlugin"
        }
    }
}

dependencies {
    implementation(projects.utilGradlePlugin)
    implementation(libs.kotlin.multiplatform.gradle.plugin.cpf)
    implementation(libs.ksp)
}