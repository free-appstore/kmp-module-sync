package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import com.intellij.icons.AllIcons
import com.intellij.openapi.util.IconLoader
import com.intellij.ui.ColoredTreeCellRenderer
import com.intellij.ui.SimpleTextAttributes
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import com.intellij.util.ui.tree.TreeUtil
import io.github.free_appstore.kmp_module_sync.idea.module.DependencyGroup
import io.github.free_appstore.kmp_module_sync.idea.module.SourceLocation
import io.github.free_appstore.kmp_module_sync.idea.module.SyncModulePair
import java.awt.Dimension
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import javax.swing.Icon
import javax.swing.JTree
import javax.swing.tree.DefaultMutableTreeNode

/**
 * 模块树节点渲染器。
 *
 * 配对节点在 source 与 ohos-target 模块路径之间绘制右箭头图标，绘制逻辑复用
 * ColoredTreeCellRenderer 的默认选中与前景色处理；依赖的 name 右侧依次展示 source 与
 * ohos-target 的版本号，版本号按列垂直对齐，缺失版本的一侧至少保留两个空格宽度。
 */
internal class ModuleTreeCellRenderer : ColoredTreeCellRenderer() {

    private var pairNode: PairTreeNode? = null
    private var dependencyNode: DependencyVersionTreeNode? = null
    private var cachedRoot: Any? = null
    private var cachedFont: Font? = null
    private var nameColumnWidth = 0
    private var sourceColumnWidth = 0
    private var canonicalRowX = 0
    private var currentRowX = 0

    init {
        isOpaque = false
    }

    override fun customizeCellRenderer(
        tree: JTree,
        value: Any?,
        selected: Boolean,
        expanded: Boolean,
        leaf: Boolean,
        row: Int,
        hasFocus: Boolean
    ) {
        pairNode = null
        dependencyNode = null
        ensureColumnWidths(tree)
        val treeNode = value as? DefaultMutableTreeNode
        currentRowX = if (treeNode != null) rowOffset(tree, row, treeNode) else 0
        val userObject = treeNode?.userObject ?: return
        when (userObject) {
            is PairTreeNode -> pairNode = userObject
            is DependencyScopeTreeNode -> {
                icon = LIBRARY_FOLDER_ICON
                append(scopeDisplayText(userObject), SimpleTextAttributes.REGULAR_ATTRIBUTES)
            }

            is DependencyGroupTreeNode -> {
                icon = groupIcon(userObject.group)
                append(groupDisplayText(userObject.group), SimpleTextAttributes.REGULAR_ATTRIBUTES)
            }
            is DependencyVersionTreeNode -> dependencyNode = userObject
            else -> append(userObject.toString(), SimpleTextAttributes.REGULAR_ATTRIBUTES)
        }
    }

    override fun doPaint(g: Graphics2D) {
        val pair = pairNode
        if (pair != null) {
            paintPair(g, pair)
            return
        }
        val dependency = dependencyNode
        if (dependency != null) {
            paintDependency(g, dependency)
            return
        }
        super.doPaint(g)
    }

    private fun paintPair(g: Graphics2D, node: PairTreeNode) {
        if (isOpaque) {
            paintBackground(g, 0, width, height)
        }
        val source = node.pair.source
        val target = node.pair.target
        val currentFont = font ?: return
        configureTextRendering(g)
        g.font = currentFont
        val metrics = g.fontMetrics
        val baseline = (height - metrics.height) / 2 + metrics.ascent
        var x = 0
        val moduleIcon = pairIcon(node.pair)
        moduleIcon.paintIcon(this, g, x, (height - moduleIcon.iconHeight) / 2)
        x += moduleIcon.iconWidth + JBUI.scale(4)
        if (source != null) {
            g.color = foreground
            g.drawString(source.relativePath, x, baseline)
            x += metrics.stringWidth(source.relativePath)
        }
        if (source != null && target != null) {
            val arrow = PAIR_ARROW_ICON
            val gap = JBUI.scale(6)
            x += gap
            arrow.paintIcon(this, g, x, (height - arrow.iconHeight) / 2)
            x += arrow.iconWidth + gap
        }
        if (target != null) {
            if (node.pair.isCinteropEnabled) {
                val cinteropIcon = CINTEROP_ICON
                cinteropIcon.paintIcon(this, g, x, (height - cinteropIcon.iconHeight) / 2)
                x += cinteropIcon.iconWidth + CINTEROP_ICON_GAP
            }
            g.color = foreground
            g.drawString(target.relativePath, x, baseline)
            x += metrics.stringWidth(target.relativePath)
        }
        val status = node.syncStatus
        x += STATUS_GAP
        g.color = if (status == ModuleSyncStatus.UNSYNCED) {
            UIUtil.getInactiveTextColor()
        } else {
            foreground
        }
        g.drawString(status.label, x, baseline)
    }

