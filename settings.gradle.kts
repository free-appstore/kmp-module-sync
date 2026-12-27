@file:Suppress("UnstableApiUsage")

rootProject.name = "kmp-module-sync"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    includeBuild("gradle-plugin")

    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

includeBuild("harmony-app")
includeBuild("gradle-plugin")
includeBuild("idea-plugin")

include(":kmp-app:androidApp")
include(":kmp-app:desktopApp")
include(":kmp-app:webApp")
include(":kmp-app:shared")
include(":kmp-app:core")
include(":kmp-app:base")