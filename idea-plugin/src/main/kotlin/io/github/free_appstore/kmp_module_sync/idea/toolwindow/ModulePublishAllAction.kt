package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.project.Project
import io.github.free_appstore.kmp_module_sync.idea.module.SyncGradlePlugin
import io.github.free_appstore.kmp_module_sync.idea.module.SyncModuleScanner

/**
 * 工具窗口顶部的发布动作，点击后发布所有开启了 HarmonyApp 的 ohos-target 模块。
 */
internal class ModulePublishAllAction(
    private val project: Project,
    private val variant: PublishVariant
) : DumbAwareAction() {

    init {
        templatePresentation.icon = variant.icon
        templatePresentation.text = "发布 ${variant.label} 至 harmonyApp"
        templatePresentation.description = "发布 ${variant.label} 至所有开启了 harmonyApp 的模块"
    }

    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.EDT

    override fun actionPerformed(e: AnActionEvent) {
        val modules = SyncModuleScanner.scan(project)
        val targetModules = modules.filter {
            SyncGradlePlugin.OHOS_TARGET in it.plugins && it.harmonyAppEnabled
        }
        if (targetModules.isEmpty()) return
        SyncTaskRunner.publishAllToHarmonyApp(project, targetModules, variant)
    }
}