    private fun paintDependency(g: Graphics2D, node: DependencyVersionTreeNode) {
        if (isOpaque) {
            paintBackground(g, 0, width, height)
        }
        val currentFont = font ?: return
        configureTextRendering(g)
        g.font = currentFont
        g.color = foreground
        val metrics = g.fontMetrics
        val baseline = (height - metrics.height) / 2 + metrics.ascent
        val startX = JBUI.scale(3)
        val icon = dependencyIcon(node)
        val iconOffset = dependencyNameIconOffset(node)
        icon.paintIcon(this, g, startX, (height - icon.iconHeight) / 2)
        val shift = currentRowX - canonicalRowX
        val sourceX = startX - shift + nameColumnWidth
        val targetX = sourceX + sourceColumnWidth
        g.drawString(dependencyDisplayName(node), startX + iconOffset, baseline)
        node.dependency.sourceVersion?.let { g.drawString(it, sourceX, baseline) }
        node.dependency.targetVersion?.let { g.drawString(it, targetX, baseline) }
    }

    private fun configureTextRendering(g: Graphics2D) {
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.setRenderingHint(
            RenderingHints.KEY_FRACTIONALMETRICS,
            RenderingHints.VALUE_FRACTIONALMETRICS_OFF
        )
    }

    fun invalidateColumnWidths() {
        cachedRoot = null
    }

    /**
     * 根据点击位置判断是否命中 source 或 ohos-target 版本号，并返回对应定义位置。
     */
    fun versionLocationAt(
        tree: JTree,
        value: Any?,
        localX: Int,
        row: Int
    ): SourceLocation? {
        val treeNode = value as? DefaultMutableTreeNode ?: return null
        val node = treeNode.userObject as? DependencyVersionTreeNode ?: return null
        ensureColumnWidths(tree)
        val metrics = getFontMetrics(font ?: tree.font)
        val startX = JBUI.scale(3)
        val shift = rowOffset(tree, row, treeNode) - canonicalRowX
        val sourceX = startX - shift + nameColumnWidth
        val targetX = sourceX + sourceColumnWidth
        val dependency = node.dependency
        val hitPadding = JBUI.scale(2)
        dependency.sourceVersion?.let { version ->
            val width = metrics.stringWidth(version)
            if (localX in (sourceX - hitPadding) until (sourceX + width + hitPadding)) {
                return dependency.sourceLocation
            }
        }
        dependency.targetVersion?.let { version ->
            val width = metrics.stringWidth(version)
            if (localX in (targetX - hitPadding) until (targetX + width + hitPadding)) {
                return dependency.targetLocation
            }
        }
        return null
    }

    private fun ensureColumnWidths(tree: JTree) {
        val root = tree.model.root
        val currentFont = font ?: tree.font
        if (root === cachedRoot && currentFont == cachedFont) return
        cachedRoot = root
        cachedFont = currentFont
        val metrics = getFontMetrics(currentFont)
        val versionRows = mutableListOf<VersionRowInfo>()
        val textRows = mutableListOf<Pair<Int, Int>>()
        var maxSourceWidth = 0
        for (row in 0 until tree.rowCount) {
            val path = tree.getPathForRow(row) ?: continue
            val treeNode = path.lastPathComponent as? DefaultMutableTreeNode ?: continue
            val rowX = rowOffset(tree, row, treeNode)
            when (val userObject = treeNode.userObject) {
                is DependencyVersionTreeNode -> {
                    val nameWidth = dependencyNameIconOffset(userObject) +
                        metrics.stringWidth(dependencyDisplayName(userObject))
                    versionRows.add(VersionRowInfo(rowX, nameWidth))
                    userObject.dependency.sourceVersion?.let { sourceVersion ->
                        maxSourceWidth = maxOf(maxSourceWidth, metrics.stringWidth(sourceVersion))
                    }
                }
                is DependencyGroupTreeNode -> {
                    val width = groupIcon(userObject.group).iconWidth + JBUI.scale(2) +
                        metrics.stringWidth(groupDisplayText(userObject.group))
                    textRows.add(rowX to width)
                }
                is DependencyScopeTreeNode -> {
                    val width = LIBRARY_FOLDER_ICON.iconWidth + JBUI.scale(2) +
                        metrics.stringWidth(scopeDisplayText(userObject))
                    textRows.add(rowX to width)
                }
            }
        }
        val canonical = versionRows.minOfOrNull { it.rowX } ?: 0
        canonicalRowX = canonical
        var maxNameWidth = 0
        versionRows.forEach { info ->
            maxNameWidth = maxOf(maxNameWidth, info.rowX - canonical + info.width)
        }
        textRows.forEach { (rowX, width) ->
            maxNameWidth = maxOf(maxNameWidth, rowX - canonical + width)
        }
        val gap = metrics.stringWidth("    ")
        nameColumnWidth = maxNameWidth + gap
        sourceColumnWidth = if (maxSourceWidth > 0) maxSourceWidth + gap else 0
    }

