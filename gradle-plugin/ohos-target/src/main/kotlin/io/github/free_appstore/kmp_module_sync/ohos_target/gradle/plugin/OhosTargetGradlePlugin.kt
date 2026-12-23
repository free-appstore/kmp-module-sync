package io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin

import io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin.task.registerPublishDebugBinariesToHarmonyAppTask
import io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin.task.registerPublishReleaseBinariesToHarmonyAppTask
import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.LocalizedMessage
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

    override fun apply(target: Project) {
        val ext = target.extensions.create<OhosTargetExtension>("moduleSyncOhosTarget")
        target.afterEvaluate {
            LocalizedMessage.currentLocale.set(ext.locale.get())
            val sourceProjectPath = this.getAndCheckSourceProjectPath(ext.sourceProjectPath.orNull)
                ?: return@afterEvaluate

            configureKotlinMultiplatform(sourceProjectPath) ?: return@afterEvaluate
            configureCompose() ?: return@afterEvaluate

            if (!pluginManager.hasPlugin("org.jetbrains.kotlin.plugin.compose")) {
                this.logger.error(PLUGIN_NOT_APPLIED.get("org.jetbrains.kotlin.plugin.compose"))
                return@afterEvaluate
            }

            registerPublishDebugBinariesToHarmonyAppTask(target)
            registerPublishReleaseBinariesToHarmonyAppTask(target)
        }
    }

    private fun Project.configureKotlinMultiplatform(sourceProjectPath: File): Unit? {
        if (!pluginManager.hasPlugin("org.jetbrains.kotlin.multiplatform")) {
            this.logger.error(PLUGIN_NOT_APPLIED.get("org.jetbrains.kotlin.multiplatform"))
            return null
        }
        val kmp = this.extensions.getByType<KotlinMultiplatformExtension>()
        val ohosTargets = kmp.targets
            .filter { it.name.contains("ohos", ignoreCase = true) }
            .filterIsInstance<KotlinNativeTarget>()
        if (ohosTargets.isEmpty()) {
            this.logger.error(OHOS_TARGET_NOT_FOUND.get("org.jetbrains.kotlin.multiplatform"))
            return null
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

        ohosTargets.forEach { ohosTarget ->
            ohosTarget.compilations.getByName("main") {
                cinterops.create("resource") {
                    defFile(sourceProjectPath.resolve("src/ohosMain/cinterop/resource.def"))
                    includeDirs(sourceProjectPath.resolve("src/ohosMain/cinterop/include"))
                }
            }
        }

        return Unit
    }

    private fun Project.configureCompose(): Unit? {
        if (!pluginManager.hasPlugin("org.jetbrains.compose")) {
            this.logger.error(PLUGIN_NOT_APPLIED.get("org.jetbrains.compose"))
            return null
        }
        val compose = this.extensions.getByType<ComposeExtension>()
        val resources = compose.extensions.getByType<ResourcesExtension>()
        resources.customDirectory(
            sourceSetName = "commonMain",
            directoryProvider = layout.buildDirectory.dir("generated/kmpModuleSync/src/commonMain/composeResources")
        )
        return Unit
    }
}