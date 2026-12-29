package io.github.free_appstore.kmp_module_sync.idea.wizard

import com.intellij.ide.util.PropertiesComponent
import com.intellij.ide.util.projectWizard.WizardContext
import com.intellij.ide.wizard.AbstractNewProjectWizardStep
import com.intellij.ide.wizard.RootNewProjectWizardStep
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.ProjectManager
import com.intellij.openapi.ui.TextFieldWithBrowseButton
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBTextField
import com.intellij.ui.dsl.builder.*
import com.intellij.util.ui.JBUI
import io.github.free_appstore.kmp_module_sync.idea.settings.KmpModuleSyncSettings
import java.awt.Dimension
import java.io.File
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
    private var dependencySourceValue = DependencySource.DEFAULT
    private var createGitRepositoryValue = true
    private var includeAndroidValue = true
    private var includeIosValue = true
    private var includeDesktopValue = false
    private var includeWebValue = false
    private var includeServerValue = false
    private var includeTestsValue = false
    private var serverFrameworkValue = "Ktor"
    private var agpVersionValue = AndroidSdkOptions.DEFAULT_AGP_VERSION
    private var androidMinSdkValue = AndroidSdkOptions.minSdkValue(AndroidSdkOptions.DEFAULT_MIN_SDK_LABEL)
    private var androidCompileSdkValue = AndroidSdkOptions.DEFAULT_COMPILE_SDK_OPTION.compileSdk
    private var androidCompileSdkMinorValue = AndroidSdkOptions.DEFAULT_COMPILE_SDK_OPTION.compileSdkMinor

    override fun setupUI(builder: Panel) {
        val settings = KmpModuleSyncSettings.getInstance()
        val gitEnabled = propertyGraph.property(settings.defaultCreateGitRepository)
        val androidEnabled = propertyGraph.property(true)
        val iosEnabled = propertyGraph.property(true)
        val desktopEnabled = propertyGraph.property(false)
        val webEnabled = propertyGraph.property(false)
        val serverEnabled = propertyGraph.property(false)
        val testsEnabled = propertyGraph.property(settings.defaultIncludeTests)
        val serverFramework = propertyGraph.property("Ktor")
        val ideBaselineVersion = AndroidSdkOptions.currentIdeBaselineVersion()
        val isAndroidStudio = AndroidSdkOptions.currentIdeIsAndroidStudio()
        val agpVersionOptions = AndroidSdkOptions
            .agpVersions(ideBaselineVersion, isAndroidStudio)
            .map(AndroidSdkOptions::agpVersionLabel)
        val minSdkOptions = AndroidSdkOptions.minSdkOptions()
        val compileSdkOptions = AndroidSdkOptions.compileSdkOptions(ideBaselineVersion, isAndroidStudio)
        val agpVersion = propertyGraph.property(agpVersionOptions.first())
        val androidMinSdk = propertyGraph.property(AndroidSdkOptions.DEFAULT_MIN_SDK_LABEL)
        val androidCompileSdk = propertyGraph.property(
            compileSdkOptions.firstOrNull {
                it.compileSdk == AndroidSdkOptions.DEFAULT_COMPILE_SDK_OPTION.compileSdk &&
                        it.compileSdkMinor == AndroidSdkOptions.DEFAULT_COMPILE_SDK_OPTION.compileSdkMinor
            } ?: compileSdkOptions.first()
        )
        val templateOption = propertyGraph.property(
            TemplateOption.fromDisplayName(settings.defaultTemplateSource).displayName
        )
        val dependencySource = propertyGraph.property(
            DependencySource.fromDisplayName(settings.defaultDependencySource).displayName
        )

        var nameComponent: JBTextField? = null
        var locationComponent: TextFieldWithBrowseButton? = null
        var projectIdComponent: JBTextField? = null
        var gitCheckBox: JBCheckBox? = null
        var installGitLink: JComponent? = null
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

        fun refreshInstallGitLink() {
            val project = wizardContext.project ?: ProjectManager.getInstance().defaultProject
            ApplicationManager.getApplication().executeOnPooledThread {
                val gitInstalled = runCatching {
                    GitInstallationSupport.isLocalGitInstalled(project)
                }.getOrDefault(false)
                ApplicationManager.getApplication().invokeLater(
                    { installGitLink?.isVisible = !gitInstalled },
                    ModalityState.any()
                )
            }
        }

        builder.customizeSpacingConfiguration(WizardSpacingConfiguration()) {
            row {
                label("名称").align(AlignX.RIGHT).gap(RightGap.COLUMNS)
                @Suppress("UnstableApiUsage")
                textField()
                    .applyToComponent {
                        text = defaultProjectName()
                        nameComponent = this
                        CreateButtonLocalizer.attach(this)
                    }
                    .validationRequestor { requestValidation ->
                        requestNameValidation = requestValidation
                    }
                    .validationOnInput { field ->
                        val location = locationComponent?.textField?.text?.trim().orEmpty()
                        val exists = projectDirectoryExists(location, field.text)
                        CreateButtonLocalizer.setCreateEnabled(field, !exists)
                        if (exists) {
                            error("项目已经存在")
                        } else {
                            null
                        }
                    }
                    .whenTextChangedFromUi {
                        updateLocationPreview()
                        requestNameValidation?.invoke()
                    }
                    .resizableColumn()
                    .align(AlignX.FILL)
            }.layout(RowLayout.LABEL_ALIGNED)
            row {
                label("位置").align(AlignX.RIGHT).gap(RightGap.COLUMNS)
                val locationField = TextFieldWithBrowseButton().apply {
                    addBrowseFolderListener(
                        null,
                        FileChooserDescriptorFactory.createSingleFolderDescriptor()
                    )
                }
                val locationCell = cell(locationField)
                    .applyToComponent {
                        text = defaultProjectLocation()
                        locationComponent = this
                        applyMinimumWidth(this, MIN_INPUT_WIDTH)
                    }
                    .align(AlignX.FILL)
                    .comment("")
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
            }.layout(RowLayout.LABEL_ALIGNED)
            row("") {
                gitCheckBox = checkBox("创建 Git 仓库")
                    .selected(settings.defaultCreateGitRepository)
                    .bindSelected(gitEnabled)
                    .component
                installGitLink = link("安装 Git") {
                    val project = wizardContext.project ?: ProjectManager.getInstance().defaultProject
                    GitInstallationSupport.installGit(project) {
                        refreshInstallGitLink()
                    }
                }
                    .applyToComponent { isVisible = false }
                    .component
            }
            row {
                label("项目 ID").align(AlignX.RIGHT).gap(RightGap.COLUMNS)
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
            }.layout(RowLayout.LABEL_ALIGNED)
            row {
                label("模版来源").align(AlignX.RIGHT).gap(RightGap.COLUMNS)
                comboBox(TemplateOption.entries.map { it.displayName })
                    .bindItem(templateOption)
                    .align(AlignX.LEFT)
                label("依赖来源").gap(RightGap.SMALL)
                comboBox(DependencySource.entries.map { it.displayName })
                    .bindItem(dependencySource)
                    .align(AlignX.LEFT)
            }.layout(RowLayout.LABEL_ALIGNED)
            row {
                checkBox("HarmonyOS")
                    .selected(true)
                    .enabled(false)
                    .comment("使用基于 CPF-KMP-CMP 的 Compose Multiplatform UI 框架")
            }
            row {
                androidCheckBox = checkBox("Android")
                    .selected(true)
                    .bindSelected(androidEnabled)
                    .comment("使用基于 Jetpack Compose 的 Compose Multiplatform UI 框架")
                    .component
            }
            indent {
                row {
                    label("AGP")
                    comboBox(agpVersionOptions)
                        .bindItem(agpVersion)
                    label("最低 SDK")
                    comboBox(minSdkOptions)
                        .bindItem(androidMinSdk)
                    label("编译 SDK")
                    comboBox(compileSdkOptions)
                        .bindItem(androidCompileSdk)
                }.enabledIf(androidEnabled)
            }
            row {
                iosCheckBox = checkBox("iOS")
                    .selected(true)
                    .bindSelected(iosEnabled)
                    .comment("使用 Compose Multiplatform UI 框架")
                    .component
            }
            row {
                desktopCheckBox = checkBox("桌面")
                    .bindSelected(desktopEnabled)
                    .comment("使用 Compose Multiplatform UI 框架")
                    .component
            }
            row {
                webCheckBox = checkBox("Web")
                    .bindSelected(webEnabled)
                    .comment("使用 Compose Multiplatform UI 框架")
                    .component
            }
            row {
                serverCheckBox = checkBox("服务器")
                    .bindSelected(serverEnabled)
                    .comment("使用 Ktor 框架，或者使用 Spring Boot 框架")
                    .component
            }
            indent {
                row {
                    label("框架")
                    segmentedButton(listOf("Ktor", "Spring Boot")) { item ->
                        text = item
                    }.bind(serverFramework)
                }.enabledIf(serverEnabled)
            }
            row {
                testsCheckBox = checkBox("包含测试")
                    .selected(settings.defaultIncludeTests)
                    .bindSelected(testsEnabled)
                    .component
            }
            separator()
            row {
                comment("当前生成器由 KMP Module Sync 插件提供技术支持")
            }
            row {
                text("在 <a href=\"https://klibs.io\">klibs.io</a> 上发现 KMP 库")
            }
            row {
                text(
                    "在 <a href=\"https://maven.eazytec-cloud.com/nexus\">maven.eazytec-cloud.com</a> " +
                            "上发现支持 HarmonyOS 的 KMP 库"
                )
            }

            onApply {
                val location = locationComponent?.textField?.text?.trim().orEmpty()
                    .ifEmpty { defaultProjectLocation() }
                val name = nameComponent?.text?.trim().orEmpty().ifEmpty { defaultProjectName(location) }
                val packageName = projectIdComponent?.text?.trim().orEmpty()
                    .ifEmpty { DEFAULT_PACKAGE_NAME }
                projectNameValue = name
                projectLocationValue = location
                saveProjectLocation(location)
                projectPackageNameValue = packageName
                val selectedTemplateOption = TemplateOption.fromDisplayName(templateOption.get())
                templateSourceValue = selectedTemplateOption.source
                useDevBranchValue = selectedTemplateOption.useDevBranch
                dependencySourceValue = DependencySource.fromDisplayName(dependencySource.get())
                createGitRepositoryValue = gitCheckBox?.isSelected == true
                includeAndroidValue = androidCheckBox?.isSelected == true
                includeIosValue = iosCheckBox?.isSelected == true
                includeDesktopValue = desktopCheckBox?.isSelected == true
                includeWebValue = webCheckBox?.isSelected == true
                includeServerValue = serverCheckBox?.isSelected == true
                includeTestsValue = testsCheckBox?.isSelected == true
                serverFrameworkValue = serverFramework.get()
                agpVersionValue = AndroidSdkOptions.agpVersionValue(agpVersion.get())
                androidMinSdkValue = AndroidSdkOptions.minSdkValue(androidMinSdk.get())
                val compileSdkOption = androidCompileSdk.get()
                androidCompileSdkValue = compileSdkOption.compileSdk
                androidCompileSdkMinorValue = compileSdkOption.compileSdkMinor
                val projectDir = ProjectPathResolver.resolve(location, name)
                wizardContext.projectName = name
                wizardContext.setProjectFileDirectory(projectDir, true)
            }
        }
        ApplicationManager.getApplication().invokeLater {
            requestNameValidation?.invoke()
        }
        refreshInstallGitLink()
    }

    override fun setupProject(project: Project) {
        val location = projectLocationValue.ifBlank { defaultProjectLocation() }
        val name = projectNameValue.ifBlank { defaultProjectName(location) }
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
            useDevBranch = useDevBranchValue,
            dependencySource = dependencySourceValue,
            agpVersion = agpVersionValue,
            androidMinSdk = androidMinSdkValue,
            androidCompileSdk = androidCompileSdkValue,
            androidCompileSdkMinor = androidCompileSdkMinorValue
        )
        try {
            val error = generateTemplateWithProgress(project, config, targetDir)
            if (error != null) {
                LOG.warn("Failed to generate project from KMP Module Sync template", error)
                notifyError(project, error.message ?: error.javaClass.simpleName)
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

    private fun defaultProjectName(location: String = defaultProjectLocation()): String {
        var index = 0
        while (true) {
            val candidate = if (index == 0) DEFAULT_PROJECT_NAME else "$DEFAULT_PROJECT_NAME$index"
            if (!projectDirectoryExists(location, candidate)) return candidate
            index++
        }
    }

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
            val expandedDefault = home?.let { File(it, "IdeaProjects").normalize().path }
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
        val effectiveName = projectName.trim().ifEmpty { defaultProjectName(effectiveLocation) }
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

    private class WizardSpacingConfiguration(
        private val base: SpacingConfiguration = IntelliJSpacingConfiguration()
    ) : SpacingConfiguration by base {
        override val horizontalColumnsGap: Int get() = 12
        override val verticalComponentGap: Int get() = 6
    }

    companion object {
        private const val DEFAULT_PROJECT_NAME = "kmp-demo"
        private const val DEFAULT_PACKAGE_NAME = "com.example.kmp"
        private const val NOTIFICATION_GROUP_ID = "KMP Module Sync"
        private const val LEGACY_PROJECT_LOCATION_KEY = "kmp.module.sync.project.location"
        private val MIN_INPUT_WIDTH = JBUI.scale(308)
        private val LOG = Logger.getInstance(KotlinMultiplatformOhosProjectWizardStep::class.java)
    }
}
