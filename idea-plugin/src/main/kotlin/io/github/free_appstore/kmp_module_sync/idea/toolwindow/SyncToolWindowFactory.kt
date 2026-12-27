package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import com.intellij.openapi.Disposable
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.editor.event.DocumentEvent
import com.intellij.openapi.editor.event.DocumentListener
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.SimpleToolWindowPanel
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.openapi.vfs.newvfs.BulkFileListener
import com.intellij.openapi.vfs.newvfs.events.VFileEvent
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.intellij.ui.ScrollPaneFactory
import com.intellij.ui.content.ContentFactory
import com.intellij.ui.treeStructure.Tree
import com.intellij.util.Alarm
import io.github.free_appstore.kmp_module_sync.idea.module.DependencyGroup
import io.github.free_appstore.kmp_module_sync.idea.module.SyncModule
import io.github.free_appstore.kmp_module_sync.idea.module.SyncModulePair
import io.github.free_appstore.kmp_module_sync.idea.module.SyncModulePairing
import io.github.free_appstore.kmp_module_sync.idea.module.SyncModuleScanner
import io.github.free_appstore.kmp_module_sync.idea.settings.KmpModuleSyncSettings
import java.awt.BorderLayout
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicReference
import javax.swing.JComponent
import javax.swing.JPanel
import javax.swing.event.TreeExpansionEvent
import javax.swing.event.TreeExpansionListener
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeModel
import javax.swing.tree.TreePath

/**
 * KMP Module Sync 工具窗口工厂。
 *
 * 以树形结构展示 source 与 ohos-target 两两配对的模块及其按 group 聚合的 commonMain
 * 依赖版本对比，右键配对模块可执行同步与发布操作。
 */
internal class SyncToolWindowFactory : ToolWindowFactory, DumbAware {

    /**
     * 创建工具窗口内容。
     */
    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {
        val disposable = Disposer.newDisposable("KmpModuleSyncToolWindowContent")
        val contentComponent = createContentComponent(project, disposable)
        val content = ContentFactory.getInstance().createContent(contentComponent, "", false)
        content.setDisposer(disposable)
        toolWindow.contentManager.addContent(content)
    }

