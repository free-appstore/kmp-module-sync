package io.github.free_appstore.kmp_module_sync.idea.wizard

import com.intellij.ide.util.PropertiesComponent
import com.intellij.ide.util.projectWizard.WizardContext
import com.intellij.ide.wizard.AbstractNewProjectWizardStep
import com.intellij.ide.wizard.RootNewProjectWizardStep
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.TextFieldWithBrowseButton
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBTextField
import com.intellij.ui.dsl.builder.AlignX
import com.intellij.ui.dsl.builder.Panel
import com.intellij.ui.dsl.builder.bindSelected
import com.intellij.ui.dsl.builder.selected
import com.intellij.ui.dsl.builder.whenTextChangedFromUi
import com.intellij.util.ui.JBUI
import io.github.free_appstore.kmp_module_sync.idea.settings.KmpModuleSyncSettings
import java.awt.Dimension
import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import javax.swing.JComponent
import javax.swing.JEditorPane
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener

/**
 * Kotlin Multiplatform for OHOS 生成器向导 UI。
 */
internal class KotlinMultiplatformOhosProjectWizardStep(
    private val wizardContext: WizardContext
) : AbstractNewProjectWizardStep(RootNewProjectWizardStep(wizardContext)) {

    private var projectNameValue = DEFAULT_PROJECT_NAME
    private var projectLocationValue = ""
    private var projectPackageNameValue = DEFAULT_PACKAGE_NAME
    private var templateSourceValue = TemplateSource.GITHUB
    private var useDevBranchValue = false
    private var createGitRepositoryValue = true
    private var includeAndroidValue = true
    private var includeIosValue = true
    private var includeDesktopValue = false
    private var includeWebValue = false
    private var includeServerValue = false
    private var includeTestsValue = false
    private var serverFrameworkValue = "Ktor"

    override fun setupUI(builder: Panel) {
        val gitEnabled = propertyGraph.property(true)
        val androidEnabled = propertyGraph.property(true)
        val iosEnabled = propertyGraph.property(true)
        val desktopEnabled = propertyGraph.property(false)
        val webEnabled = propertyGraph.property(false)
        val serverEnabled = propertyGraph.property(false)
        val testsEnabled = propertyGraph.property(false)
        val serverFramework = propertyGraph.property("Ktor")
        val templateSource = propertyGraph.property(TemplateSource.GITHUB.displayName)
        val officialRelease = propertyGraph.property(true)

        var nameComponent: JBTextField? = null
        var locationComponent: TextFieldWithBrowseButton? = null
        var projectIdComponent: JBTextField? = null
        var gitCheckBox: JBCheckBox? = null
        var androidCheckBox: JBCheckBox? = null
        var iosCheckBox: JBCheckBox? = null
        var desktopCheckBox: JBCheckBox? = null
        var webCheckBox: JBCheckBox? = null
        var serverCheckBox: JBCheckBox? = null
        var testsCheckBox: JBCheckBox? = null
        var previewComment: JEditorPane? = null
        var requestNameValidation: (() -> Unit)? = null

        fun updateLocationPreview() {
            val name = nameComponent?.text?.trim().orEmpty()
            // TextFieldWithBrowseButton.getText() 会展开 ~，预览必须读取原始输入文本
            val location = locationComponent?.textField?.text?.trim().orEmpty()
            val comment = previewComment ?: return
            val path = ProjectPathDisplay.format(location, name)
            comment.text = "项目将在以下位置创建：<br>${escapeHtml(path)}"
        }

        builder.row("名称") {
            textField()
                .applyToComponent {
                    text = defaultProjectName()
                    nameComponent = this
                    applyMinimumWidth(this, MIN_INPUT_WIDTH)
                    CreateButtonLocalizer.attach(this)
                }
                .validationRequestor { requestValidation ->
                    requestNameValidation = requestValidation
                }
                .validationOnInput { field ->
                    val location = locationComponent?.textField?.text?.trim().orEmpty()
                    if (projectDirectoryExists(location, field.text)) {
                        error("项目已经存在")
                    } else {
                        null
                    }
                }
                .whenTextChangedFromUi {
                    updateLocationPreview()
                    requestNameValidation?.invoke()
                }
                .align(AlignX.FILL)
        }
        builder.row("位置") {
            val locationCell = textFieldWithBrowseButton(
                FileChooserDescriptorFactory.createSingleFolderDescriptor(),
                null
            ) { it.path }
                .applyToComponent {
                    text = defaultProjectLocation()
                    locationComponent = this
                    applyMinimumWidth(this, MIN_INPUT_WIDTH)
                }
                .align(AlignX.FILL)
                .comment("")
            val locationField = locationCell.component
            locationField.addDocumentListener(object : DocumentListener {
                override fun insertUpdate(e: DocumentEvent) = onLocationChanged()

                override fun removeUpdate(e: DocumentEvent) = onLocationChanged()

                override fun changedUpdate(e: DocumentEvent) = onLocationChanged()

                private fun onLocationChanged() {
                    saveProjectLocation(locationField.textField.text)
                    updateLocationPreview()
                    requestNameValidation?.invoke()
                }
            })
            val comment = locationCell.comment
            if (comment != null) {
                previewComment = comment
            }
            updateLocationPreview()
        }
        builder.row("") {
            gitCheckBox = checkBox("创建 Git 仓库")
                .selected(true)
                .bindSelected(gitEnabled)
                .component
        }
        builder.row("项目 ID") {
            textField()
                .applyToComponent {
                    text = DEFAULT_PACKAGE_NAME
                    projectIdComponent = this
                    applyMinimumWidth(this, MIN_INPUT_WIDTH)
                }
                .align(AlignX.FILL)
                .validationOnInput { field ->
                    KotlinPackageNameValidator.validate(field.text)?.let { error(it) }
                }
        }
        builder.row("模版来源") {
            segmentedButton(
                listOf(TemplateSource.GITHUB.displayName, TemplateSource.GIT_CODE.displayName)
            ) { item ->
                text = item
            }.bind(templateSource)
            checkBox("正式版")
                .selected(true)
                .bindSelected(officialRelease)
        }
        builder.row {
            checkBox("HarmonyOS")
                .selected(true)
                .enabled(false)
                .comment("使用基于 CPF-KMP-CMP 的 Compose Multiplatform UI 框架")
        }
        builder.row {
            androidCheckBox = checkBox("Android")
                .selected(true)
                .bindSelected(androidEnabled)
                .comment("使用基于 Jetpack Compose 的 Compose Multiplatform UI 框架")
                .component
        }
        builder.row {
            iosCheckBox = checkBox("iOS")
                .selected(true)
                .bindSelected(iosEnabled)
                .comment("使用 Compose Multiplatform UI 框架")
                .component
        }
        builder.row {
            desktopCheckBox = checkBox("桌面")
                .bindSelected(desktopEnabled)
                .comment("使用 Compose Multiplatform UI 框架")
                .component
        }
        builder.row {
            webCheckBox = checkBox("Web")
                .bindSelected(webEnabled)
                .comment("使用 Compose Multiplatform UI 框架")
                .component
        }
        builder.row {
            serverCheckBox = checkBox("服务器")
                .bindSelected(serverEnabled)
                .comment("使用 Ktor 框架，或者使用 Spring Boot 框架")
                .component
        }
        builder.indent {
            row {
                label("框架")
                segmentedButton(listOf("Ktor", "Spring Boot")) { item ->
                    text = item
                }.bind(serverFramework)
            }.enabledIf(serverEnabled)
        }
        builder.row {
            testsCheckBox = checkBox("包含测试").bindSelected(testsEnabled).component
        }
        builder.separator()
        builder.row {
            comment("当前生成器由 KMP Module Sync 插件提供技术支持")
        }
        builder.row {
            text("在 <a href=\"https://klibs.io\">klibs.io</a> 上发现 KMP 库")
        }
        builder.row {
            text(
                "在 <a href=\"https://maven.eazytec-cloud.com/nexus\">maven.eazytec-cloud.com</a> " +
                    "上发现支持 HarmonyOS 的 KMP 库"
            )
        }

        builder.onApply {
            val name = nameComponent?.text?.trim().orEmpty().ifEmpty { defaultProjectName() }
            val location = locationComponent?.textField?.text?.trim().orEmpty()
                .ifEmpty { defaultProjectLocation() }
            val packageName = projectIdComponent?.text?.trim().orEmpty()
                .ifEmpty { DEFAULT_PACKAGE_NAME }
            projectNameValue = name
            projectLocationValue = location
            saveProjectLocation(location)
            projectPackageNameValue = packageName
            templateSourceValue =
                if (templateSource.get() == TemplateSource.GIT_CODE.displayName) {
                    TemplateSource.GIT_CODE
                } else {
                    TemplateSource.GITHUB
                }
            useDevBranchValue = !officialRelease.get()
            createGitRepositoryValue = gitCheckBox?.isSelected == true
            includeAndroidValue = androidCheckBox?.isSelected == true
            includeIosValue = iosCheckBox?.isSelected == true
            includeDesktopValue = desktopCheckBox?.isSelected == true
            includeWebValue = webCheckBox?.isSelected == true
            includeServerValue = serverCheckBox?.isSelected == true
            includeTestsValue = testsCheckBox?.isSelected == true
            serverFrameworkValue = serverFramework.get()
            val projectDir = ProjectPathResolver.resolve(location, name)
            wizardContext.projectName = name
            wizardContext.setProjectFileDirectory(projectDir, true)
        }
        ApplicationManager.getApplication().invokeLater {
            requestNameValidation?.invoke()
        }
    }

    override fun setupProject(project: Project) {
        val name = projectNameValue.ifBlank { defaultProjectName() }
        val location = projectLocationValue.ifBlank { defaultProjectLocation() }
        val packageName = projectPackageNameValue.ifBlank { DEFAULT_PACKAGE_NAME }
        val targetDir = ProjectPathResolver.resolve(location, name)
        val packageError = KotlinPackageNameValidator.validate(packageName)
        if (packageError != null) {
            notifyError(project, "项目 ID 不合法：$packageError")
            return
        }
        val config = ProjectGenerationConfig(
            projectName = name,
            packageName = packageName,
            includeHarmonyOS = true,
            includeAndroid = includeAndroidValue,
            includeIos = includeIosValue,
            includeDesktop = includeDesktopValue,
            includeWeb = includeWebValue,
            includeServer = includeServerValue,
            includeTests = includeTestsValue,
            serverFramework = serverFrameworkValue,
            createGitRepository = createGitRepositoryValue,
            templateSource = templateSourceValue,
            useDevBranch = useDevBranchValue
        )
        try {
            val error = generateTemplateWithProgress(project, config, targetDir)
            if (error != null) {
                LOG.warn("Failed to generate project from KMP Module Sync template", error)
                notifyError(project, error.message ?: error.javaClass.simpleName)
            } else {
                VirtualFileManager.getInstance().syncRefresh()
            }
        } catch (e: Exception) {
            LOG.warn("Failed to generate project from KMP Module Sync template", e)
            notifyError(project, e.message ?: e.javaClass.simpleName)
        }
    }

    private fun generateTemplateWithProgress(
        project: Project,
        config: ProjectGenerationConfig,
        targetDir: Path
    ): Throwable? {
        val title = "正在创建 ${config.projectName}"
        if (ApplicationManager.getApplication().isDispatchThread) {
            var error: Throwable? = null
            ProgressManager.getInstance().runProcessWithProgressSynchronously(
                {
                    val indicator = ProgressManager.getInstance().progressIndicator
                    try {
                        TemplateProjectGenerator.generate(config, targetDir) { message, fraction ->
                            indicator?.text = message
                            indicator?.fraction = fraction
                        }
                    } catch (t: Throwable) {
                        error = t
                    }
                },
                title,
                false,
                project
            )
            return error
        }

        val latch = CountDownLatch(1)
        var error: Throwable? = null
        val task = object : Task.Backgroundable(project, title, false) {
            override fun run(indicator: ProgressIndicator) {
                try {
                    TemplateProjectGenerator.generate(config, targetDir) { message, fraction ->
                        indicator.text = message
                        indicator.fraction = fraction
                    }
                } catch (t: Throwable) {
                    error = t
                } finally {
                    latch.countDown()
                }
            }

            override fun onThrowable(t: Throwable) {
                if (error == null) error = t
                latch.countDown()
            }
        }
        ProgressManager.getInstance().run(task)
        return try {
            latch.await()
            error
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            e
        }
    }

    private fun notifyError(project: Project, message: String) {
        NotificationGroupManager.getInstance()
            .getNotificationGroup(NOTIFICATION_GROUP_ID)
            .createNotification("创建项目失败：$message", NotificationType.ERROR)
            .notify(project)
    }

    private fun defaultProjectName(): String = DEFAULT_PROJECT_NAME

    private fun defaultProjectLocation(): String {
        val settings = KmpModuleSyncSettings.getInstance()
        migrateLegacyProjectLocation(settings)
        return settings.projectLocation
    }

    private fun saveProjectLocation(location: String) {
        val trimmed = location.trim()
        if (trimmed.isNotBlank()) {
            KmpModuleSyncSettings.getInstance().projectLocation = trimmed
        }
    }

    private fun migrateLegacyProjectLocation(settings: KmpModuleSyncSettings) {
        val properties = PropertiesComponent.getInstance()
        val legacyLocation = properties.getValue(LEGACY_PROJECT_LOCATION_KEY) ?: return
        if (settings.projectLocation == KmpModuleSyncSettings.DEFAULT_PROJECT_LOCATION) {
            val home = System.getProperty("user.home")?.takeIf { it.isNotBlank() }
            val expandedDefault = home?.let { Path.of(it, "IdeaProjects").normalize().toString() }
            settings.projectLocation =
                if (expandedDefault != null &&
                    (legacyLocation == expandedDefault || legacyLocation == "$expandedDefault/")
                ) {
                    KmpModuleSyncSettings.DEFAULT_PROJECT_LOCATION
                } else {
                    legacyLocation
                }
        }
        properties.unsetValue(LEGACY_PROJECT_LOCATION_KEY)
    }

    private fun projectDirectoryExists(location: String, projectName: String): Boolean {
        val effectiveLocation = location.trim().ifEmpty { defaultProjectLocation() }
        val effectiveName = projectName.trim().ifEmpty { defaultProjectName() }
        return ProjectPathResolver.exists(effectiveLocation, effectiveName)
    }

    private fun escapeHtml(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace(" ", "&nbsp;")

    private fun applyMinimumWidth(component: JComponent, width: Int) {
        val preferredSize = component.preferredSize
        component.minimumSize = Dimension(width, preferredSize.height)
    }

    companion object {
        private const val DEFAULT_PROJECT_NAME = "ohos-kmp-sample"
        private const val DEFAULT_PACKAGE_NAME = "com.example.kmp"
        private const val NOTIFICATION_GROUP_ID = "KMP Module Sync"
        private const val LEGACY_PROJECT_LOCATION_KEY = "kmp.module.sync.project.location"
        private val MIN_INPUT_WIDTH = JBUI.scale(350)
        private val LOG = Logger.getInstance(KotlinMultiplatformOhosProjectWizardStep::class.java)
    }
}
