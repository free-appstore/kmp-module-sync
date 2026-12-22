package io.github.free_appstore.kmp.module_sync.source.gradle.plugin.task

import io.github.free_appstore.kmp.module_sync.source.gradle.plugin.SourceExtension
import io.github.free_appstore.kmp.module_sync.source.gradle.plugin.getAndCheckTargetProjectPath
import org.gradle.api.Project
import org.gradle.api.tasks.Sync
import org.gradle.api.tasks.TaskContainer
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register

fun TaskContainer.registerSyncCommonToTarget(project: Project) {
    this.register<Sync>("syncCommonToTarget") {
        group = "kmp module sync: source"
        dependsOn("syncCommonMainToTarget")
        dependsOn("syncCommonTestToTarget")
    }
}

/**
 * 同步 commonMain 到 target 项目中去
 */
fun TaskContainer.registerSyncCommonMainToTarget(project: Project) {
    this.register<Sync>("syncCommonMainToTarget") {
        group = "kmp module sync: source"
        val ext = project.extensions.getByType<SourceExtension>()

        logger.error(ext.targetProjectPath.orNull)
        val targetProjectPath = project.getAndCheckTargetProjectPath(ext.targetProjectPath.orNull)
            ?: return@register

        val kmpModuleSyncDir = targetProjectPath.resolve("build/generated/kmpModuleSync")

        from(project.layout.projectDirectory.dir("src/commonMain"))
        into(kmpModuleSyncDir.resolve("src/commonMain"))
    }
}

/**
 * 同步 commonTest 到 target 项目中去
 */
fun TaskContainer.registerSyncCommonTestToTarget(project: Project) {
    this.register<Sync>("syncCommonTestToTarget") {
        group = "kmp module sync: source"
        val ext = project.extensions.getByType<SourceExtension>()

        logger.error(ext.targetProjectPath.orNull)
        val targetProjectPath = project.getAndCheckTargetProjectPath(ext.targetProjectPath.orNull)
            ?: return@register

        val kmpModuleSyncDir = targetProjectPath.resolve("build/generated/kmpModuleSync")

        from(project.layout.projectDirectory.dir("src/commonTest"))
        into(kmpModuleSyncDir.resolve("src/commonTest"))
    }
}