    private fun createContentComponent(project: Project, disposable: Disposable): JComponent {
        val renderer = ModuleTreeCellRenderer()
        val tree = createModulesTree(renderer)
        tree.addTreeExpansionListener(object : TreeExpansionListener {
            override fun treeExpanded(event: TreeExpansionEvent) {
                invalidateTreeLayout(tree, renderer)
            }

            override fun treeCollapsed(event: TreeExpansionEvent) {
                invalidateTreeLayout(tree, renderer)
            }
        })
        val settings = KmpModuleSyncSettings.getInstance()
        val watchedPaths = AtomicReference<List<Path>>(emptyList())
        fun refreshTree(groupDependencies: Boolean = settings.groupDependencies) {
            val modules = updateModulesTree(tree, project, groupDependencies)
            watchedPaths.set(ModuleSyncStatusWatcher.collectWatchedPaths(modules))
        }
        tree.addMouseListener(
            ModuleContextMenu(tree, project) {
                refreshTree()
            }
        )
        tree.addMouseListener(DependencyVersionDoubleClickHandler(tree, project))
        val refreshAction = ModuleRefreshAction(project) {
            refreshTree()
        }
        val settingsAction = ModuleSettingsAction(
            tree = tree,
            project = project,
            isGroupDependencies = { settings.groupDependencies },
            onGroupDependenciesChanged = { selected ->
                settings.groupDependencies = selected
            },
            isOpenRunWindowOnStart = { settings.openRunWindowOnStart },
            onOpenRunWindowOnStartChanged = { selected ->
                settings.openRunWindowOnStart = selected
            }
        )
        val statusRefreshAlarm = Alarm(Alarm.ThreadToUse.SWING_THREAD, project)
        fun scheduleStatusRefresh() {
            statusRefreshAlarm.cancelAllRequests()
            statusRefreshAlarm.addRequest(
                {
                    if (!project.isDisposed) {
                        ModuleSyncStatusWatcher.refreshSyncStatuses(tree)
                    }
                },
                STATUS_REFRESH_DELAY_MS.toLong()
            )
        }
        EditorFactory.getInstance().eventMulticaster.addDocumentListener(
            object : DocumentListener {
                override fun documentChanged(event: DocumentEvent) {
                    if (project.isDisposed) return
                    val currentWatchedPaths = watchedPaths.get()
                    if (currentWatchedPaths.isEmpty()) return
                    val virtualFile = FileDocumentManager.getInstance()
                        .getFile(event.document) ?: return
                    val documentPath = runCatching {
                        Path.of(virtualFile.path).normalize()
                    }.getOrNull() ?: return
                    if (!ModuleSyncStatusWatcher.isRelevantPathChange(
                            documentPath,
                            currentWatchedPaths
                        )
                    ) {
                        return
                    }
                    scheduleStatusRefresh()
                }
            },
            disposable
        )
        val messageBusConnection = ApplicationManager.getApplication().messageBus.connect(project)
        messageBusConnection.subscribe(
            KmpModuleSyncSettings.GROUP_DEPENDENCIES_CHANGED,
            object : KmpModuleSyncSettings.GroupDependenciesListener {
                override fun groupDependenciesChanged(enabled: Boolean) {
                    refreshTree(enabled)
                }
            }
        )
        messageBusConnection.subscribe(
            VirtualFileManager.VFS_CHANGES,
            object : BulkFileListener {
                override fun after(events: List<VFileEvent>) {
                    if (project.isDisposed) return
                    val currentWatchedPaths = watchedPaths.get()
                    if (currentWatchedPaths.isEmpty()) return
                    val relevant = events.any { event ->
                        val eventPath = runCatching {
                            Path.of(event.path).normalize()
                        }.getOrNull()
                        eventPath != null &&
                            ModuleSyncStatusWatcher.isRelevantPathChange(eventPath, currentWatchedPaths)
                    }
                    if (!relevant) return
                    scheduleStatusRefresh()
                }
            }
        )
        val panel = SimpleToolWindowPanel(true, true)
        val refreshToolbar = ActionManager.getInstance().createActionToolbar(
            "KmpModuleSyncToolWindowLeft",
            DefaultActionGroup().apply { add(refreshAction) },
            true
        )
        refreshToolbar.targetComponent = panel
        val settingsToolbar = ActionManager.getInstance().createActionToolbar(
            "KmpModuleSyncToolWindowRight",
            DefaultActionGroup().apply {
                add(ModuleExpandSelectedAction(tree))
                add(ModuleCollapseSelectedAction(tree))
                add(settingsAction)
            },
            true
        )
        settingsToolbar.targetComponent = panel
        val toolbarPanel = JPanel(BorderLayout()).apply {
            isOpaque = false
            add(refreshToolbar.component, BorderLayout.WEST)
            add(settingsToolbar.component, BorderLayout.EAST)
        }
        panel.toolbar = toolbarPanel
        @Suppress("UsePropertyAccessSyntax")
        panel.setContent(ScrollPaneFactory.createScrollPane(tree))
        refreshTree()
        return panel
    }

    private fun invalidateTreeLayout(tree: Tree, renderer: ModuleTreeCellRenderer) {
        renderer.invalidateColumnWidths()
        tree.invalidate()
        tree.repaint()
    }

    private fun createModulesTree(renderer: ModuleTreeCellRenderer): Tree = Tree().apply {
        isOpaque = false
        isRootVisible = false
        showsRootHandles = true
        cellRenderer = renderer
    }

