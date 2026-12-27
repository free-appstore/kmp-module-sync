package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.*
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.IconLoader
import com.intellij.ui.treeStructure.Tree
import io.github.free_appstore.kmp_module_sync.idea.settings.KmpModuleSyncConfigurable
import java.awt.event.MouseEvent

/**
 * 工具窗口顶部的设置动作，点击后展示依赖展示方式开关。
 */
internal class ModuleSettingsAction(
    private val tree: Tree,
    private val project: Project,
    private val isGroupDependencies: () -> Boolean,
    private val onGroupDependenciesChanged: (Boolean) -> Unit,
    private val isOpenRunWindowOnStart: () -> Boolean,
    private val onOpenRunWindowOnStartChanged: (Boolean) -> Unit
) : DumbAwareAction() {

    init {
        templatePresentation.icon = AllIcons.General.Settings
        templatePresentation.text = "KMP Module Sync 设置"
        templatePresentation.description = "KMP Module Sync 设置"
    }

    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.EDT

    override fun actionPerformed(e: AnActionEvent) {
        val toggleAction = object : ToggleAction(
            "依赖项按组分类",
            "开启后依赖项按 group 分类显示，关闭后合并显示 group:name",
            null
        ) {
            override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.EDT

            override fun isSelected(e: AnActionEvent): Boolean = isGroupDependencies()

            override fun setSelected(e: AnActionEvent, state: Boolean) {
                onGroupDependenciesChanged(state)
            }
        }
        val openRunWindowToggleAction = object : ToggleAction(
            "启动时打开运行窗口",
            "开启后执行同步或发布任务时会自动打开“运行”工具窗口",
            null
        ) {
            override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.EDT

            override fun isSelected(e: AnActionEvent): Boolean = isOpenRunWindowOnStart()

            override fun setSelected(e: AnActionEvent, state: Boolean) {
                onOpenRunWindowOnStartChanged(state)
            }
        }
        val openSettingsAction = object : DumbAwareAction() {
            init {
                templatePresentation.icon =
                    IconLoader.getIcon("/icons/kmpModuleSettings.svg", ModuleSettingsAction::class.java)
                templatePresentation.text = "KMP Module Sync 设置"
                templatePresentation.description = "打开 KMP Module Sync 设置"
            }

            override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.EDT

            override fun actionPerformed(e: AnActionEvent) {
                ShowSettingsUtil.getInstance()
                    .showSettingsDialog(project, KmpModuleSyncConfigurable::class.java)
            }
        }
        val actionGroup = DefaultActionGroup().apply {
            add(toggleAction)
            add(openRunWindowToggleAction)
            addSeparator()
            add(openSettingsAction)
        }
        val popupMenu = ActionManager.getInstance().createActionPopupMenu(
            ActionPlaces.TOOLWINDOW_POPUP,
            actionGroup
        )
        popupMenu.setTargetComponent(tree)
        val component = (e.inputEvent as? MouseEvent)?.component ?: tree
        popupMenu.component.show(component, 0, component.height)
    }
}
