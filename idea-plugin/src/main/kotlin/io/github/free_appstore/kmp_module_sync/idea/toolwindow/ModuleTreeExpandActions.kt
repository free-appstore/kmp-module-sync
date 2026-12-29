package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.ui.treeStructure.Tree
import com.intellij.util.ui.tree.TreeUtil
import io.github.free_appstore.kmp_module_sync.idea.icons.PluginIcons
import javax.swing.tree.TreeModel
import javax.swing.tree.TreePath

/**
 * 展开选中节点及其下面的全部内容。
 */
internal class ModuleExpandSelectedAction(
    private val tree: Tree
) : DumbAwareAction() {

    init {
        templatePresentation.icon = PluginIcons.Expandall
        templatePresentation.text = "展开选中"
        templatePresentation.description = "展开选中节点下面的全部内容"
    }

    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.EDT

    override fun update(e: AnActionEvent) {
        e.presentation.isEnabled = hasExpandableSelection(tree)
    }

    override fun actionPerformed(e: AnActionEvent) {
        expandSelected(tree)
    }
}

/**
 * 折叠选中节点及其下面的全部内容。
 */
internal class ModuleCollapseSelectedAction(
    private val tree: Tree
) : DumbAwareAction() {

    init {
        templatePresentation.icon = PluginIcons.Collapseall
        templatePresentation.text = "折叠选中"
        templatePresentation.description = "折叠选中节点下面的全部内容"
    }

    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.EDT

    override fun update(e: AnActionEvent) {
        e.presentation.isEnabled = hasExpandableSelection(tree)
    }

    override fun actionPerformed(e: AnActionEvent) {
        collapseSelected(tree)
    }
}

private fun hasExpandableSelection(tree: Tree): Boolean {
    val selectedPath = tree.selectionPath ?: return false
    val selectedNode = selectedPath.lastPathComponent ?: return false
    return tree.model.getChildCount(selectedNode) > 0
}

internal fun expandSelected(tree: Tree) {
    val selectedPath = tree.selectionPath ?: return
    val paths = collectSubtreePaths(tree.model, selectedPath)
    if (paths.isNotEmpty()) {
        TreeUtil.expandPaths(tree, paths)
    }
    tree.scrollPathToVisible(selectedPath)
}

internal fun collapseSelected(tree: Tree) {
    val selectedPath = tree.selectionPath ?: return
    val paths = collectSubtreePaths(tree.model, selectedPath)
    paths.asReversed().forEach { tree.collapsePath(it) }
    tree.scrollPathToVisible(selectedPath)
}

private fun collectSubtreePaths(model: TreeModel, path: TreePath): List<TreePath> {
    val paths = mutableListOf<TreePath>()
    collectSubtreePaths(model, path, paths)
    return paths
}

private fun collectSubtreePaths(model: TreeModel, path: TreePath, paths: MutableList<TreePath>) {
    val node = path.lastPathComponent ?: return
    val childCount = model.getChildCount(node)
    if (childCount == 0) return
    paths.add(path)
    for (index in 0 until childCount) {
        val child = model.getChild(node, index)
        collectSubtreePaths(model, path.pathByAddingChild(child), paths)
    }
}
