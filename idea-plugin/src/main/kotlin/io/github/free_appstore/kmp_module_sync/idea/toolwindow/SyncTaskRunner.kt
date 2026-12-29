package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import com.intellij.execution.executors.DefaultRunExecutor
import com.intellij.ide.actions.SynchronizeCurrentFileAction
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.externalSystem.model.execution.ExternalSystemTaskExecutionSettings
import com.intellij.openapi.externalSystem.service.execution.ProgressExecutionMode
import com.intellij.openapi.externalSystem.task.TaskCallback
import com.intellij.openapi.externalSystem.util.ExternalSystemUtil
import com.intellij.openapi.externalSystem.util.task.TaskExecutionSpec
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.SystemInfo
import com.intellij.openapi.vfs.LocalFileSystem
import io.github.free_appstore.kmp_module_sync.idea.icons.PluginIcons
import io.github.free_appstore.kmp_module_sync.idea.module.SyncModule
import io.github.free_appstore.kmp_module_sync.idea.settings.KmpModuleSyncSettings
import org.jetbrains.plugins.gradle.util.GradleConstants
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
        icon = PluginIcons.GreenUpload,
        taskName = "publishDebugBinariesToHarmonyApp"
    ),
    RELEASE(
        label = "Release",
        icon = PluginIcons.BlueUpload,
        taskName = "publishReleaseBinariesToHarmonyApp"
    )
}

/**
 * 模块右键菜单或工具窗口顶部按钮触发的 Gradle 任务执行器。
 *
 * 通过 IDEA 的 Gradle 集成执行任务：运行窗口使用 Gradle 控制台标签页展示，
 * 同时在右下角显示可取消的后台进度条。
 */
internal object SyncTaskRunner {

    private val LOG = Logger.getInstance(SyncTaskRunner::class.java)
    private const val NOTIFICATION_GROUP_ID = "KMP Module Sync"
    private const val ALL_MODULES_LABEL = "全部"
    private const val SYNC_MAIN_SOURCE_SETS_TASK_NAME = "syncMainSourceSetsToTarget"
    private const val SYNC_TEST_SOURCE_SETS_TASK_NAME = "syncTestSourceSetsToTarget"
    private const val GRADLE_WRAPPER_NOT_FOUND_MESSAGE = "未找到 Gradle Wrapper，无法执行任务"

    /**
     * 执行 source 模块的 `:syncMainSourceSetsToTarget` 任务，同步 commonMain 与 nativeMain。
     */
    fun syncMainSourceSetsToTarget(
        project: Project,
        sourceModule: SyncModule,
        onSuccess: () -> Unit = {}
    ) {
        runSyncMainSourceSetsToTarget(project, sourceModule, onSuccess)
    }

    /**
     * 依次执行所有 source 模块的 `:syncMainSourceSetsToTarget` 任务。
     *
     * 批量同步结束后只显示一条合并通知；全部成功显示 `(全部)` 成功提示，否则显示 `(全部)` 失败提示。
     */
    fun syncAllMainSourceSetsToTarget(
        project: Project,
        sourceModules: List<SyncModule>,
        onEachSuccess: () -> Unit = {}
    ) {
        val uniqueModules = sourceModules.distinctBy { it.directoryPath }
        if (uniqueModules.isEmpty()) return
        var succeededCount = 0
        var failedCount = 0
        var finishedCount = 0
        runSequentially(project, uniqueModules) { module, onNext ->
            runSyncMainSourceSetsToTarget(
                project = project,
                sourceModule = module,
                onSuccess = {
                    succeededCount++
                    onEachSuccess()
                },
                onFailure = {
                    failedCount++
                },
                onFinished = {
                    finishedCount++
                    if (finishedCount == uniqueModules.size) {
                        if (failedCount == 0 && succeededCount == uniqueModules.size) {
                            notify(
                                project,
                                mainSyncSuccessMessage(ALL_MODULES_LABEL),
                                NotificationType.INFORMATION
                            )
                        } else {
                            notify(
                                project,
                                mainSyncFailureMessage(ALL_MODULES_LABEL),
                                NotificationType.ERROR
                            )
                        }
                    }
                    onNext()
                },
                successMessage = null,
                failureMessage = null
            )
        }
    }

