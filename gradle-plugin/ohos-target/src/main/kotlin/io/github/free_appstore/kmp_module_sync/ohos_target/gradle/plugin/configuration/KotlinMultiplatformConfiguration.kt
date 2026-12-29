package io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin.configuration

import io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin.*
import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.PluginIds
import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.ProjectWrapper
import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.message
import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.resolutions
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget
import java.io.File

internal fun ProjectWrapper.configureKotlinMultiplatform(sourceProjectPath: File): Unit = configure {
    if (!pluginManager.hasPlugin(PluginIds.KOTLIN_MULTIPLATFORM)) {
        throw OhosTargetGradleException(PLUGIN_NOT_APPLIED.message(PluginIds.KOTLIN_MULTIPLATFORM))
    }
    val kmp = this.extensions.getByType<KotlinMultiplatformExtension>()
    val ohosTargets = kmp.targets
        .filter { it.name.contains("ohos", ignoreCase = true) }
        .filterIsInstance<KotlinNativeTarget>()
    if (ohosTargets.isEmpty()) {
        throw OhosTargetGradleException(OHOS_TARGET_NOT_FOUND.message(PluginIds.KOTLIN_MULTIPLATFORM))
    }
    val forbiddenTargets = kmp.targets
        .filterNot { it.name.contains("ohos", ignoreCase = true) }
        .filterNot { it.name == "metadata" }
    if (forbiddenTargets.isNotEmpty()) {
        throw OhosTargetGradleException(
            message = OHOS_PLUGIN_TARGET_FORBIDDEN.message(forbiddenTargets),
            resolutions = OHOS_PLUGIN_TARGET_FORBIDDEN.resolutions(forbiddenTargets)
        )
    }

    val buildDirectory = this.layout.buildDirectory.get()
    val syncedSourceSetNames = listOf("commonMain", "commonTest", "nativeMain", "nativeTest")
    syncedSourceSetNames.forEach { sourceSetName ->
        kmp.sourceSets.findByName(sourceSetName)?.apply {
            listOf(kotlin, resources).forEach { set ->
                val type = set.name.removePrefix(sourceSetName).trim()
                val excludePath = buildDirectory.dir("src/$sourceSetName/$type").asFile.absolutePath
                val srcDirs = set.srcDirs.filterNot { it.absolutePath == excludePath }
                val srcDir = buildDirectory.dir("generated/kmpModuleSync/src/$sourceSetName/$type").asFile
                set.setSrcDirs(srcDirs + srcDir)
            }
        }
    }

    val allOhosSourceSetNames = listOf(
        "ohosMain", "ohosArm64Main", "ohosX64Main",
        "ohosTest", "ohosArm64Test", "ohosX64Test",
    )
    allOhosSourceSetNames.forEach { sourceSetName ->
        kmp.sourceSets.findByName(sourceSetName)?.apply {
            listOf(kotlin, resources).forEach { set ->
                val type = set.name.removePrefix(sourceSetName).trim()
                val sourceSrcDir = sourceProjectPath.resolve("src/$sourceSetName/$type")
                set.srcDir(sourceSrcDir)
            }
        }
    }

    val ext = this.extensions.getByType<OhosTargetExtension>()
    ext.cinterop?.also { action ->
        ohosTargets.forEach { target ->
            target.compilations.getByName("main") {
                this.cinterops(action)
            }
        }
    }
}