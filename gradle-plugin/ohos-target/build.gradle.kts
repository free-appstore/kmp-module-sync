plugins {
    `java-gradle-plugin`
    `kotlin-dsl`
    alias(libs.plugins.maven.publish)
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
            implementationClass =
                "io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin.OhosTargetGradlePlugin"
        }
    }
}

dependencies {
    implementation(projects.util)
    implementation(libs.bundles.ohos.target.gradle.plugin)
}

mavenPublishing {
    publishToMavenCentral(automaticRelease = kmpModuleSyncAutomaticRelease)
    signAllPublications()

    coordinates("io.github.free-appstore.kmp-module-sync", "ohos-target-gradle-plugin", kmpModuleSyncVersion)

    pom {
        name.set("KMP Module Sync Ohos Target Gradle Plugin")
        description.set("KMP Module Sync 的 Gradle 插件，用于同步官方 Compose Multiplatform 模块 与 CPF-KMP-CMP 社区提供支持 OpenHarmony 的 Compose Multiplatform 模块")
        inceptionYear.set("2026")
        url.set("https://github.com/free-appstore/kmp-module-sync")
        licenses {
            license {
                name.set("The Apache License, Version 2.0")
                url.set("http://www.apache.org/licenses/LICENSE-2.0.txt")
                distribution.set("http://www.apache.org/licenses/LICENSE-2.0.txt")
            }
        }
        developers {
            developer {
                id.set("free-appstore")
                name.set("free-appstore")
                url.set("https://github.com/free-appstore")
            }
        }

        scm {
            url.set("https://github.com/free-appstore/kmp-module-sync")
            connection.set("scm:git:git://github.com/free-appstore/kmp-module-sync.git")
            developerConnection.set("scm:git:ssh://git@github.com:free-appstore/kmp-module-sync.git")
        }
    }
}