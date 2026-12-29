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
import com.intellij.openapi.vfs.newvfs.events.VFileCreateEvent
import com.intellij.openapi.vfs.newvfs.events.VFileDeleteEvent
import com.intellij.openapi.vfs.newvfs.events.VFileEvent
import com.intellij.openapi.vfs.newvfs.events.VFileMoveEvent
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.intellij.ui.ScrollPaneFactory
import com.intellij.ui.content.ContentFactory
import com.intellij.ui.treeStructure.Tree
import com.intellij.util.Alarm
import io.github.free_appstore.kmp_module_sync.idea.module.DependencyGroup
import io.github.free_appstore.kmp_module_sync.idea.module.LocalModuleDependency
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
 * 以树形结构展示 source 与 ohos-target 两两配对的模块及其按 group 聚合的
 * commonMain / commonTest / nativeMain / nativeTest 依赖版本对比，右键配对模块可执行同步与发布操作。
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
        fun refreshTree(
            groupDependencies: Boolean = settings.groupDependencies,
            hideEmptyGroups: Boolean = settings.hideEmptyGroups
        ) {
            val modules = updateModulesTree(tree, project, groupDependencies, hideEmptyGroups)
            watchedPaths.set(ModuleSyncStatusWatcher.collectWatchedPaths(modules))
        }
        tree.addMouseListener(
            ModuleContextMenu(tree, project) {
                refreshTree()
            }
        )
        tree.addMouseListener(DependencyVersionDoubleClickHandler(tree, project))
        tree.addMouseListener(LocalDependencyModuleDoubleClickHandler(tree, project))
        val syncAllAction = ModuleSyncAllAction(project) {
            refreshTree()
        }
        val settingsAction = ModuleSettingsAction(
            tree = tree,
            project = project,
            isGroupDependencies = { settings.groupDependencies },
            onGroupDependenciesChanged = { selected ->
                settings.groupDependencies = selected
            },
            isHideEmptyGroups = { settings.hideEmptyGroups },
            onHideEmptyGroupsChanged = { selected ->
                settings.hideEmptyGroups = selected
            },
            isOpenRunWindowOnStart = { settings.openRunWindowOnStart },
            onOpenRunWindowOnStartChanged = { selected ->
                settings.openRunWindowOnStart = selected
            }
        )
        val statusRefreshAlarm = Alarm(Alarm.ThreadToUse.SWING_THREAD, disposable)
        val treeRefreshAlarm = Alarm(Alarm.ThreadToUse.SWING_THREAD, disposable)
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
        fun scheduleTreeRefresh() {
            treeRefreshAlarm.cancelAllRequests()
            treeRefreshAlarm.addRequest(
                {
                    if (!project.isDisposed) {
                        refreshTree()
                    }
                },
                TREE_REFRESH_DELAY_MS.toLong()
            )
        }
        EditorFactory.getInstance().eventMulticaster.addDocumentListener(
            object : DocumentListener {
                override fun documentChanged(event: DocumentEvent) {
                    if (project.isDisposed) return
                    val virtualFile = FileDocumentManager.getInstance()
                        .getFile(event.document) ?: return
                    val documentPath = runCatching {
                        Path.of(virtualFile.path).normalize()
                    }.getOrNull() ?: return
                    if (ModuleSyncStatusWatcher.isModuleConfigPath(documentPath)) {
                        scheduleTreeRefresh()
                        return
                    }
                    val currentWatchedPaths = watchedPaths.get()
                    if (currentWatchedPaths.isEmpty()) return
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
        val messageBusConnection = ApplicationManager.getApplication().messageBus.connect(disposable)
        messageBusConnection.subscribe(
            KmpModuleSyncSettings.GROUP_DEPENDENCIES_CHANGED,
            object : KmpModuleSyncSettings.GroupDependenciesListener {
                override fun groupDependenciesChanged(enabled: Boolean) {
                    refreshTree(enabled)
                }
            }
        )
        messageBusConnection.subscribe(
            KmpModuleSyncSettings.HIDE_EMPTY_GROUPS_CHANGED,
            object : KmpModuleSyncSettings.HideEmptyGroupsListener {
                override fun hideEmptyGroupsChanged(enabled: Boolean) {
                    refreshTree(hideEmptyGroups = enabled)
                }
            }
        )
        messageBusConnection.subscribe(
            VirtualFileManager.VFS_CHANGES,
            object : BulkFileListener {
                override fun after(events: List<VFileEvent>) {
                    if (project.isDisposed) return
                    val eventPaths = events.map { event ->
                        event to runCatching { Path.of(event.path).normalize() }.getOrNull()
                    }
                    val projectBasePath = project.basePath
                    val moduleConfigChanged = eventPaths.any { (event, eventPath) ->
                        (eventPath != null && ModuleSyncStatusWatcher.isModuleConfigPath(eventPath)) ||
                            isRelevantDirectoryEvent(event, eventPath, projectBasePath)
                    }
                    if (moduleConfigChanged) {
                        scheduleTreeRefresh()
                    }
                    val currentWatchedPaths = watchedPaths.get()
                    if (currentWatchedPaths.isEmpty()) return
                    val statusRelevant = eventPaths.any { (_, eventPath) ->
                        eventPath != null &&
                            ModuleSyncStatusWatcher.isRelevantPathChange(eventPath, currentWatchedPaths)
                    }
                    if (!statusRelevant) return
                    scheduleStatusRefresh()
                }
            }
        )
        val panel = SimpleToolWindowPanel(true, true)
        val refreshToolbar = ActionManager.getInstance().createActionToolbar(
            "KmpModuleSyncToolWindowLeft",
            DefaultActionGroup().apply {
                add(syncAllAction)
                add(ModulePublishAllAction(project, PublishVariant.DEBUG))
                add(ModulePublishAllAction(project, PublishVariant.RELEASE))
            },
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

    private fun isRelevantDirectoryEvent(
        event: VFileEvent,
        eventPath: Path?,
        projectBasePath: String?
    ): Boolean {
        val isDirectory = when (event) {
            is VFileCreateEvent -> event.isDirectory
            is VFileDeleteEvent -> runCatching { event.file.isDirectory }.getOrDefault(false)
            is VFileMoveEvent -> runCatching { event.file.isDirectory }.getOrDefault(false)
            else -> false
        }
        if (!isDirectory || eventPath == null) return false
        return ModuleSyncStatusWatcher.isRelevantDirectoryPath(eventPath, projectBasePath)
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
        groupDependencies: Boolean,
        hideEmptyGroups: Boolean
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
        val unsavedDocuments = ModuleSyncStatusWatcher.unsavedDocumentsContent()
        val unsavedContent: (Path) -> ByteArray? = { path ->
            unsavedDocuments[path.toAbsolutePath().normalize()]
        }
        pairs.forEach { pair ->
            val pairNode = PairTreeNode(
                pair,
                ModuleSyncStatusEvaluator.evaluate(pair, unsavedContent),
                if (pair.hasCommonTest) {
                    ModuleSyncStatusEvaluator.evaluateTest(pair, unsavedContent)
                } else {
                    ModuleSyncStatus.UNSYNCED
                }
            )
            val pairTree = DefaultMutableTreeNode(pairNode)
            fun createLocalDependenciesTree(): DefaultMutableTreeNode? {
                val scopes = listOf(
                    Triple(
                        "commonMain",
                        pair.source?.localDependencies.orEmpty(),
                        pair.target?.localDependencies.orEmpty()
                    ),
                    Triple(
                        "commonTest",
                        pair.source?.localTestDependencies.orEmpty(),
                        pair.target?.localTestDependencies.orEmpty()
                    ),
                    Triple(
                        "nativeMain",
                        pair.source?.localNativeMainDependencies.orEmpty(),
                        pair.target?.localNativeMainDependencies.orEmpty()
                    ),
                    Triple(
                        "nativeTest",
                        pair.source?.localNativeTestDependencies.orEmpty(),
                        pair.target?.localNativeTestDependencies.orEmpty()
                    )
                )
                val normalizedScopes = scopes.map { (scope, sourceModules, targetModules) ->
                    Triple(
                        scope,
                        distinctLocalModules(sourceModules),
                        distinctLocalModules(targetModules)
                    )
                }
                val totalCount = normalizedScopes.sumOf { it.second.size + it.third.size }
                if (hideEmptyGroups && totalCount == 0) return null
                val localTree = DefaultMutableTreeNode(
                    DependencyScopeTreeNode(
                        pairNode.key,
                        LOCAL_DEPENDENCIES_SCOPE,
                        totalCount
                    )
                )
                normalizedScopes.forEach { (scope, sourceModules, targetModules) ->
                    val scopeCount = sourceModules.size + targetModules.size
                    if (hideEmptyGroups && scopeCount == 0) return@forEach
                    val scopeTree = DefaultMutableTreeNode(
                        DependencyScopeTreeNode(pairNode.key, scope, scopeCount)
                    )
                    if (!hideEmptyGroups || sourceModules.isNotEmpty()) {
                        val sourceTree = DefaultMutableTreeNode(
                            DependencyScopeTreeNode(pairNode.key, SOURCE_SIDE, sourceModules.size)
                        )
                        sourceModules.forEach { module ->
                            sourceTree.add(
                                DefaultMutableTreeNode(
                                    LocalModuleTreeNode(pairNode.key, scope, SOURCE_SIDE, module)
                                )
                            )
                        }
                        scopeTree.add(sourceTree)
                    }
                    if (!hideEmptyGroups || targetModules.isNotEmpty()) {
                        val targetTree = DefaultMutableTreeNode(
                            DependencyScopeTreeNode(pairNode.key, TARGET_SIDE, targetModules.size)
                        )
                        targetModules.forEach { module ->
                            targetTree.add(
                                DefaultMutableTreeNode(
                                    LocalModuleTreeNode(pairNode.key, scope, TARGET_SIDE, module)
                                )
                            )
                        }
                        scopeTree.add(targetTree)
                    }
                    localTree.add(scopeTree)
                }
                return localTree
            }
            if (groupDependencies) {
                pair.pluginGroup?.let { pluginGroup ->
                    pairTree.add(createGroupTree(pairNode.key, pluginGroup))
                }
                val commonMainCount = pair.dependencyGroups.sumOf { it.dependencies.size }
                val commonTestCount = pair.testDependencyGroups.sumOf { it.dependencies.size }
                val nativeMainCount = pair.nativeMainDependencyGroups.sumOf { it.dependencies.size }
                val nativeTestCount = pair.nativeTestDependencyGroups.sumOf { it.dependencies.size }
                val dependenciesTree = DefaultMutableTreeNode(
                    DependencyScopeTreeNode(
                        pairNode.key,
                        "Dependencies",
                        commonMainCount + commonTestCount + nativeMainCount + nativeTestCount
                    )
                )
                fun addScopeTree(
                    scope: String,
                    count: Int,
                    groups: List<DependencyGroup>
                ) {
                    if (hideEmptyGroups && count == 0) return
                    val scopeTree = DefaultMutableTreeNode(
                        DependencyScopeTreeNode(pairNode.key, scope, count)
                    )
                    groups.forEach { group ->
                        scopeTree.add(createGroupTree("${pairNode.key}:$scope", group))
                    }
                    dependenciesTree.add(scopeTree)
                }
                addScopeTree("commonMain", commonMainCount, pair.dependencyGroups)
                addScopeTree("commonTest", commonTestCount, pair.testDependencyGroups)
                addScopeTree("nativeMain", nativeMainCount, pair.nativeMainDependencyGroups)
                addScopeTree("nativeTest", nativeTestCount, pair.nativeTestDependencyGroups)
                if (!hideEmptyGroups || dependenciesTree.childCount > 0) {
                    pairTree.add(dependenciesTree)
                }
                createLocalDependenciesTree()?.let { pairTree.add(it) }
            } else {
                pair.pluginGroup?.dependencies?.forEach { dependency ->
                    pairTree.add(DefaultMutableTreeNode(DependencyVersionTreeNode(dependency)))
                }
                createLocalDependenciesTree()?.let { pairTree.add(it) }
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
                pair.nativeMainDependencyGroups.flatMap { it.dependencies }.forEach { dependency ->
                    pairTree.add(
                        DefaultMutableTreeNode(
                            DependencyVersionTreeNode(dependency, showGroup = true)
                        )
                    )
                }
                pair.nativeTestDependencyGroups.flatMap { it.dependencies }.forEach { dependency ->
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

    private fun distinctLocalModules(
        modules: List<LocalModuleDependency>
    ): List<LocalModuleDependency> =
        modules.distinctBy { listOf(it.moduleName, it.directoryPath) }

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
        private const val TREE_REFRESH_DELAY_MS = 300
        private const val LOCAL_DEPENDENCIES_SCOPE = "Dependencies Local"
        private const val SOURCE_SIDE = "source"
        private const val TARGET_SIDE = "ohos-target"
    }
}
