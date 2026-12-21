package io.github.free_appstore.kmp.module_sync.source.gradle.plugin

import io.github.free_appstore.kmp.module_sync.source.gradle.plugin.task.registerSyncCommonMainToTarget
import io.github.free_appstore.kmp.module_sync.util.gradle.plugin.LocalizedMessage
import io.github.free_appstore.kmp.module_sync.util.gradle.plugin.resolvePath
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.create

@Suppress("unused")
class SourceGradlePlugin : Plugin<Project> {

    override fun apply(target: Project) {
        val ext = target.extensions.create<SourceExtension>("moduleSyncSource")
        target.afterEvaluate {
            LocalizedMessage.currentLocale.set(ext.locale.get())
            val targetProjectPath = ext.targetProjectPath.orNull
            if (targetProjectPath.isNullOrBlank()) {
                target.logger.error(TARGET_PROJECT_PATH_EMPTY.get())
                return@afterEvaluate
            }
            val targetProjectDir = this.resolvePath(targetProjectPath)
            if (!targetProjectDir.exists()) {
                target.logger.error(TARGET_PROJECT_PATH_NOT_EXISTS.get(targetProjectDir.path))
            }
        }

        target.tasks.registerSyncCommonMainToTarget(target)
    }
}