plugins {
    `java-gradle-plugin`
    `kotlin-dsl`
}

val kmpModuleSyncVersion = property("kmp-module-sync.version").toString()
val kmpModuleSyncAutomaticRelease = property("kmp-module-sync.automaticRelease").toString().toBoolean()

group = "io.github.free_appstore.kmp_module_sync.util.gradle.plugin"
version = kmpModuleSyncVersion

kotlin {
    jvmToolchain(21)
}

gradlePlugin {

}

dependencies {
    implementation(libs.kotlin.multiplatform.gradle.plugin)
}