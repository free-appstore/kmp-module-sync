package io.github.free_appstore.kmp_module_sync.idea.editor

import com.intellij.openapi.Disposable
import com.intellij.openapi.actionSystem.ActionToolbar
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.editor.event.DocumentEvent
import com.intellij.openapi.editor.event.DocumentListener
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.openapi.vfs.newvfs.BulkFileListener
import com.intellij.openapi.vfs.newvfs.events.VFileCreateEvent
import com.intellij.openapi.vfs.newvfs.events.VFileDeleteEvent
import com.intellij.openapi.vfs.newvfs.events.VFileEvent
import com.intellij.openapi.vfs.newvfs.events.VFileMoveEvent
import com.intellij.ui.components.JBScrollPane
import com.intellij.util.Alarm
import io.github.free_appstore.kmp_module_sync.idea.module.*
import io.github.free_appstore.kmp_module_sync.idea.toolwindow.ModuleSyncStatus
import io.github.free_appstore.kmp_module_sync.idea.toolwindow.ModuleSyncStatusEvaluator
import io.github.free_appstore.kmp_module_sync.idea.toolwindow.ModuleSyncStatusWatcher
import java.awt.Component
import java.awt.Container
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap

/**
 * 编辑器右上角同步图标的定位目标：source 模块及其 commonMain/commonTest 源集。
 */
internal data class EditorSyncTarget(
    val sourceModule: SyncModule,
    val pair: SyncModulePair,
    val sourceSetName: String
) {
    val cacheKey: String = "${sourceModule.directoryPath}:$sourceSetName"
}

/**
 * 为编辑器同步图标提供 source 模块定位与同步状态缓存。
 */
internal class EditorSyncService(private val project: Project) : Disposable {

    private val statusCache = ConcurrentHashMap<String, ModuleSyncStatus>()
    private val lock = Any()

    @Volatile
    private var pairsCache: List<SyncModulePair>? = null

    @Volatile
    private var watchedPaths: List<Path> = emptyList()

    private val refreshAlarm = Alarm(Alarm.ThreadToUse.SWING_THREAD, this)

    init {
        val connection = ApplicationManager.getApplication().messageBus.connect(this)
        connection.subscribe(
            VirtualFileManager.VFS_CHANGES,
            object : BulkFileListener {
                override fun after(events: List<VFileEvent>) {
                    if (project.isDisposed) return
                    when {
                        hasModuleConfigChange(events) -> scheduleRefresh(invalidateModules = true)
                        hasWatchedPathChange(events) -> scheduleRefresh(invalidateModules = false)
                    }
                }
            }
        )
        EditorFactory.getInstance().eventMulticaster.addDocumentListener(
            object : DocumentListener {
                override fun documentChanged(event: DocumentEvent) {
                    if (project.isDisposed) return
                    val virtualFile = FileDocumentManager.getInstance()
                        .getFile(event.document) ?: return
                    val path = runCatching {
                        Path.of(virtualFile.path).toAbsolutePath().normalize()
                    }.getOrNull() ?: return
                    if (ModuleSyncStatusWatcher.isModuleConfigPath(path)) {
                        scheduleRefresh(invalidateModules = true)
                    } else if (isWatchedPath(path)) {
                        scheduleRefresh(invalidateModules = false)
                    }
                }
            },
            this
        )
    }

    /**
     * 判断文件路径属于哪个源集，返回 commonMain/commonTest 或 null。
     */
    fun resolve(filePath: String): EditorSyncTarget? {
        val path = runCatching {
            Path.of(filePath).toAbsolutePath().normalize()
        }.getOrNull() ?: return null
        val location = sourceSetLocation(path) ?: return null
        val pairs = pairs()
        val pair = pairs.firstOrNull { pair ->
            val source = pair.source ?: return@firstOrNull false
            if (SyncGradlePlugin.SOURCE !in source.plugins) return@firstOrNull false
            val sourceDirectory = runCatching {
                Path.of(source.directoryPath).toAbsolutePath().normalize()
            }.getOrNull()
            sourceDirectory == location.moduleDirectory
        } ?: return null
        val source = pair.source ?: return null
        return EditorSyncTarget(source, pair, location.sourceSetName)
    }

    fun status(target: EditorSyncTarget): ModuleSyncStatus {
        statusCache[target.cacheKey]?.let { return it }
        val unsavedDocuments = ModuleSyncStatusWatcher.unsavedDocumentsContent()
        val contentProvider: (Path) -> ByteArray? = { path ->
            unsavedDocuments[path.toAbsolutePath().normalize()]
        }
        val status = if (target.sourceSetName == COMMON_TEST) {
            ModuleSyncStatusEvaluator.evaluateTest(target.pair, contentProvider)
        } else {
            ModuleSyncStatusEvaluator.evaluate(target.pair, contentProvider)
        }
        statusCache[target.cacheKey] = status
        return status
    }