    private fun rowOffset(tree: JTree, row: Int, node: DefaultMutableTreeNode): Int {
        val rowX = TreeUtil.getNodeRowX(tree, row)
        return if (rowX >= 0) rowX else node.level * JBUI.scale(20)
    }

    private data class VersionRowInfo(
        val rowX: Int,
        val width: Int
    )

    private fun pairIcon(pair: SyncModulePair): Icon =
        if (pair.isHarmonyAppEnabled) MODULE_GREEN_ICON else MODULE_ICON

    private fun dependencyDisplayName(node: DependencyVersionTreeNode): String =
        if (node.showGroup && !node.dependency.isPlugin) {
            "${node.dependency.group}:${node.dependency.name}"
        } else {
            node.dependency.name
        }

    private fun dependencyIcon(node: DependencyVersionTreeNode): javax.swing.Icon =
        if (node.dependency.isPlugin) GRADLE_ICON else LIBRARY_ICON

    private fun dependencyNameIconOffset(node: DependencyVersionTreeNode): Int =
        dependencyIcon(node).iconWidth + JBUI.scale(4)

    private fun groupIcon(group: DependencyGroup): javax.swing.Icon =
        if (group.isPluginGroup) GRADLE_ICON else LIBRARY_FOLDER_ICON

    private fun groupDisplayText(group: DependencyGroup): String =
        "${group.group} (${group.dependencies.size})"

    private fun scopeDisplayText(node: DependencyScopeTreeNode): String =
        "${node.scope} (${node.count})"

    override fun getPreferredSize(): Dimension {
        val pair = pairNode
        if (pair != null) {
            val currentFont = font ?: return super.getPreferredSize()
            val metrics = getFontMetrics(currentFont)
            val source = pair.pair.source
            val target = pair.pair.target
            val moduleIcon = pairIcon(pair.pair)
            var width = moduleIcon.iconWidth + JBUI.scale(4)
            var height = maxOf(metrics.height, moduleIcon.iconHeight)
            if (source != null) {
                width += metrics.stringWidth(source.relativePath)
            }
            if (source != null && target != null) {
                width += PAIR_ARROW_ICON.iconWidth + JBUI.scale(6) * 2
                height = maxOf(height, PAIR_ARROW_ICON.iconHeight)
            }
            if (target != null) {
                if (pair.pair.isCinteropEnabled) {
                    width += CINTEROP_ICON.iconWidth + CINTEROP_ICON_GAP
                    height = maxOf(height, CINTEROP_ICON.iconHeight)
                }
                width += metrics.stringWidth(target.relativePath)
            }
            width += STATUS_GAP
            width += metrics.stringWidth(pair.syncStatus.label)
            height = maxOf(height, metrics.height)
            return Dimension(width, height)
        }
        val dependency = dependencyNode
        if (dependency != null) {
            val currentFont = font ?: return super.getPreferredSize()
            val metrics = getFontMetrics(currentFont)
            val shift = currentRowX - canonicalRowX
            val startX = JBUI.scale(3)
            val nameWidth = dependencyNameIconOffset(dependency) +
                metrics.stringWidth(dependencyDisplayName(dependency))
            val targetWidth = dependency.dependency.targetVersion
                ?.let { metrics.stringWidth(it) }
                ?: 0
            val versionsWidth =
                startX - shift + nameColumnWidth + sourceColumnWidth + targetWidth
            val width = maxOf(startX + nameWidth, versionsWidth)
            return Dimension(width, metrics.height)
        }
        return super.getPreferredSize()
    }

    companion object {
        private val STATUS_GAP = JBUI.scale(12)
        private val CINTEROP_ICON_GAP = JBUI.scale(2)
        private val PAIR_ARROW_ICON = AllIcons.Actions.Forward
        private val MODULE_ICON =
            IconLoader.getIcon("/icons/module.svg", ModuleTreeCellRenderer::class.java)
        private val MODULE_GREEN_ICON =
            IconLoader.getIcon("/icons/module_green.svg", ModuleTreeCellRenderer::class.java)
        private val CINTEROP_ICON =
            IconLoader.getIcon("/icons/c.svg", ModuleTreeCellRenderer::class.java)
        private val GRADLE_ICON =
            IconLoader.getIcon("/icons/gradle.svg", ModuleTreeCellRenderer::class.java)
        private val LIBRARY_FOLDER_ICON =
            IconLoader.getIcon("/icons/libraryFolder.svg", ModuleTreeCellRenderer::class.java)
        private val LIBRARY_ICON =
            IconLoader.getIcon("/icons/library.svg", ModuleTreeCellRenderer::class.java)
    }
}
