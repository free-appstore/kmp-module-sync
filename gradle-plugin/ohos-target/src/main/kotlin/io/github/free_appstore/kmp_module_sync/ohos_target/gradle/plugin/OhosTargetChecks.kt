package io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin

import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.message
import org.gradle.api.Project
import java.io.File

internal fun Project.getAndCheckSourceProjectPath(sourceProjectPath: String?): File {
    if (sourceProjectPath.isNullOrBlank()) {
        throw OhosTargetGradleException(SOURCE_PROJECT_PATH_EMPTY.message())
    }
    val sourceProjectPath = this.file(sourceProjectPath)
    if (!sourceProjectPath.exists()) {
        throw OhosTargetGradleException(SOURCE_PROJECT_PATH_NOT_EXISTS.message(sourceProjectPath.path))
    }
    return sourceProjectPath
}

internal fun Project.getAndCheckHarmonyAppProjectPath(harmonyApp: HarmonyAppConfig): File? {
    if (!harmonyApp.enabled.get()) return null
    val projectPath =
        harmonyApp.projectPath.orNull
            ?: throw OhosTargetGradleException(HARMONY_APP_PROJECT_NOT_CONFIGURED.message())
    if (projectPath.isBlank()) {
        throw OhosTargetGradleException(HARMONY_APP_PROJECT_PATH_BLANK.message())
    }
    val harmonyAppProjectPath = file(projectPath)
    if (!harmonyAppProjectPath.exists()) {
        throw OhosTargetGradleException(HARMONY_APP_PROJECT_PATH_NOT_EXISTS.message(harmonyAppProjectPath.path))
    }
    return harmonyAppProjectPath
}