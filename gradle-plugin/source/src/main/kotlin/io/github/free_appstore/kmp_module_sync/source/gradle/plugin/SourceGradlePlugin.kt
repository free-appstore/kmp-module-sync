package io.github.free_appstore.kmp_module_sync.source.gradle.plugin

import io.github.free_appstore.kmp_module_sync.source.gradle.plugin.task.registerSyncCommonMainToTarget
import io.github.free_appstore.kmp_module_sync.source.gradle.plugin.task.registerSyncCommonTestToTarget
import io.github.free_appstore.kmp_module_sync.source.gradle.plugin.task.registerSyncCommonToTarget
import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.LocalizedTextBuilder
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.create

@Suppress("unused")
internal class SourceGradlePlugin : Plugin<Project> {

    override fun apply(target: Project) {
        val ext = target.extensions.create<SourceExtension>("moduleSyncSource")
        target.afterEvaluate {
            LocalizedTextBuilder.locale.set(ext.locale.get())
            this.getAndCheckTargetProjectPath(ext.targetProjectPath.orNull)
        }

        registerSyncCommonToTarget(target)
        registerSyncCommonMainToTarget(target)
        registerSyncCommonTestToTarget(target)
    }
}