import org.jetbrains.intellij.platform.gradle.TestFrameworkType

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.intellij.platform)
}

group = "io.github.free-appstore.kmp-module-sync.idea"
version = "1.0.0-alpha06"

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    intellijPlatform {
        intellijIdea("2026.2.7")
        bundledPlugin("com.intellij.gradle")
        testFramework(TestFrameworkType.Platform)
    }
    testImplementation("org.junit.jupiter:junit-jupiter:5.14.5")
    testImplementation("org.junit.vintage:junit-vintage-engine:5.14.5")
}

tasks.test {
    useJUnitPlatform()
}

tasks.named<JavaExec>("runIde") {
    jvmArgs("-Dide.registry.refresh.enabled=false")
}

kotlin {
    jvmToolchain(25)
}

intellijPlatform {
    pluginConfiguration {
        name = "KMP Module Sync"
        version = project.version.toString()
        ideaVersion {
            sinceBuild = "262"
            untilBuild = provider { null }
        }
    }
}
