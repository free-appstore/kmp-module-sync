package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import com.intellij.icons.AllIcons
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.SystemInfo
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.util.IconUtil
import io.github.free_appstore.kmp_module_sync.idea.module.SyncModule
import java.awt.Color
import java.io.File
import javax.swing.Icon

/**
 * 发布变体。
 */
internal enum class PublishVariant(
    val label: String,
    val icon: Icon,
    val taskName: String
) {
    DEBUG(
        label = "Debug",
        icon = IconUtil.colorize(AllIcons.Actions.Upload, Color.decode("#548AF7")),
        taskName = "publishDebugBinariesToHarmonyApp"
    ),
    RELEASE(
        label = "Release",
        icon = IconUtil.colorize(AllIcons.Actions.Upload, Color.decode("#499C54")),
        taskName = "publishReleaseBinariesToHarmonyApp"
    )
}

/**
 * 模块右键菜单触发的 Gradle 任务执行器。
 */
internal object SyncTaskRunner {

    private val LOG = Logger.getInstance(SyncTaskRunner::class.java)
    private const val NOTIFICATION_GROUP_ID = "KMP Module Sync"
    private const val SYNC_TASK_NAME = "syncCommonToTarget"
    private const val GRADLE_WRAPPER_NOT_FOUND_MESSAGE = "未找到 Gradle Wrapper，无法执行任务"

    /**
     * 执行 source 模块的 `:syncCommonToTarget` 任务。
     */
    fun syncCommonToTarget(project: Project, sourceModule: SyncModule) {
        runGradleTask(
            project = project,
            module = sourceModule,
            taskName = SYNC_TASK_NAME,
            title = "同步公共源集至目标模块",
            successMessage = "同步成功",
            failureMessage = "同步失败"
        )
    }

    /**
     * 执行 ohos-target 模块的 Debug/Release 发布任务。
     */
    fun publishToHarmonyApp(
        project: Project,
        targetModule: SyncModule,
        variant: PublishVariant
    ) {
        runGradleTask(
            project = project,
            module = targetModule,
            taskName = variant.taskName,
            title = "发布 ${variant.label} 至 HarmonyApp",
            successMessage = "发布 ${variant.label} 成功",
            failureMessage = "发布 ${variant.label} 失败"
        )
    }

    private fun runGradleTask(
        project: Project,
        module: SyncModule,
        taskName: String,
        title: String,
        successMessage: String,
        failureMessage: String
    ) {
        val basePath = project.basePath
        val wrapper = basePath?.let(::findGradleWrapper)
        if (basePath == null || wrapper == null) {
            notify(project, GRADLE_WRAPPER_NOT_FOUND_MESSAGE, NotificationType.ERROR)
            return
        }
        val taskPath = toGradleTaskPath(module, taskName)
        object : Task.Backgroundable(project, title, true) {
            override fun run(indicator: ProgressIndicator) {
                val exitCode = try {
                    executeGradle(wrapper, basePath, taskPath, indicator)
                } catch (exception: Exception) {
                    LOG.warn("Failed to execute Gradle task: $taskPath", exception)
                    null
                }
                if (exitCode == 0) {
                    refreshProjectFiles()
                }
                ApplicationManager.getApplication().invokeLater {
                    if (exitCode == 0) {
                        notify(project, successMessage, NotificationType.INFORMATION)
                    } else {
                        notify(project, failureMessage, NotificationType.ERROR)
                    }
                }
            }
        }.queue()
    }

    private fun executeGradle(
        wrapper: File,
        basePath: String,
        taskPath: String,
        indicator: ProgressIndicator
    ): Int {
        val command = buildList {
            if (SystemInfo.isWindows) {
                add("cmd.exe")
                add("/c")
            }
            add(wrapper.absolutePath)
            add("--console=plain")
            add(taskPath)
        }
        LOG.info("Executing KMP Module Sync: ${command.joinToString(" ")}")
        val process = ProcessBuilder(command)
            .directory(File(basePath))
            .redirectErrorStream(true)
            .start()
        val output = StringBuilder()
        try {
            process.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val buffer = CharArray(4096)
                while (true) {
                    if (indicator.isCanceled) {
                        process.destroyForcibly()
                        break
                    }
                    val read = reader.read(buffer)
                    if (read < 0) break
                    output.appendRange(buffer, 0, read)
                }
            }
        } finally {
            if (process.isAlive && indicator.isCanceled) {
                process.destroyForcibly()
            }
        }
        val exitCode = process.waitFor()
        if (exitCode != 0) {
            LOG.warn("Gradle task $taskPath failed with exit code $exitCode:\n$output")
        }
        return exitCode
    }

    /**
     * 任务完成后刷新 VFS，让生成或发布到目标目录的文件在项目视图中显示出来。
     */
    private fun refreshProjectFiles() {
        runCatching {
            VirtualFileManager.getInstance().syncRefresh()
        }.onFailure { exception ->
            LOG.warn("Failed to refresh project files after Gradle task", exception)
        }
    }

    private fun notify(project: Project, message: String, type: NotificationType) {
        NotificationGroupManager.getInstance()
            .getNotificationGroup(NOTIFICATION_GROUP_ID)
            .createNotification(message, type)
            .notify(project)
    }

    private fun toGradleTaskPath(module: SyncModule, taskName: String): String {
        val modulePath = module.relativePath.trim('/').replace('/', ':')
        return if (modulePath.isEmpty()) ":$taskName" else ":$modulePath:$taskName"
    }

    private fun findGradleWrapper(basePath: String): File? {
        val wrapperName = if (SystemInfo.isWindows) "gradlew.bat" else "gradlew"
        return File(basePath, wrapperName).takeIf { it.isFile }
    }
}
