package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.OpenFileDescriptor
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem
import io.github.free_appstore.kmp_module_sync.idea.module.SourceLocation

/**
 * 在编辑器中打开依赖定义位置。
 */
internal object SourceLocationNavigator {

    fun open(project: Project, location: SourceLocation) {
        val virtualFile = LocalFileSystem.getInstance()
            .refreshAndFindFileByPath(location.filePath) ?: return
        val descriptor = OpenFileDescriptor(
            project,
            virtualFile,
            maxOf(location.line - 1, 0),
            0
        )
        FileEditorManager.getInstance(project).openTextEditor(descriptor, true)
    }
}
