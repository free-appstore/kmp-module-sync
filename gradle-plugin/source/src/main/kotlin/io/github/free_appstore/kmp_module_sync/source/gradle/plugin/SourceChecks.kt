package io.github.free_appstore.kmp_module_sync.source.gradle.plugin

import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.PluginIds
import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.ProjectWrapper
import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.message
import org.gradle.kotlin.dsl.findByType
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

internal fun ProjectWrapper.getAndCheckTargetProjectPath(ext: SourceExtension) = configure {
    val targetProjectPath = ext.targetProjectPath.orNull
    if (targetProjectPath.isNullOrBlank()) {
        throw SourceGradleException(TARGET_PROJECT_PATH_EMPTY.message())
    }
    val targetProjectDir = file(targetProjectPath)
    if (!targetProjectDir.exists()) {
        throw SourceGradleException(TARGET_PROJECT_PATH_NOT_EXISTS.message(targetProjectDir.path))
    }
    targetProjectDir
}

internal fun ProjectWrapper.getAndCheckCommonExtraConfig(ext: SourceExtension) = configure {
    val config = ext.commonExtra
    val targetName = config.sourceSetGroupName.get()
    val kmp = this.extensions.findByType<KotlinMultiplatformExtension>()
        ?: throw SourceGradleException(PLUGIN_NOT_APPLIED.message(PluginIds.KOTLIN_MULTIPLATFORM))
    val disallowedTargetNames = kmp.sourceSets.names.map {
        it.removeSuffix("Main")
            .removeSuffix("Test")
    }.toSet() + "metadata"
    if (targetName in disallowedTargetNames) {
        val arg = DisallowedCommonExtraTargetNameArg(targetName, disallowedTargetNames)
        throw SourceGradleException(DISALLOWED_COMMON_EXTRA_SOURCE_SET_NAME.message(arg))
    }
    config
}