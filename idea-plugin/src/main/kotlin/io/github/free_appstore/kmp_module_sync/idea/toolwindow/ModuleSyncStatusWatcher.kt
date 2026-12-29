package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.ui.treeStructure.Tree
import io.github.free_appstore.kmp_module_sync.idea.module.SyncGradlePlugin
import io.github.free_appstore.kmp_module_sync.idea.module.SyncModule
import java.nio.file.Path
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeModel

/**
 * 监听源集与目标生成目录变化，自动刷新项目配对节点的同步状态。
 */
internal object ModuleSyncStatusWatcher {

    private val GENERATED_DIRECTORY_NAMES = listOf("syncModuleSync", "kmpModuleSync")
    private val MODULE_CONFIG_FILE_NAMES = setOf(
        "build.gradle.kts",
        "build.gradle",
        "libs.versions.toml"
    )
    private val EXCLUDED_DIRECTORY_NAMES = setOf(
        ".git", ".gradle", ".idea", ".kotlin", ".intellijPlatform",
        "build", "node_modules", "oh_modules", ".hvigor", ".cxx", "out", "src"
    )

    /**
     * 判断文件是否为会影响依赖或版本号展示的构建配置/版本目录文件。
     */
    fun isModuleConfigPath(path: Path): Boolean =
        path.fileName?.toString() in MODULE_CONFIG_FILE_NAMES

    /**
     * 判断目录路径是否属于需要触发模块重新扫描的目录（排除构建产物、IDE 配置等）。
     */
    fun isRelevantDirectoryPath(path: Path, projectBasePath: String? = null): Boolean {
        val normalizedPath = path.toAbsolutePath().normalize()
        val relativePath = if (projectBasePath != null) {
            runCatching {
                val base = Path.of(projectBasePath).toAbsolutePath().normalize()
                if (normalizedPath.startsWith(base)) base.relativize(normalizedPath) else normalizedPath
            }.getOrDefault(normalizedPath)
        } else {
            normalizedPath
        }
        return relativePath.none { it.toString() in EXCLUDED_DIRECTORY_NAMES }
    }

    fun collectWatchedPaths(modules: List<SyncModule>): List<Path> {
        val paths = mutableListOf<Path>()
        modules.forEach { module ->
            val moduleRoot = Path.of(module.directoryPath)
            if (SyncGradlePlugin.SOURCE in module.plugins) {
                paths.add(moduleRoot.resolve("src").resolve("commonMain"))
                paths.add(moduleRoot.resolve("src").resolve("commonTest"))
                paths.add(moduleRoot.resolve("src").resolve("nativeMain"))
                paths.add(moduleRoot.resolve("src").resolve("nativeTest"))
            }
            if (SyncGradlePlugin.OHOS_TARGET in module.plugins) {
                GENERATED_DIRECTORY_NAMES.forEach { name ->
                    paths.add(
                        moduleRoot.resolve("build")
                            .resolve("generated")
                            .resolve(name)
                    )
                }
            }
        }
        return paths.distinct()
    }

    internal fun isRelevantPathChange(changedPath: Path, watchedPaths: List<Path>): Boolean =
        watchedPaths.any { watchedPath ->
            changedPath == watchedPath ||
                changedPath.startsWith(watchedPath) ||
                watchedPath.startsWith(changedPath)
        }

    /**
     * 一次性收集所有未保存文档的内容（按文件路径映射），避免逐个文件查找 VirtualFile 与 Document。
     */
    internal fun unsavedDocumentsContent(): Map<Path, ByteArray> = runCatching {
        val documentManager = FileDocumentManager.getInstance()
        documentManager.unsavedDocuments.mapNotNull { document ->
            val virtualFile = documentManager.getFile(document) ?: return@mapNotNull null
            val path = runCatching {
                Path.of(virtualFile.path).toAbsolutePath().normalize()
            }.getOrNull() ?: return@mapNotNull null
            path to document.text.toByteArray(Charsets.UTF_8)
        }.toMap()
    }.getOrDefault(emptyMap())

    fun refreshSyncStatuses(tree: Tree): Boolean {
        val model = tree.model as? DefaultTreeModel ?: return false
        val root = model.root as? DefaultMutableTreeNode ?: return false
        val unsavedContent = unsavedDocumentsContent()
        val contentProvider: (Path) -> ByteArray? = { path ->
            unsavedContent[path.toAbsolutePath().normalize()]
        }
        val changedNodes = mutableListOf<DefaultMutableTreeNode>()
        fun visit(node: DefaultMutableTreeNode) {
            for (index in 0 until node.childCount) {
                val child = node.getChildAt(index) as? DefaultMutableTreeNode ?: continue
                val nodeData = child.userObject as? PairTreeNode
                if (nodeData != null) {
                    val currentStatus = ModuleSyncStatusEvaluator.evaluate(
                        nodeData.pair,
                        contentProvider
                    )
                    val currentTestStatus = if (nodeData.pair.hasCommonTest) {
                        ModuleSyncStatusEvaluator.evaluateTest(nodeData.pair, contentProvider)
                    } else {
                        ModuleSyncStatus.UNSYNCED
                    }
                    if (currentStatus != nodeData.syncStatus ||
                        currentTestStatus != nodeData.testSyncStatus
                    ) {
                        child.userObject = nodeData.copy(
                            syncStatus = currentStatus,
                            testSyncStatus = currentTestStatus
                        )
                        changedNodes.add(child)
                    }
                }
                visit(child)
            }
        }
        visit(root)
        changedNodes.forEach { model.nodeChanged(it) }
        if (changedNodes.isNotEmpty()) {
            tree.repaint()
        }
        return changedNodes.isNotEmpty()
    }
}
