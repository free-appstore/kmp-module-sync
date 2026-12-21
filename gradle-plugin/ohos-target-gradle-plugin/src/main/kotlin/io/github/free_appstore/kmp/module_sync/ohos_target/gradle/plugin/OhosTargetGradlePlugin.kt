package io.github.free_appstore.kmp.module_sync.ohos_target.gradle.plugin

import io.github.free_appstore.kmp.module_sync.util.gradle.plugin.LocalizedMessage
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.create

@Suppress("unused")
class OhosTargetGradlePlugin : Plugin<Project> {

    override fun apply(target: Project) {
        val ext = target.extensions.create<OhosTargetExtension>("moduleSyncOhosTarget")
        target.afterEvaluate {
            LocalizedMessage.currentLocale.set(ext.locale.get())
        }
    }
}