    private fun runSyncMainSourceSetsToTarget(
        project: Project,
        sourceModule: SyncModule,
        onSuccess: () -> Unit,
        onFinished: () -> Unit = {},
        onFailure: () -> Unit = {},
        successMessage: String? = mainSyncSuccessMessage(sourceModule.relativePath),
        failureMessage: String? = mainSyncFailureMessage(sourceModule.relativePath)
    ) {
        runGradleTask(
            project = project,
            module = sourceModule,
            taskName = SYNC_MAIN_SOURCE_SETS_TASK_NAME,
            successMessage = successMessage,
            failureMessage = failureMessage,
            onSuccess = onSuccess,
            onFailure = onFailure,
            onFinished = onFinished
        )
    }

    private fun mainSyncSuccessMessage(moduleLabel: String): String =
        "已同步 Main 源集至目标模块 ($moduleLabel)"

    private fun mainSyncFailureMessage(moduleLabel: String): String =
        "已同步 Main 源集至目标模块失败 ($moduleLabel)"

    private fun testSyncSuccessMessage(moduleLabel: String): String =
        "已同步 Test 源集至目标模块 ($moduleLabel)"

    private fun testSyncFailureMessage(moduleLabel: String): String =
        "已同步 Test 源集至目标模块失败 ($moduleLabel)"

    private fun publishSuccessMessage(moduleLabel: String): String =
        "已发布至 harmonyApp ($moduleLabel)"

    private fun publishFailureMessage(moduleLabel: String): String =
        "发布至 harmonyApp 失败 ($moduleLabel)"

