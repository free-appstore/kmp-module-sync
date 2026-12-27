package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.executors.DefaultRunExecutor
import com.intellij.execution.filters.TextConsoleBuilderFactory
import com.intellij.execution.process.ColoredProcessHandler
import com.intellij.execution.process.ProcessAdapter
import com.intellij.execution.process.ProcessEvent
import com.intellij.execution.ui.RunContentDescriptor
import com.intellij.execution.ui.RunContentManager
import com.intellij.icons.AllIcons
import com.intellij.ide.actions.SynchronizeCurrentFileAction
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.SystemInfo
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.util.IconUtil
import io.github.free_appstore.kmp_module_sync.idea.module.SyncModule
import io.github.free_appstore.kmp_module_sync.idea.settings.KmpModuleSyncSettings
import java.awt.Color
import java.io.File
import java.nio.charset.StandardCharsets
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
 *
 * 任务输出以独立标签页的形式展示在 IDEA 的“运行”工具窗口中，
 * 但不会主动激活该工具窗口或跳转到对应标签页。
 */
internal object SyncTaskRunner {

    private val LOG = Logger.getInstance(SyncTaskRunner::class.java)
    private const val NOTIFICATION_GROUP_ID = "KMP Module Sync"
    private const val SYNC_COMMON_MAIN_TASK_NAME = "syncCommonMainToTarget"
    private const val SYNC_COMMON_TEST_TASK_NAME = "syncCommonTestToTarget"
    private const val GRADLE_WRAPPER_NOT_FOUND_MESSAGE = "未找到 Gradle Wrapper，无法执行任务"

    /**
     * 执行 source 模块的 `:syncCommonMainToTarget` 任务，仅同步 commonMain。
     */
    fun syncCommonMainToTarget(
        project: Project,
        sourceModule: SyncModule,
        onSuccess: () -> Unit = {}
    ) {
        runGradleTask(
            project = project,
            module = sourceModule,
            taskName = SYNC_COMMON_MAIN_TASK_NAME,
            title = "同步公共源集至目标",
            icon = AllIcons.Actions.Refresh,
            successMessage = "同步成功",
            failureMessage = "同步失败",
            onSuccess = onSuccess
        )
    }

    /**
     * 执行 source 模块的 `:syncCommonTestToTarget` 任务，仅同步 commonTest。
     */
    fun syncCommonTestToTarget(
        project: Project,
        sourceModule: SyncModule,
        onSuccess: () -> Unit = {}
    ) {
        runGradleTask(
            project = project,
            module = sourceModule,
            taskName = SYNC_COMMON_TEST_TASK_NAME,
            title = "同步公共（测试）源集至目标",
            icon = AllIcons.Actions.Refresh,
            successMessage = "同步公共（测试）源集成功",
            failureMessage = "同步公共（测试）源集失败",
            onSuccess = onSuccess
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
            icon = variant.icon,
            successMessage = "发布 ${variant.label} 成功",
            failureMessage = "发布 ${variant.label} 失败"
        )
    }

    private fun runGradleTask(
        project: Project,
        module: SyncModule,
        taskName: String,
        title: String,
        icon: Icon,
        successMessage: String,
        failureMessage: String,
        onSuccess: () -> Unit = {}
    ) {
        val basePath = project.basePath
        val wrapper = basePath?.let(::findGradleWrapper)
        if (basePath == null || wrapper == null) {
            notify(project, GRADLE_WRAPPER_NOT_FOUND_MESSAGE, NotificationType.ERROR)
            return
        }
        val taskPath = toGradleTaskPath(module, taskName)
        val commandLine = createCommandLine(wrapper, basePath, taskPath)
        LOG.info("Executing KMP Module Sync: ${commandLine.commandLineString}")
        ApplicationManager.getApplication().executeOnPooledThread {
            if (project.isDisposed) return@executeOnPooledThread
            val processHandler = try {
                ColoredProcessHandler(commandLine)
            } catch (exception: Exception) {
                LOG.warn("Failed to start Gradle task: $taskPath", exception)
                ApplicationManager.getApplication().invokeLater {
                    notify(project, failureMessage, NotificationType.ERROR)
                }
                return@executeOnPooledThread
            }
            processHandler.setShouldDestroyProcessRecursively(true)
            ApplicationManager.getApplication().invokeLater {
                if (project.isDisposed) {
                    processHandler.destroyProcess()
                    return@invokeLater
                }
                attachToRunToolWindow(
                    project = project,
                    processHandler = processHandler,
                    displayName = "$title (${module.relativePath})",
                    icon = icon,
                    taskPath = taskPath,
                    successMessage = successMessage,
                    failureMessage = failureMessage,
                    onSuccess = onSuccess
                )
            }
        }
    }

    private fun attachToRunToolWindow(
        project: Project,
        processHandler: ColoredProcessHandler,
        displayName: String,
        icon: Icon,
        taskPath: String,
        successMessage: String,
        failureMessage: String,
        onSuccess: () -> Unit
    ) {
        val console = TextConsoleBuilderFactory.getInstance().createBuilder(project).console
        console.attachToProcess(processHandler)
        processHandler.addProcessListener(object : ProcessAdapter() {
            override fun processTerminated(event: ProcessEvent) {
                val exitCode = event.exitCode
                ApplicationManager.getApplication().invokeLater {
                    if (project.isDisposed) return@invokeLater
                    if (exitCode == 0) {
                        reloadProjectFromDisk(project)
                        runCatching { onSuccess() }
                            .onFailure { LOG.warn("Failed to handle Gradle task success callback", it) }
                        notify(project, successMessage, NotificationType.INFORMATION)
                    } else {
                        LOG.warn("Gradle task $taskPath failed with exit code $exitCode")
                        notify(project, failureMessage, NotificationType.ERROR)
                    }
                }
            }
        })
        val runContent = RunContentDescriptor(
            console,
            processHandler,
            console.component,
            displayName,
            icon
        )
        val openRunWindow = KmpModuleSyncSettings.getInstance().openRunWindowOnStart
        runContent.isActivateToolWindowWhenAdded = openRunWindow
        runContent.isSelectContentWhenAdded = openRunWindow
        runContent.isAutoFocusContent = false
        RunContentManager.getInstance(project).showRunContent(
            DefaultRunExecutor.getRunExecutorInstance(),
            runContent
        )
        processHandler.startNotify()
    }

    private fun createCommandLine(
        wrapper: File,
        basePath: String,
        taskPath: String
    ): GeneralCommandLine {
        val command = buildList {
            if (SystemInfo.isWindows) {
                add("cmd.exe")
                add("/c")
            }
            add(wrapper.absolutePath)
            add("--console=plain")
            add(taskPath)
        }
        return GeneralCommandLine(command)
            .withWorkDirectory(basePath)
            .withCharset(StandardCharsets.UTF_8)
            .withRedirectErrorStream(true)
    }

    /**
     * 任务完成后在 EDT 上执行与“Reload from Disk”等价的刷新，
     * 强制重新扫描项目目录，让同步生成的新目录和文件立即出现在项目视图中。
     */
    internal fun reloadProjectFromDisk(project: Project) {
        val basePath = project.basePath ?: return
        try {
            val projectRoot = LocalFileSystem.getInstance().findFileByPath(basePath)
                ?: LocalFileSystem.getInstance().refreshAndFindFileByPath(basePath)
                ?: return
            SynchronizeCurrentFileAction.synchronizeFiles(listOf(projectRoot), project, true)
        } catch (exception: Exception) {
            LOG.warn("Failed to reload project files from disk after Gradle task", exception)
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
