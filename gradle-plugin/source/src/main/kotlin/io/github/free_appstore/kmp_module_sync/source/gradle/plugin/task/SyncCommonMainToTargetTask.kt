package io.github.free_appstore.kmp_module_sync.source.gradle.plugin.task

import io.github.free_appstore.kmp_module_sync.source.gradle.plugin.SourceExtension
import io.github.free_appstore.kmp_module_sync.source.gradle.plugin.getAndCheckTargetProjectPath
import org.gradle.api.Project
import org.gradle.api.tasks.Sync
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register

/**
 * 同步 commonMain 和 commonTest 到 target 项目中去
 */
internal fun registerSyncCommonToTarget(target: Project) {
    target.tasks.register<Sync>("syncCommonToTarget") {
        group = "kmp module sync: source"
        val ext = target.extensions.getByType<SourceExtension>()
        val targetProjectPath = target.getAndCheckTargetProjectPath(ext.targetProjectPath.orNull)
            ?: return@register

        val kmpModuleSyncDir = targetProjectPath.resolve("build/generated/kmpModuleSync")

        into(kmpModuleSyncDir)

        from(target.layout.projectDirectory.dir("src/commonMain")) {
            into("src/commonMain")
        }
        from(target.layout.projectDirectory.dir("src/commonTest")) {
            into("src/commonTest")
        }
    }
}

/**
 * 同步 commonMain 到 target 项目中去
 */
internal fun registerSyncCommonMainToTarget(target: Project) {
    target.tasks.register<Sync>("syncCommonMainToTarget") {
        group = "kmp module sync: source"
        val ext = target.extensions.getByType<SourceExtension>()
        val targetProjectPath = target.getAndCheckTargetProjectPath(ext.targetProjectPath.orNull)
            ?: return@register

        val kmpModuleSyncDir = targetProjectPath.resolve("build/generated/kmpModuleSync")

        from(target.layout.projectDirectory.dir("src/commonMain"))
        into(kmpModuleSyncDir.resolve("src/commonMain"))
    }
}

/**
 * 同步 commonTest 到 target 项目中去
 */
internal fun registerSyncCommonTestToTarget(target: Project) {
    target.tasks.register<Sync>("syncCommonTestToTarget") {
        group = "kmp module sync: source"
        val ext = target.extensions.getByType<SourceExtension>()
        val targetProjectPath = target.getAndCheckTargetProjectPath(ext.targetProjectPath.orNull)
            ?: return@register

        val kmpModuleSyncDir = targetProjectPath.resolve("build/generated/kmpModuleSync")

        from(target.layout.projectDirectory.dir("src/commonTest"))
        into(kmpModuleSyncDir.resolve("src/commonTest"))
    }
}