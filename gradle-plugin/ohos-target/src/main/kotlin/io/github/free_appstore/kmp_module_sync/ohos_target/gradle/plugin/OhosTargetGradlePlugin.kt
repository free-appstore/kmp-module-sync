@file:Suppress("UnstableApiUsage")

package io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin

import io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin.task.registerPublishDebugBinariesToHarmonyAppTask
import io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin.task.registerPublishReleaseBinariesToHarmonyAppTask
import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.LocalizedTextBuilder
import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.PluginIds
import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.message
import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.resolutions
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.create
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.compose.ComposeExtension
import org.jetbrains.compose.resources.ResourcesExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget
import java.io.File

@Suppress("unused")
internal class OhosTargetGradlePlugin : Plugin<Project> {

    private val packageNameRegex = """^[a-zA-Z_][a-zA-Z0-9_]*(\.[a-zA-Z_][a-zA-Z0-9_]*)*$""".toRegex()

    override fun apply(target: Project) {
        val ext = target.extensions.create<OhosTargetExtension>("moduleSyncOhosTarget")
        target.afterEvaluate {
            LocalizedTextBuilder.locale.set(ext.locale.get())
            val sourceProjectPath = this.getAndCheckSourceProjectPath(ext.sourceProjectPath.orNull)
            val harmonyAppProjectPath = this.getAndCheckHarmonyAppProjectPath(ext.harmonyAppProjectPath.orNull)

            configureKotlinMultiplatform(sourceProjectPath)
            configureCompose()

            if (!pluginManager.hasPlugin(PluginIds.KOTLIN_COMPOSE)) {
                throw OhosTargetGradleException(PLUGIN_NOT_APPLIED.message(PluginIds.KOTLIN_COMPOSE))
            }

            if (harmonyAppProjectPath != null) {
                registerPublishDebugBinariesToHarmonyAppTask(target, harmonyAppProjectPath)
                registerPublishReleaseBinariesToHarmonyAppTask(target, harmonyAppProjectPath)
            }
        }
    }

    private fun Project.configureKotlinMultiplatform(sourceProjectPath: File) {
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
        val commonSourceSetNames = listOf("commonMain", "commonTest")
        commonSourceSetNames.forEach { sourceSetName ->
            kmp.sourceSets.findByName(sourceSetName)?.apply {
                listOf(kotlin, resources).forEach { set ->
                    val type = set.name.removePrefix(sourceSetName).trim()
                    val excludePath = buildDirectory.dir("src/$sourceSetName/$type").asFile.absolutePath
                    val srcDirs = set.srcDirs.filterNot { it.absolutePath == excludePath }
                    val syncSrcDir = buildDirectory.dir("generated/kmpModuleSync/src/$sourceSetName/$type").asFile
                    set.setSrcDirs(srcDirs + syncSrcDir)
                }
            }
        }

        val projectDirectory = this.layout.projectDirectory
        val allOhosSourceSetNames = listOf(
            "ohosMain", "ohosArm64Main", "ohosX64Main",
            "ohosTest", "ohosArm64Test", "ohosX64Test",
        )
        allOhosSourceSetNames.forEach { sourceSetName ->
            kmp.sourceSets.findByName(sourceSetName)?.apply {
                listOf(kotlin, resources).forEach { set ->
                    val type = set.name.removePrefix(sourceSetName).trim()
                    val excludePath = projectDirectory.dir("src/$sourceSetName/$type").asFile.absolutePath
                    val srcDirs = set.srcDirs.filterNot { it.absolutePath == excludePath }
                    val sourceSrcDir = sourceProjectPath.resolve("src/$sourceSetName/$type")
                    set.setSrcDirs(srcDirs + sourceSrcDir)
                }
            }
        }

        val ext = this.extensions.getByType<OhosTargetExtension>()
        val packageName = ext.packageName.orNull
            ?: throw OhosTargetGradleException(PACKAGE_NAME_NOT_CONFIGURED.message())

        if (packageName.isBlank()) {
            throw OhosTargetGradleException(PACKAGE_NAME_BLANK.message())
        }
        if (!packageName.matches(packageNameRegex)) {
            throw OhosTargetGradleException(PACKAGE_NAME_INVALID.message(packageName))
        }

        ohosTargets.forEach { ohosTarget ->
            ohosTarget.compilations.getByName("main") {
                cinterops.create("resource") {
                    defFile(sourceProjectPath.resolve("src/ohosMain/cinterop/resource.def"))
                    includeDirs(sourceProjectPath.resolve("src/ohosMain/cinterop/include"))
                    packageName(packageName)
                }
            }
        }
    }

    private fun Project.configureCompose() {
        if (!pluginManager.hasPlugin(PluginIds.COMPOSE)) {
            throw OhosTargetGradleException(PLUGIN_NOT_APPLIED.message(PluginIds.COMPOSE))
        }
        val compose = this.extensions.getByType<ComposeExtension>()
        val resources = compose.extensions.getByType<ResourcesExtension>()
        resources.customDirectory(
            sourceSetName = "commonMain",
            directoryProvider = layout.buildDirectory.dir("generated/kmpModuleSync/src/commonMain/composeResources")
        )
    }
}