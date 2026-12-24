package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.ui.treeStructure.Tree
import com.intellij.util.ui.tree.TreeUtil

/**
 * 展开全部节点。
 */
internal class ModuleExpandAllAction(
    private val tree: Tree
) : DumbAwareAction() {

    init {
        templatePresentation.icon = AllIcons.Actions.Expandall
        templatePresentation.text = "展开全部"
        templatePresentation.description = "展开全部"
    }

    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.EDT

    override fun actionPerformed(e: AnActionEvent) {
        TreeUtil.expandAll(tree)
    }
}

/**
 * 折叠全部节点。
 */
internal class ModuleCollapseAllAction(
    private val tree: Tree
) : DumbAwareAction() {

    init {
        templatePresentation.icon = AllIcons.Actions.Collapseall
        templatePresentation.text = "折叠全部"
        templatePresentation.description = "折叠全部"
    }

    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.EDT

    override fun actionPerformed(e: AnActionEvent) {
        val paths = (0 until tree.rowCount).mapNotNull { tree.getPathForRow(it) }
        paths.asReversed().forEach { tree.collapsePath(it) }
    }
}