    /**
     * 同步任务完成后主动刷新状态并刷新编辑器工具栏图标。
     */
    fun refreshStatuses() {
        statusCache.clear()
        refreshEditorToolbars()
    }

    private fun pairs(): List<SyncModulePair> {
        pairsCache?.let { return it }
        synchronized(lock) {
            pairsCache?.let { return it }
            val modules = SyncModuleScanner.scan(project)
            val pairs = SyncModulePairing.pair(modules)
            watchedPaths = ModuleSyncStatusWatcher.collectWatchedPaths(modules)
            pairsCache = pairs
            return pairs
        }
    }

    private fun isWatchedPath(path: Path): Boolean {
        val watched = watchedPaths
        if (watched.isEmpty()) return false
        return ModuleSyncStatusWatcher.isRelevantPathChange(path, watched)
    }

    private fun hasWatchedPathChange(events: List<VFileEvent>): Boolean {
        val watched = watchedPaths
        if (watched.isEmpty()) return false
        return events.any { event ->
            val path = runCatching {
                Path.of(event.path).toAbsolutePath().normalize()
            }.getOrNull()
            path != null && ModuleSyncStatusWatcher.isRelevantPathChange(path, watched)
        }
    }

    private fun hasModuleConfigChange(events: List<VFileEvent>): Boolean {
        val projectBasePath = project.basePath
        return events.any { event ->
            val path = runCatching {
                Path.of(event.path).toAbsolutePath().normalize()
            }.getOrNull()
            if (path != null && ModuleSyncStatusWatcher.isModuleConfigPath(path)) {
                return@any true
            }
            val isDirectory = when (event) {
                is VFileCreateEvent -> event.isDirectory
                is VFileDeleteEvent -> runCatching { event.file.isDirectory }.getOrDefault(false)
                is VFileMoveEvent -> runCatching { event.file.isDirectory }.getOrDefault(false)
                else -> false
            }
            isDirectory && path != null &&
                    ModuleSyncStatusWatcher.isRelevantDirectoryPath(path, projectBasePath)
        }
    }

    private fun scheduleRefresh(invalidateModules: Boolean) {
        statusCache.clear()
        if (invalidateModules) {
            synchronized(lock) {
                pairsCache = null
                watchedPaths = emptyList()
            }
        }
        refreshAlarm.cancelAllRequests()
        refreshAlarm.addRequest(
            {
                if (!project.isDisposed) {
                    refreshEditorToolbars()
                }
            },
            REFRESH_DELAY_MS
        )
    }

    private fun refreshEditorToolbars() {
        EditorFactory.getInstance().allEditors.forEach { editor ->
            if (editor.project == project) {
                findEditorStatusToolbar(editor.component)?.updateActionsAsync()
            }
        }
    }

    private fun findEditorStatusToolbar(editorComponent: Component): ActionToolbar? {
        var current: Component? = editorComponent
        while (current != null) {
            if (current is JBScrollPane) {
                current.statusComponent?.let { statusComponent ->
                    findActionToolbar(statusComponent)?.let { return it }
                }
            }
            current = current.parent
        }
        return null
    }

    private fun findActionToolbar(component: Component): ActionToolbar? {
        if (component is ActionToolbar) return component
        ActionToolbar.findToolbarBy(component)?.let { return it }
        if (component is Container) {
            for (child in component.components) {
                findActionToolbar(child)?.let { return it }
            }
        }
        return null
    }

    override fun dispose() {
        statusCache.clear()
    }

    private data class SourceSetLocation(
        val moduleDirectory: Path,
        val sourceSetName: String
    )

    companion object {
        const val COMMON_MAIN = "commonMain"
        const val COMMON_TEST = "commonTest"
        private const val REFRESH_DELAY_MS = 200L

        fun sourceSetNameOf(path: Path): String? = sourceSetLocation(path)?.sourceSetName

        private fun sourceSetLocation(path: Path): SourceSetLocation? {
            val segments = path.map { it.toString() }
            for (index in 0 until segments.size - 1) {
                if (segments[index] != "src") continue
                val sourceSetName = segments[index + 1]
                if (sourceSetName != COMMON_MAIN && sourceSetName != COMMON_TEST) continue
                if (index == 0) return null
                val moduleDirectory = runCatching {
                    path.subpath(0, index).toAbsolutePath().normalize()
                }.getOrNull() ?: return null
                return SourceSetLocation(moduleDirectory, sourceSetName)
            }
            return null
        }
    }
}
