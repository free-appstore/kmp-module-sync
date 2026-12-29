package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import com.intellij.ui.ColoredTreeCellRenderer
import com.intellij.ui.SimpleTextAttributes
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import com.intellij.util.ui.tree.TreeUtil
import io.github.free_appstore.kmp_module_sync.idea.icons.PluginIcons
import io.github.free_appstore.kmp_module_sync.idea.module.DependencyGroup
import io.github.free_appstore.kmp_module_sync.idea.module.LocalModuleDependency
import io.github.free_appstore.kmp_module_sync.idea.module.SourceLocation
import io.github.free_appstore.kmp_module_sync.idea.module.SyncModulePair
import java.awt.Dimension
import java.awt.Font
import java.awt.FontMetrics
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.util.IdentityHashMap
import javax.swing.Icon
import javax.swing.JTree
import javax.swing.plaf.basic.BasicTreeUI
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.TreePath

/**
 * 模块树节点渲染器。
 *
 * 配对节点在 source 与 ohos-target 模块路径之间绘制右箭头图标，绘制逻辑复用
 * ColoredTreeCellRenderer 的默认选中与前景色处理；依赖的 name 右侧依次展示 source 与
 * ohos-target 的版本号，版本号按列垂直对齐，缺失版本的一侧至少保留两个空格宽度。
 *
 * 当依赖分组展开显示版本号时，在包含这些版本号的公共父节点行右侧绘制灰色的
 * `source` / `ohos-target` 列标题，并与下方版本号列保持对齐。
 *
 * 本地 project 依赖在 `Dependencies Local` 树中按源集及 `source` / `ohos-target` 分类展示，
 * 使用与第三方依赖相同的图标，双击模块名称可定位到对应模块目录。
 */
internal class ModuleTreeCellRenderer : ColoredTreeCellRenderer() {

