package io.github.free_appstore.kmp_module_sync.source.gradle.plugin

import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.resolvePath
import org.gradle.api.Project
import java.io.File

internal fun Project.getAndCheckTargetProjectPath(targetProjectPath: String?): File? {
    if (targetProjectPath.isNullOrBlank()) {
        this.logger.error(TARGET_PROJECT_PATH_EMPTY.get())
        return null
    }
    val targetProjectDir = this.resolvePath(targetProjectPath)
    if (!targetProjectDir.exists()) {
        this.logger.error(TARGET_PROJECT_PATH_NOT_EXISTS.get(targetProjectDir.path))
    }
    return targetProjectDir
}