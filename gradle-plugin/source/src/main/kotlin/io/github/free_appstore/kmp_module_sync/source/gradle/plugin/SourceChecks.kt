package io.github.free_appstore.kmp_module_sync.source.gradle.plugin

import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.message
import org.gradle.api.Project
import java.io.File

internal fun Project.getAndCheckTargetProjectPath(targetProjectPath: String?): File {
    if (targetProjectPath.isNullOrBlank()) {
        throw SourceGradleException(TARGET_PROJECT_PATH_EMPTY.message())
    }
    val targetProjectDir = file(targetProjectPath)
    if (!targetProjectDir.exists()) {
        throw SourceGradleException(TARGET_PROJECT_PATH_NOT_EXISTS.message(targetProjectDir.path))
    }
    return targetProjectDir
}