package io.github.free_appstore.kmp_module_sync.idea.wizard

import com.intellij.openapi.project.Project
import com.intellij.openapi.util.SystemInfo
import git4idea.config.GitExecutableManager
import git4idea.config.downloadAndInstallGit
import java.io.File

/**
 * 模板生成器的 Git 安装状态检测与 IDEA 官方下载安装入口封装。
 */
internal object GitInstallationSupport {

    fun isLocalGitInstalled(project: Project): Boolean {
        val gitPath = runCatching { GitExecutableManager.getInstance().getPathToGit(project) }
            .getOrNull()
            ?.trim()
            .orEmpty()
        if (gitPath.isEmpty()) return false
        val gitFile = File(gitPath)
        if (gitFile.isAbsolute || gitPath.contains(File.separatorChar)) {
            return gitFile.isFile && gitFile.canExecute()
        }
        return findExecutableOnPath(gitPath) != null
    }

    fun installGit(project: Project, onSuccess: () -> Unit) {
        downloadAndInstallGit(project) {
            try {
                GitExecutableManager.getInstance().dropExecutableCache()
            } catch (_: Exception) {
                // 忽略缓存刷新失败，继续刷新 UI
            }
            onSuccess()
        }
    }

    private fun findExecutableOnPath(command: String): File? {
        val pathEnv = System.getenv("PATH") ?: return null
        val executableNames = if (SystemInfo.isWindows) {
            listOf(command, "$command.exe", "$command.cmd", "$command.bat")
        } else {
            listOf(command)
        }
        return pathEnv.split(File.pathSeparatorChar)
            .asSequence()
            .filter { it.isNotBlank() }
            .flatMap { directory ->
                executableNames.asSequence().map { name -> File(directory, name) }
            }
            .firstOrNull { it.isFile && it.canExecute() }
    }
}
