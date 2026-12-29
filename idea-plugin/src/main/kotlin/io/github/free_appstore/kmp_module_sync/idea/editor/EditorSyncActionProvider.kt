package io.github.free_appstore.kmp_module_sync.idea.editor

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.markup.InspectionWidgetActionProvider
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.project.Project
import io.github.free_appstore.kmp_module_sync.idea.icons.PluginIcons
import io.github.free_appstore.kmp_module_sync.idea.toolwindow.ModuleSyncStatus
import io.github.free_appstore.kmp_module_sync.idea.toolwindow.SyncTaskRunner
import java.nio.file.Path

/**
 * 在 source 模块的 commonMain/commonTest 文件编辑器右上角提供同步图标。
 */
internal class EditorSyncActionProvider : InspectionWidgetActionProvider {

    override fun createAction(editor: Editor): AnAction? {
        val project = editor.project ?: return null
        if (project.isDefault) return null
        val virtualFile = editor.virtualFile ?: return null
        val path = runCatching {
            Path.of(virtualFile.path).toAbsolutePath().normalize()
        }.getOrNull() ?: return null
        if (EditorSyncService.sourceSetNameOf(path) == null) return null
        val service = project.getService(EditorSyncService::class.java) ?: return null
        return EditorSyncAction(editor, project, service)
    }
}

/**
 * 编辑器右上角的同步动作：未同步时显示，已同步时隐藏。
 */
internal class EditorSyncAction(
    private val editor: Editor,
    private val project: Project,
    private val service: EditorSyncService
) : DumbAwareAction() {

    init {
        templatePresentation.icon = PluginIcons.RefreshKotlin
    }

    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.EDT

    override fun update(e: AnActionEvent) {
        val target = editor.virtualFile?.let { service.resolve(it.path) }
        if (target == null) {
            e.presentation.isVisible = false
            e.presentation.isEnabled = false
            return
        }
        val visible = service.status(target) != ModuleSyncStatus.SYNCED
        e.presentation.isVisible = visible
        e.presentation.isEnabled = visible
        if (visible) {
            val label = if (target.sourceSetName == EditorSyncService.COMMON_TEST) {
                "同步 Test 源集至目标模块"
            } else {
                "同步 Main 源集至目标模块"
            }
            e.presentation.icon = PluginIcons.RefreshKotlin
            e.presentation.text = label
            e.presentation.description = label
        }
    }

    override fun actionPerformed(e: AnActionEvent) {
        val target = editor.virtualFile?.let { service.resolve(it.path) } ?: return
        val onSuccess = { service.refreshStatuses() }
        if (target.sourceSetName == EditorSyncService.COMMON_TEST) {
            SyncTaskRunner.syncTestSourceSetsToTarget(project, target.sourceModule, onSuccess)
        } else {
            SyncTaskRunner.syncMainSourceSetsToTarget(project, target.sourceModule, onSuccess)
        }
    }
}
