package io.github.free_appstore.kmp.module_sync.source.gradle.plugin

import io.github.free_appstore.kmp.module_sync.source.gradle.plugin.task.registerSyncCommonMainToTarget
import io.github.free_appstore.kmp.module_sync.source.gradle.plugin.task.registerSyncCommonTestToTarget
import io.github.free_appstore.kmp.module_sync.source.gradle.plugin.task.registerSyncCommonToTarget
import io.github.free_appstore.kmp.module_sync.util.gradle.plugin.LocalizedMessage
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.create

@Suppress("unused")
class SourceGradlePlugin : Plugin<Project> {

    override fun apply(target: Project) {
        val ext = target.extensions.create<SourceExtension>("moduleSyncSource")
        target.afterEvaluate {
            LocalizedMessage.currentLocale.set(ext.locale.get())
            this.getAndCheckTargetProjectPath(ext.targetProjectPath.orNull)
        }

        target.tasks.registerSyncCommonToTarget(target)
        target.tasks.registerSyncCommonMainToTarget(target)
        target.tasks.registerSyncCommonTestToTarget(target)
    }
}