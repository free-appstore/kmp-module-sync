package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.vfs.LocalFileSystem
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

    fun collectWatchedPaths(modules: List<SyncModule>): List<Path> {
        val paths = mutableListOf<Path>()
        modules.forEach { module ->
            val moduleRoot = Path.of(module.directoryPath)
            if (SyncGradlePlugin.SOURCE in module.plugins) {
                paths.add(moduleRoot.resolve("src").resolve("commonMain"))
                paths.add(moduleRoot.resolve("src").resolve("commonTest"))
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
     * 获取源文件的未保存文档内容，若文档未打开或已保存则返回 null，此时按磁盘内容比较。
     */
    internal fun unsavedDocumentContent(path: Path): ByteArray? = runCatching {
        val virtualFile = LocalFileSystem.getInstance().findFileByPath(path.toString())
            ?: return@runCatching null
        val documentManager = FileDocumentManager.getInstance()
        val document = documentManager.getCachedDocument(virtualFile)
            ?: return@runCatching null
        if (!documentManager.isDocumentUnsaved(document)) return@runCatching null
        document.text.toByteArray(Charsets.UTF_8)
    }.getOrNull()

    fun refreshSyncStatuses(tree: Tree): Boolean {
        val model = tree.model as? DefaultTreeModel ?: return false
        val root = model.root as? DefaultMutableTreeNode ?: return false
        val changedNodes = mutableListOf<DefaultMutableTreeNode>()
        fun visit(node: DefaultMutableTreeNode) {
            for (index in 0 until node.childCount) {
                val child = node.getChildAt(index) as? DefaultMutableTreeNode ?: continue
                val nodeData = child.userObject as? PairTreeNode
                if (nodeData != null) {
                    val currentStatus = ModuleSyncStatusEvaluator.evaluate(
                        nodeData.pair,
                        ::unsavedDocumentContent
                    )
                    val currentTestStatus = ModuleSyncStatusEvaluator.evaluateTest(
                        nodeData.pair,
                        ::unsavedDocumentContent
                    )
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
