package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import com.intellij.ide.projectView.ProjectView
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.openapi.wm.ToolWindowId
import com.intellij.openapi.wm.ToolWindowManager
import io.github.free_appstore.kmp_module_sync.idea.module.SyncModule
import java.nio.file.Files
import java.nio.file.Path

/**
 * 在左侧项目视图中选中目标模块生成的同步源集目录。
 */
internal object TargetSourceSetNavigator {

    private const val NOTIFICATION_GROUP_ID = "KMP Module Sync"
    private const val MISSING_DIRECTORY_MESSAGE = "目标源集目录不存在"
    private val GENERATED_DIRECTORY_NAMES = listOf("syncModuleSync", "kmpModuleSync")

    fun open(project: Project, targetModule: SyncModule) {
        val directoryPath = findExistingGeneratedDirectoryPath(targetModule.directoryPath)
        val virtualFile = directoryPath?.let { path ->
            LocalFileSystem.getInstance()
                .refreshAndFindFileByPath(path.toString())
                ?.takeIf { it.isDirectory }
        }
        if (virtualFile == null) {
            notifyMissingDirectory(project)
            return
        }
        ToolWindowManager.getInstance(project)
            .getToolWindow(ToolWindowId.PROJECT_VIEW)
            ?.show()
        ProjectView.getInstance(project).select(null, virtualFile, false)
    }

    internal fun generatedDirectoryPath(targetDirectoryPath: String, directoryName: String): Path =
        Path.of(targetDirectoryPath)
            .resolve("build")
            .resolve("generated")
            .resolve(directoryName)

    internal fun findExistingGeneratedDirectoryPath(targetDirectoryPath: String): Path? {
        val targetPath = Path.of(targetDirectoryPath)
        return GENERATED_DIRECTORY_NAMES.asSequence()
            .map { targetPath.resolve("build").resolve("generated").resolve(it) }
            .firstOrNull { Files.isDirectory(it) }
    }

    private fun notifyMissingDirectory(project: Project) {
        NotificationGroupManager.getInstance()
            .getNotificationGroup(NOTIFICATION_GROUP_ID)
            .createNotification(MISSING_DIRECTORY_MESSAGE, NotificationType.WARNING)
            .notify(project)
    }
}
