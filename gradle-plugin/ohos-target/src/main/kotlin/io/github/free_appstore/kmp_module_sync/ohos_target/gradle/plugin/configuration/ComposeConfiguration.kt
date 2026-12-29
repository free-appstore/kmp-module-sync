package io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin.configuration

import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.PluginIds
import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.ProjectWrapper
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.compose.ComposeExtension
import org.jetbrains.compose.resources.ResourcesExtension

internal fun ProjectWrapper.configureCompose() = configure {
    pluginManager.withPlugin(PluginIds.COMPOSE) {
        val compose = extensions.getByType<ComposeExtension>()
        val resources = compose.extensions.getByType<ResourcesExtension>()
        resources.customDirectory(
            sourceSetName = "commonMain",
            directoryProvider = layout.buildDirectory.dir("generated/kmpModuleSync/src/commonMain/composeResources")
        )
        resources.customDirectory(
            sourceSetName = "nativeMain",
            directoryProvider = layout.buildDirectory.dir("generated/kmpModuleSync/src/nativeMain/composeResources")
        )
    }
}