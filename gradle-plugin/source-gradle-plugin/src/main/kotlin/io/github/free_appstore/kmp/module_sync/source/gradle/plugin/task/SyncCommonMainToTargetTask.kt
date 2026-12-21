package io.github.free_appstore.kmp.module_sync.source.gradle.plugin.task

import io.github.free_appstore.kmp.module_sync.source.gradle.plugin.SourceExtension
import io.github.free_appstore.kmp.module_sync.util.gradle.plugin.resolvePath
import org.gradle.api.Project
import org.gradle.api.tasks.Copy
import org.gradle.api.tasks.TaskContainer
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register

/**
 * 同步 commonMain 到 target 项目中去
 */
fun TaskContainer.registerSyncCommonMainToTarget(project: Project) {
    this.register<Copy>("syncCommonMainToTarget") {
        group = "kmp module sync: source"
        val ext = project.extensions.getByType<SourceExtension>()
        val targetProjectPath = project.resolvePath(ext.targetProjectPath.get())

        val targetBuildDir = targetProjectPath.resolve("build")
        val kmpModuleSyncDir = targetBuildDir.resolve("kmpModuleSync")
        from(project.layout.projectDirectory.dir("src/commonMain"))
        into(kmpModuleSyncDir.resolve("src/commonMain"))

        doFirst {
            kmpModuleSyncDir.deleteRecursively()
        }
    }
}