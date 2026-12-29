package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import com.intellij.openapi.project.Project
import com.intellij.ui.treeStructure.Tree
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.SwingUtilities
import javax.swing.tree.DefaultMutableTreeNode

/**
 * 双击本地 project 依赖模块名称，快速定位到模块目录。
 */
internal class LocalDependencyModuleDoubleClickHandler(
    private val tree: Tree,
    private val project: Project
) : MouseAdapter() {

    override fun mouseClicked(e: MouseEvent) {
        if (!SwingUtilities.isLeftMouseButton(e) || e.clickCount != 2) return
        val row = findRowAtY(e.y) ?: return
        val path = tree.getPathForRow(row) ?: return
        val rowBounds = tree.getRowBounds(row) ?: return
        val node = path.lastPathComponent as? DefaultMutableTreeNode ?: return
        if (node.userObject !is LocalModuleTreeNode) return
        val renderer = tree.cellRenderer as? ModuleTreeCellRenderer ?: return
        val module = renderer.localDependencyModuleAt(
            tree = tree,
            value = node,
            localX = e.x - rowBounds.x,
            row = row
        ) ?: return
        ModuleDirectoryNavigator.open(project, module.directoryPath)
    }

    private fun findRowAtY(y: Int): Int? {
        for (row in 0 until tree.rowCount) {
            val bounds = tree.getRowBounds(row) ?: continue
            if (y in bounds.y until bounds.y + bounds.height) {
                return row
            }
        }
        return null
    }
}
