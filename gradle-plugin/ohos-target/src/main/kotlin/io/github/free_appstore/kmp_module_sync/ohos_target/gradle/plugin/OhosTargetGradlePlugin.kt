@file:Suppress("UnstableApiUsage")

package io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin

import io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin.configuration.configureCompose
import io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin.configuration.configureKotlinMultiplatform
import io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin.task.registerPublishDebugBinariesToHarmonyAppTask
import io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin.task.registerPublishReleaseBinariesToHarmonyAppTask
import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.LocalizedTextBuilder
import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.ProjectWrapper
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.create

@Suppress("unused")
internal class OhosTargetGradlePlugin : Plugin<Project> {

    private val packageNameRegex = """^[a-zA-Z_][a-zA-Z0-9_]*(\.[a-zA-Z_][a-zA-Z0-9_]*)*$""".toRegex()

    override fun apply(target: Project) {
        val ext = target.extensions.create<OhosTargetExtension>("moduleSyncOhosTarget")
        target.afterEvaluate {
            LocalizedTextBuilder.locale.set(ext.locale.get())
            with(ProjectWrapper(target)) {
                val sourceProjectPath = getAndCheckSourceProjectPath(ext.sourceProjectPath.orNull)

                configureKotlinMultiplatform(sourceProjectPath)
                configureCompose()

                if (ext.harmonyApp.enabled.get()) {
                    val harmonyAppProjectPath = getAndCheckHarmonyAppProjectPath(ext.harmonyApp)
                    registerPublishDebugBinariesToHarmonyAppTask(harmonyAppProjectPath)
                    registerPublishReleaseBinariesToHarmonyAppTask(harmonyAppProjectPath)
                }
            }
        }
    }
}