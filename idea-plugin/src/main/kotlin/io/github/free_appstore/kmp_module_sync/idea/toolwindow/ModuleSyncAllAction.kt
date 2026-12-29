package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.project.Project
import io.github.free_appstore.kmp_module_sync.idea.icons.PluginIcons
import io.github.free_appstore.kmp_module_sync.idea.module.SyncGradlePlugin
import io.github.free_appstore.kmp_module_sync.idea.module.SyncModuleScanner

/**
 * 工具窗口顶部的同步动作，点击后执行所有 source 模块的“同步 Main 源集至目标模块”任务。
 */
internal class ModuleSyncAllAction(
    private val project: Project,
    private val onSynced: () -> Unit
) : DumbAwareAction() {

    init {
        templatePresentation.icon = PluginIcons.Refresh
        templatePresentation.text = "同步 Main 源集至目标模块"
        templatePresentation.description = "同步所有 source 模块的 Main 源集至目标"
    }

    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.EDT

    override fun actionPerformed(e: AnActionEvent) {
        val modules = SyncModuleScanner.scan(project)
        val sourceModules = modules.filter { SyncGradlePlugin.SOURCE in it.plugins }
        if (sourceModules.isEmpty()) return
        SyncTaskRunner.syncAllMainSourceSetsToTarget(project, sourceModules) {
            onSynced()
        }
    }
}