    private fun updateModulesTree(
        tree: Tree,
        project: Project,
        groupDependencies: Boolean
    ): List<SyncModule> {
        val expandedKeys = captureExpandedKeys(tree)
        val modules = SyncModuleScanner.scan(project)
        val root = DefaultMutableTreeNode()
        val pairs = SyncModulePairing.pair(modules)
            .sortedWith(
                compareBy<SyncModulePair>(
                    { if (it.isHarmonyAppEnabled) 0 else 1 },
                    {
                        (it.source?.relativePath ?: it.target?.relativePath.orEmpty())
                            .lowercase()
                    }
                )
            )
        pairs.forEach { pair ->
            val pairNode = PairTreeNode(
                pair,
                ModuleSyncStatusEvaluator.evaluate(pair, ModuleSyncStatusWatcher::unsavedDocumentContent),
                ModuleSyncStatusEvaluator.evaluateTest(
                    pair,
                    ModuleSyncStatusWatcher::unsavedDocumentContent
                )
            )
            val pairTree = DefaultMutableTreeNode(pairNode)
            if (groupDependencies) {
                pair.pluginGroup?.let { pluginGroup ->
                    pairTree.add(createGroupTree(pairNode.key, pluginGroup))
                }
                val commonMainCount = pair.dependencyGroups.sumOf { it.dependencies.size }
                val commonTestCount = pair.testDependencyGroups.sumOf { it.dependencies.size }
                val dependenciesTree = DefaultMutableTreeNode(
                    DependencyScopeTreeNode(
                        pairNode.key,
                        "Dependencies",
                        commonMainCount + commonTestCount
                    )
                )
                val commonMainTree = DefaultMutableTreeNode(
                    DependencyScopeTreeNode(pairNode.key, "commonMain", commonMainCount)
                )
                pair.dependencyGroups.forEach { group ->
                    commonMainTree.add(createGroupTree("${pairNode.key}:commonMain", group))
                }
                dependenciesTree.add(commonMainTree)
                val commonTestTree = DefaultMutableTreeNode(
                    DependencyScopeTreeNode(pairNode.key, "commonTest", commonTestCount)
                )
                pair.testDependencyGroups.forEach { group ->
                    commonTestTree.add(createGroupTree("${pairNode.key}:commonTest", group))
                }
                dependenciesTree.add(commonTestTree)
                pairTree.add(dependenciesTree)
            } else {
                pair.pluginGroup?.dependencies?.forEach { dependency ->
                    pairTree.add(DefaultMutableTreeNode(DependencyVersionTreeNode(dependency)))
                }
                pair.dependencyGroups.flatMap { it.dependencies }.forEach { dependency ->
                    pairTree.add(
                        DefaultMutableTreeNode(
                            DependencyVersionTreeNode(dependency, showGroup = true)
                        )
                    )
                }
                pair.testDependencyGroups.flatMap { it.dependencies }.forEach { dependency ->
                    pairTree.add(
                        DefaultMutableTreeNode(
                            DependencyVersionTreeNode(dependency, showGroup = true)
                        )
                    )
                }
            }
            root.add(pairTree)
        }
        tree.model = DefaultTreeModel(root)
        restoreExpandedKeys(tree, expandedKeys)
        return modules
    }

    private fun createGroupTree(pairKey: String, group: DependencyGroup): DefaultMutableTreeNode {
        val groupNode = DependencyGroupTreeNode(pairKey, group)
        val groupTree = DefaultMutableTreeNode(groupNode)
        group.dependencies.forEach { dependency ->
            groupTree.add(DefaultMutableTreeNode(DependencyVersionTreeNode(dependency)))
        }
        return groupTree
    }

    private fun captureExpandedKeys(tree: Tree): Set<List<String>> {
        val root = tree.model.root as? DefaultMutableTreeNode ?: return emptySet()
        val expandedKeys = mutableSetOf<List<String>>()
        fun visit(
            node: DefaultMutableTreeNode,
            parentKeys: List<String>,
            parentNodes: List<DefaultMutableTreeNode>
        ) {
            for (index in 0 until node.childCount) {
                val child = node.getChildAt(index) as? DefaultMutableTreeNode ?: continue
                val nodeData = child.userObject as? ModuleTreeNode ?: continue
                val keys = parentKeys + nodeData.key
                val nodeChain = parentNodes + child
                if (tree.isExpanded(TreePath(nodeChain.toTypedArray()))) {
                    expandedKeys.add(keys)
                    visit(child, keys, nodeChain)
                }
            }
        }
        visit(root, emptyList(), listOf(root))
        return expandedKeys
    }

    private fun restoreExpandedKeys(tree: Tree, expandedKeys: Set<List<String>>) {
        if (expandedKeys.isEmpty()) return
        val root = tree.model.root as? DefaultMutableTreeNode ?: return
        fun visit(
            node: DefaultMutableTreeNode,
            parentKeys: List<String>,
            parentNodes: List<DefaultMutableTreeNode>
        ) {
            for (index in 0 until node.childCount) {
                val child = node.getChildAt(index) as? DefaultMutableTreeNode ?: continue
                val nodeData = child.userObject as? ModuleTreeNode ?: continue
                val keys = parentKeys + nodeData.key
                if (keys in expandedKeys) {
                    val nodeChain = parentNodes + child
                    tree.expandPath(TreePath(nodeChain.toTypedArray()))
                    visit(child, keys, nodeChain)
                }
            }
        }
        visit(root, emptyList(), listOf(root))
    }

    private companion object {
        private const val STATUS_REFRESH_DELAY_MS = 200
    }
}
