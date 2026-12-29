package io.github.free_appstore.kmp_module_sync.source.gradle.plugin

import io.github.free_appstore.kmp_module_sync.source.gradle.plugin.configuration.configureKotlinMultiplatform
import io.github.free_appstore.kmp_module_sync.source.gradle.plugin.task.registerSyncMainSourceSetsToTarget
import io.github.free_appstore.kmp_module_sync.source.gradle.plugin.task.registerSyncTestSourceSetsToTarget
import io.github.free_appstore.kmp_module_sync.source.gradle.plugin.task.registerSyncSourceSetsToTarget
import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.LocalizedTextBuilder
import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.ProjectWrapper
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.create

@Suppress("unused")
internal class SourceGradlePlugin : Plugin<Project> {

    override fun apply(target: Project) {
        val ext = target.extensions.create<SourceExtension>("moduleSyncSource")
        target.afterEvaluate {
            LocalizedTextBuilder.locale.set(ext.locale.get())
            with(ProjectWrapper(target)) {
                if (ext.commonExtra.enabled.get()) {
                    configureKotlinMultiplatform(ext)
                }

                val targetProjectPath = this.getAndCheckTargetProjectPath(ext)
                registerSyncSourceSetsToTarget(targetProjectPath)
                registerSyncMainSourceSetsToTarget(targetProjectPath)
                registerSyncTestSourceSetsToTarget(targetProjectPath)
            }
        }
    }
}