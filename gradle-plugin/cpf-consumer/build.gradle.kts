plugins {
    `java-gradle-plugin`
    `kotlin-dsl`
//    alias(libs.plugins.maven.publish)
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
        create("ModuleSyncCPFConsumerGradlePlugin") {
            id = "io.github.free-appstore.kmp.module-sync.cpf-consumer"
            displayName = "KMP Module Sync Consumer CPF Gradle Plugin"
            implementationClass = "io.github.free_appstore.kmp.module_sync.cpf_consumer.gradle.plugin.ModuleSyncConsumerGradlePlugin"
        }
    }
}

dependencies {
    implementation(projects.util)
    implementation(libs.kotlin.multiplatform.gradle.plugin.cpf)
    implementation(libs.ksp)
}

//mavenPublishing {
//    publishToMavenCentral(automaticRelease = ktorfitxAutomaticRelease)
//    signAllPublications()
//
//    coordinates("cn.ktorfitx", "multiplatform-gradle-plugin", ktorfitxVersion)
//
//    pom {
//        name.set("multiplatform-gradle-plugin")
//        description.set("Ktorfitx 是一款专为 Ktor 设计的代码生成框架，致力于减少样板代码，为 Ktor Client 和 Ktor Server 提供代码生成服务，支持 Kotlin Multiplatform")
//        inceptionYear.set("2025")
//        url.set("https://github.com/annotation-engine/ktorfitx")
//        licenses {
//            license {
//                name.set("The Apache License, Version 2.0")
//                url.set("http://www.apache.org/licenses/LICENSE-2.0.txt")
//                distribution.set("http://www.apache.org/licenses/LICENSE-2.0.txt")
//            }
//        }
//        developers {
//            developer {
//                id.set("JarvisLi")
//                name.set("JarvisLi")
//                url.set("https://github.com/annotation-engine/ktorfitx")
//            }
//        }
//
//        scm {
//            url.set("https://github.com/annotation-engine/ktorfitx")
//            connection.set("scm:git:git://github.com/annotation-engine/ktorfitx.git")
//            developerConnection.set("scm:git:ssh://git@github.com:annotation-engine/ktorfitx.git")
//        }
//    }
//}