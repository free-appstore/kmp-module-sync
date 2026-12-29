package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import com.intellij.ide.projectView.ProjectView
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.wm.ToolWindowId
import com.intellij.openapi.wm.ToolWindowManager
import io.github.free_appstore.kmp_module_sync.idea.module.SyncModule
import java.nio.file.Path

/**
 * 在左侧项目视图中选中模块目录。
 */
internal object ModuleDirectoryNavigator {

    fun open(project: Project, module: SyncModule) {
        open(project, module.directoryPath)
    }

    fun open(project: Project, directoryPath: String) {
        val directory = Path.of(directoryPath)
        val virtualFile = LocalFileSystem.getInstance()
            .refreshAndFindFileByPath(directory.toString())
            ?.takeIf { it.isDirectory }
            ?: return
        ToolWindowManager.getInstance(project)
            .getToolWindow(ToolWindowId.PROJECT_VIEW)
            ?.show()
        ProjectView.getInstance(project).select(null, virtualFile, false)
    }
}
