package io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin

import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.resolvePath
import org.gradle.api.Project
import java.io.File

internal fun Project.getAndCheckSourceProjectPath(sourceProjectPath: String?): File? {
    if (sourceProjectPath.isNullOrBlank()) {
        this.logger.error(SOURCE_PROJECT_PATH_EMPTY.get())
        return null
    }
    val sourceProjectDir = this.resolvePath(sourceProjectPath)
    if (!sourceProjectDir.exists()) {
        this.logger.error(SOURCE_PROJECT_PATH_NOT_EXISTS.get(sourceProjectDir.path))
    }
    return sourceProjectDir
}