    private var pairNode: PairTreeNode? = null
    private var dependencyNode: DependencyVersionTreeNode? = null
    private var localDependencyNode: LocalModuleTreeNode? = null
    private var headerRow = false
    private var cachedRoot: Any? = null
    private var cachedFont: Font? = null
    private var cachedRowCount = -1
    private var headerNodes: List<DefaultMutableTreeNode> = emptyList()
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
        localDependencyNode = null
        headerRow = false
        ensureColumnWidths(tree)
        val treeNode = value as? DefaultMutableTreeNode
        currentRowX = if (treeNode != null) rowOffset(tree, row, treeNode) else 0
        headerRow = treeNode != null && headerNodes.any { it === treeNode }
        val userObject = treeNode?.userObject ?: return
        when (userObject) {
            is PairTreeNode -> pairNode = userObject
            is DependencyScopeTreeNode -> {
                icon = PluginIcons.LibraryFolder
                append(scopeDisplayText(userObject), SimpleTextAttributes.REGULAR_ATTRIBUTES)
            }

            is DependencyGroupTreeNode -> {
                icon = groupIcon(userObject.group)
                append(groupDisplayText(userObject.group), SimpleTextAttributes.REGULAR_ATTRIBUTES)
            }

            is DependencyVersionTreeNode -> dependencyNode = userObject
            is LocalModuleTreeNode -> localDependencyNode = userObject
            else -> append(userObject.toString(), SimpleTextAttributes.REGULAR_ATTRIBUTES)
        }
    }

    override fun doPaint(g: Graphics2D) {
        val pair = pairNode
        if (pair != null) {
            paintPair(g, pair)
            if (headerRow) paintHeaderLabels(g)
            return
        }
        val dependency = dependencyNode
        if (dependency != null) {
            paintDependency(g, dependency)
            return
        }
        val localDependency = localDependencyNode
        if (localDependency != null) {
            paintLocalDependency(g, localDependency)
            return
        }
        super.doPaint(g)
        if (headerRow) paintHeaderLabels(g)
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
            val arrow = PluginIcons.Forward
            val gap = JBUI.scale(6)
            x += gap
            arrow.paintIcon(this, g, x, (height - arrow.iconHeight) / 2)
            x += arrow.iconWidth + gap
        }
        if (target != null) {
            if (node.pair.isCinteropEnabled) {
                PluginIcons.C.paintIcon(this, g, x, (height - PluginIcons.C.iconHeight) / 2)
                x += PluginIcons.C.iconWidth + CINTEROP_ICON_GAP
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

    private fun paintHeaderLabels(g: Graphics2D) {
        val currentFont = font ?: return
        if (nameColumnWidth <= 0) return
        configureTextRendering(g)
        g.font = currentFont
        g.color = foreground
        val metrics = g.fontMetrics
        val baseline = (height - metrics.height) / 2 + metrics.ascent
        val startX = JBUI.scale(3)
        val shift = currentRowX - canonicalRowX
        val sourceX = startX - shift + nameColumnWidth
        val targetX = sourceX + sourceColumnWidth
        g.drawString(HEADER_SOURCE, sourceX, baseline)
        g.drawString(HEADER_TARGET, targetX, baseline)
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

    private fun paintLocalDependency(g: Graphics2D, node: LocalModuleTreeNode) {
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
        val icon = localDependencyIcon()
        icon.paintIcon(this, g, startX, (height - icon.iconHeight) / 2)
        val textStartX = startX + localDependencyIconOffset()
        g.drawString(node.module.moduleName, textStartX, baseline)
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
        cachedRowCount = -1
        headerNodes = emptyList()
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

    /**
     * 根据点击位置判断是否命中本地依赖模块名称，返回对应的模块信息用于目录定位。
     */
    fun localDependencyModuleAt(
        tree: JTree,
        value: Any?,
        localX: Int,
        row: Int
    ): LocalModuleDependency? {
        val treeNode = value as? DefaultMutableTreeNode ?: return null
        val node = treeNode.userObject as? LocalModuleTreeNode ?: return null
        val metrics = getFontMetrics(font ?: tree.font)
        val startX = JBUI.scale(3)
        val textStartX = startX + localDependencyIconOffset()
        val hitPadding = JBUI.scale(2)
        val nameStart = textStartX
        val nameEnd = nameStart + metrics.stringWidth(node.module.moduleName)
        return if (localX in (nameStart - hitPadding) until (nameEnd + hitPadding)) {
            node.module
        } else {
            null
        }
    }

    private fun ensureColumnWidths(tree: JTree) {
        val root = tree.model.root
        val currentFont = font ?: tree.font
        if (root === cachedRoot && currentFont == cachedFont && tree.rowCount == cachedRowCount) return
        cachedRoot = root
        cachedFont = currentFont
        cachedRowCount = tree.rowCount
        val metrics = getFontMetrics(currentFont)
        val versionRows = mutableListOf<VersionRowInfo>()
        val textRows = mutableListOf<Pair<Int, Int>>()
        val pairRows = mutableListOf<PairRowInfo>()
        var maxSourceWidth = 0
        val headerCommonPaths = IdentityHashMap<DefaultMutableTreeNode, List<DefaultMutableTreeNode>>()
        val headerPairOrder = mutableListOf<DefaultMutableTreeNode>()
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
                    recordHeaderParentNode(path, headerCommonPaths, headerPairOrder)
                }

                is DependencyGroupTreeNode -> {
                    val width = groupIcon(userObject.group).iconWidth + JBUI.scale(2) +
                            metrics.stringWidth(groupDisplayText(userObject.group))
                    textRows.add(rowX to width)
                }

                is DependencyScopeTreeNode -> {
                    val width = PluginIcons.LibraryFolder.iconWidth + JBUI.scale(2) +
                            metrics.stringWidth(scopeDisplayText(userObject))
                    textRows.add(rowX to width)
                }

                is PairTreeNode -> {
                    pairRows.add(PairRowInfo(treeNode, rowX, pairContentWidth(userObject, metrics)))
                }
            }
        }
        var canonical = Int.MAX_VALUE
        versionRows.forEach { canonical = minOf(canonical, it.rowX) }
        if (canonical == Int.MAX_VALUE) canonical = 0
        canonicalRowX = canonical
        val resolvedHeaderNodes = mutableListOf<DefaultMutableTreeNode>()
        headerPairOrder.forEach { pairNode ->
            val headerNode = headerCommonPaths[pairNode]?.lastOrNull() ?: return@forEach
            if (resolvedHeaderNodes.none { it === headerNode }) {
                resolvedHeaderNodes.add(headerNode)
            }
        }
        headerNodes = resolvedHeaderNodes
        var maxNameWidth = 0
        versionRows.forEach { info ->
            maxNameWidth = maxOf(maxNameWidth, info.rowX - canonical + info.width)
        }
        textRows.forEach { (rowX, width) ->
            maxNameWidth = maxOf(maxNameWidth, rowX - canonical + width)
        }
        if (headerNodes.isNotEmpty()) {
            pairRows.forEach { info ->
                if (headerNodes.any { it === info.node }) {
                    maxNameWidth = maxOf(maxNameWidth, info.rowX - canonical + info.width)
                }
            }
        }
        val gap = metrics.stringWidth("    ")
        nameColumnWidth = maxNameWidth + gap
        val headerPresent = headerNodes.isNotEmpty()
        val sourceHeaderWidth = if (headerPresent) metrics.stringWidth(HEADER_SOURCE) else 0
        sourceColumnWidth = if (maxSourceWidth > 0 || headerPresent) {
            maxOf(maxSourceWidth, sourceHeaderWidth) + gap
        } else {
            0
        }
    }

    private fun recordHeaderParentNode(
        path: TreePath,
        headerCommonPaths: IdentityHashMap<DefaultMutableTreeNode, List<DefaultMutableTreeNode>>,
        headerPairOrder: MutableList<DefaultMutableTreeNode>
    ) {
        val nodes = path.path.filterIsInstance<DefaultMutableTreeNode>()
        if (nodes.size < 2) return
        // 版本号节点本身不作为标题行，使用其父节点计算公共父节点。
        val parentNodes = nodes.dropLast(1)
        val pairNode = parentNodes.firstOrNull { it.userObject is PairTreeNode } ?: return
        val existing = headerCommonPaths[pairNode]
        if (existing == null) {
            headerCommonPaths[pairNode] = parentNodes
            headerPairOrder.add(pairNode)
            return
        }
        val commonLength = commonPrefixLength(existing, parentNodes)
        headerCommonPaths[pairNode] = existing.subList(0, commonLength).toList()
    }

    private fun commonPrefixLength(
        first: List<DefaultMutableTreeNode>,
        second: List<DefaultMutableTreeNode>
    ): Int {
        val limit = minOf(first.size, second.size)
        var index = 0
        while (index < limit && first[index] === second[index]) {
            index++
        }
        return index
    }

    private fun pairContentWidth(node: PairTreeNode, metrics: FontMetrics): Int {
        val pair = node.pair
        val source = pair.source
        val target = pair.target
        var width = pairIcon(pair).iconWidth + JBUI.scale(4)
        if (source != null) {
            width += metrics.stringWidth(source.relativePath)
        }
        if (source != null && target != null) {
            width += PluginIcons.Forward.iconWidth + JBUI.scale(6) * 2
        }
        if (target != null) {
            if (pair.isCinteropEnabled) {
                width += PluginIcons.C.iconWidth + CINTEROP_ICON_GAP
            }
            width += metrics.stringWidth(target.relativePath)
        }
        width += STATUS_GAP
        width += metrics.stringWidth(node.syncStatus.label)
        return width
    }

    private fun rowOffset(tree: JTree, row: Int, node: DefaultMutableTreeNode): Int {
        val path = tree.getPathForRow(row)
        val treeUI = tree.ui as? BasicTreeUI
        if (path != null && treeUI != null) {
            val depth = TreeUtil.getNodeDepth(tree, path) + TreeUtil.getDepthOffset(tree)
            return (treeUI.leftChildIndent + treeUI.rightChildIndent) * depth
        }
        return node.level * JBUI.scale(20)
    }

    private data class VersionRowInfo(
        val rowX: Int,
        val width: Int
    )

    private data class PairRowInfo(
        val node: DefaultMutableTreeNode,
        val rowX: Int,
        val width: Int
    )

    private fun localDependencyIcon(): Icon = PluginIcons.ShowLibraryContents

    private fun localDependencyIconOffset(): Int =
        localDependencyIcon().iconWidth + JBUI.scale(4)

    private fun pairIcon(pair: SyncModulePair): Icon =
        if (pair.isHarmonyAppEnabled) PluginIcons.RunFolder else PluginIcons.ModuleFolder

    private fun dependencyDisplayName(node: DependencyVersionTreeNode): String =
        if (node.showGroup && !node.dependency.isPlugin) {
            "${node.dependency.group}:${node.dependency.name}"
        } else {
            node.dependency.name
        }

    private fun dependencyIcon(node: DependencyVersionTreeNode): Icon =
        if (node.dependency.isPlugin) PluginIcons.Gradle else PluginIcons.ShowLibraryContents

    private fun dependencyNameIconOffset(node: DependencyVersionTreeNode): Int =
        dependencyIcon(node).iconWidth + JBUI.scale(4)

    private fun groupIcon(group: DependencyGroup): Icon =
        if (group.isPluginGroup) PluginIcons.Gradle else PluginIcons.LibraryFolder

    private fun groupDisplayText(group: DependencyGroup): String =
        "${group.group} (${group.dependencies.size})"

    private fun scopeDisplayText(node: DependencyScopeTreeNode): String =
        "${node.scope} (${node.count})"

    override fun getPreferredSize(): Dimension {
        val pair = pairNode
        if (pair != null) {
            val currentFont = font ?: return super.getPreferredSize()
            val metrics = getFontMetrics(currentFont)
            var width = pairContentWidth(pair, metrics)
            val moduleIcon = pairIcon(pair.pair)
            var height = maxOf(metrics.height, moduleIcon.iconHeight)
            if (pair.pair.source != null && pair.pair.target != null) {
                height = maxOf(height, PluginIcons.Forward.iconHeight)
            }
            if (pair.pair.target != null && pair.pair.isCinteropEnabled) {
                height = maxOf(height, PluginIcons.C.iconHeight)
            }
            if (headerRow) {
                width = maxOf(width, headerEndX(metrics))
            }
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
        val localDependency = localDependencyNode
        if (localDependency != null) {
            val currentFont = font ?: return super.getPreferredSize()
            val metrics = getFontMetrics(currentFont)
            val startX = JBUI.scale(3)
            val icon = localDependencyIcon()
            val textStartX = startX + localDependencyIconOffset()
            var width = startX + icon.iconWidth
            width = maxOf(width, textStartX + metrics.stringWidth(localDependency.module.moduleName))
            return Dimension(width, maxOf(metrics.height, icon.iconHeight))
        }
        val baseSize = super.getPreferredSize()
        if (!headerRow) return baseSize
        val currentFont = font ?: return baseSize
        val metrics = getFontMetrics(currentFont)
        return Dimension(maxOf(baseSize.width, headerEndX(metrics)), baseSize.height)
    }

    private fun headerEndX(metrics: FontMetrics): Int {
        val startX = JBUI.scale(3)
        val shift = currentRowX - canonicalRowX
        val sourceX = startX - shift + nameColumnWidth
        val targetX = sourceX + sourceColumnWidth
        return targetX + metrics.stringWidth(HEADER_TARGET) + startX
    }

    companion object {
        private const val HEADER_SOURCE = "source"
        private const val HEADER_TARGET = "ohos-target"
        private val STATUS_GAP = JBUI.scale(12)
        private val CINTEROP_ICON_GAP = JBUI.scale(4)
    }
}