    /**
     * 执行 source 模块的 `:syncTestSourceSetsToTarget` 任务，同步 commonTest 与 nativeTest。
     */
    fun syncTestSourceSetsToTarget(
        project: Project,
        sourceModule: SyncModule,
        onSuccess: () -> Unit = {}
    ) {
        runGradleTask(
            project = project,
            module = sourceModule,
            taskName = SYNC_TEST_SOURCE_SETS_TASK_NAME,
            successMessage = testSyncSuccessMessage(sourceModule.relativePath),
            failureMessage = testSyncFailureMessage(sourceModule.relativePath),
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
        runPublishToHarmonyApp(project, targetModule, variant)
    }

    /**
     * 依次执行所有开启了 HarmonyApp 的 ohos-target 模块的 Debug/Release 发布任务。
     *
     * 发布多个模块时合并为一条通知并显示 `(全部)`；只发布一个模块时显示该模块名称。
     */
    fun publishAllToHarmonyApp(
        project: Project,
        targetModules: List<SyncModule>,
        variant: PublishVariant,
        onEachSuccess: () -> Unit = {}
    ) {
        val uniqueModules = targetModules.distinctBy { it.directoryPath }
        if (uniqueModules.isEmpty()) return
        if (uniqueModules.size == 1) {
            val module = uniqueModules.single()
            runPublishToHarmonyApp(
                project = project,
                targetModule = module,
                variant = variant,
                onSuccess = onEachSuccess
            )
            return
        }
        var succeededCount = 0
        var failedCount = 0
        var finishedCount = 0
        runSequentially(project, uniqueModules) { module, onNext ->
            runPublishToHarmonyApp(
                project = project,
                targetModule = module,
                variant = variant,
                onSuccess = {
                    succeededCount++
                    onEachSuccess()
                },
                onFailure = {
                    failedCount++
                },
                onFinished = {
                    finishedCount++
                    if (finishedCount == uniqueModules.size) {
                        if (failedCount == 0 && succeededCount == uniqueModules.size) {
                            notify(
                                project,
                                publishSuccessMessage(ALL_MODULES_LABEL),
                                NotificationType.INFORMATION
                            )
                        } else {
                            notify(
                                project,
                                publishFailureMessage(ALL_MODULES_LABEL),
                                NotificationType.ERROR
                            )
                        }
                    }
                    onNext()
                },
                successMessage = null,
                failureMessage = null
            )
        }
    }

    private fun runPublishToHarmonyApp(
        project: Project,
        targetModule: SyncModule,
        variant: PublishVariant,
        onSuccess: () -> Unit = {},
        onFailure: () -> Unit = {},
        onFinished: () -> Unit = {},
        successMessage: String? = publishSuccessMessage(targetModule.relativePath),
        failureMessage: String? = publishFailureMessage(targetModule.relativePath)
    ) {
        runGradleTask(
            project = project,
            module = targetModule,
            taskName = variant.taskName,
            successMessage = successMessage,
            failureMessage = failureMessage,
            onSuccess = onSuccess,
            onFailure = onFailure,
            onFinished = onFinished
        )
    }

    private fun runSequentially(
        project: Project,
        modules: List<SyncModule>,
        runTask: (SyncModule, onFinished: () -> Unit) -> Unit
    ) {
        val uniqueModules = modules.distinctBy { it.directoryPath }
        fun runAt(index: Int) {
            if (project.isDisposed) return
            val module = uniqueModules.getOrNull(index) ?: return
            runTask(module) { runAt(index + 1) }
        }
        runAt(0)
    }

    private fun runGradleTask(
        project: Project,
        module: SyncModule,
        taskName: String,
        successMessage: String?,
        failureMessage: String?,
        onSuccess: () -> Unit = {},
        onFailure: () -> Unit = {},
        onFinished: () -> Unit = {}
    ) {
        val basePath = project.basePath
        if (basePath == null || findGradleWrapper(basePath) == null) {
            notify(project, GRADLE_WRAPPER_NOT_FOUND_MESSAGE, NotificationType.ERROR)
            return
        }
        val taskPath = toGradleTaskPath(module, taskName)
        val settings = ExternalSystemTaskExecutionSettings().apply {
            externalProjectPath = basePath
            taskNames = listOf(taskPath)
            externalSystemIdString = GradleConstants.SYSTEM_ID.id
        }
        val openRunWindow = KmpModuleSyncSettings.getInstance().openRunWindowOnStart
        LOG.info("Executing KMP Module Sync Gradle task: $taskPath")
        val spec = TaskExecutionSpec.create()
            .withProject(project)
            .withSystemId(GradleConstants.SYSTEM_ID)
            .withExecutorId(DefaultRunExecutor.EXECUTOR_ID)
            .withSettings(settings)
            .withProgressExecutionMode(ProgressExecutionMode.IN_BACKGROUND_ASYNC)
            .withActivateToolWindowBeforeRun(openRunWindow)
            .withActivateToolWindowOnFailure(false)
            .dontNavigateToError()
            .withCallback(object : TaskCallback {
                override fun onSuccess() {
                    handleTaskResult(succeeded = true)
                }

                override fun onFailure() {
                    handleTaskResult(succeeded = false)
                }

                private fun handleTaskResult(succeeded: Boolean) {
                    ApplicationManager.getApplication().invokeLater {
                        if (project.isDisposed) return@invokeLater
                        if (succeeded) {
                            reloadProjectFromDisk(project)
                            runCatching { onSuccess() }
                                .onFailure {
                                    LOG.warn("Failed to handle Gradle task success callback", it)
                                }
                            if (successMessage != null) {
                                notify(project, successMessage, NotificationType.INFORMATION)
                            }
                        } else {
                            LOG.warn("Gradle task $taskPath failed")
                            runCatching { onFailure() }
                                .onFailure {
                                    LOG.warn("Failed to handle Gradle task failure callback", it)
                                }
                            if (failureMessage != null) {
                                notify(project, failureMessage, NotificationType.ERROR)
                            }
                        }
                        runCatching { onFinished() }
                            .onFailure {
                                LOG.warn("Failed to handle Gradle task finish callback", it)
                            }
                    }
                }
            })
            .build()
        try {
            ExternalSystemUtil.runTask(spec)
        } catch (exception: Exception) {
            LOG.warn("Failed to start Gradle task: $taskPath", exception)
            runCatching { onFailure() }
                .onFailure { LOG.warn("Failed to handle Gradle task failure callback", it) }
            if (failureMessage != null) {
                notify(project, failureMessage, NotificationType.ERROR)
            }
            runCatching { onFinished() }
                .onFailure { LOG.warn("Failed to handle Gradle task finish callback", it) }
        }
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
