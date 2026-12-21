plugins {
    `java-gradle-plugin`
    `kotlin-dsl`
}

val projectVersion = property("project.version").toString()
val projectAutomaticRelease = property("project.automaticRelease").toString().toBoolean()

group = "io.github.free_appstore.kmp.module_sync.util.gradle.plugin"
version = projectVersion

kotlin {
    jvmToolchain(21)
}

gradlePlugin {

}

dependencies {
    implementation(libs.kotlin.multiplatform.gradle.plugin)
    implementation(libs.ksp)
}