package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import com.intellij.icons.AllIcons
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.project.Project

/**
 * 工具窗口顶部的刷新动作，点击后重新扫描并刷新下方的依赖与版本号。
 */
internal class ModuleRefreshAction(
    private val project: Project,
    private val onRefresh: () -> Unit
) : DumbAwareAction() {

    init {
        templatePresentation.icon = AllIcons.Actions.Refresh
        templatePresentation.text = "刷新依赖和版本号"
        templatePresentation.description = "刷新依赖和版本号"
    }

    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.EDT

    override fun actionPerformed(e: AnActionEvent) {
        val result = runCatching { onRefresh() }
        if (result.isSuccess) {
            notify("刷新成功", NotificationType.INFORMATION)
        } else {
            LOG.warn("Failed to refresh dependencies and versions", result.exceptionOrNull())
            notify("刷新失败", NotificationType.ERROR)
        }
    }

    private fun notify(message: String, type: NotificationType) {
        NotificationGroupManager.getInstance()
            .getNotificationGroup(NOTIFICATION_GROUP_ID)
            .createNotification(message, type)
            .notify(project)
    }

    companion object {
        private val LOG = Logger.getInstance(ModuleRefreshAction::class.java)
        private const val NOTIFICATION_GROUP_ID = "KMP Module Sync"
    }
}
