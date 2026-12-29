package io.github.free_appstore.kmp_module_sync.idea.settings

import com.intellij.openapi.options.BoundConfigurable
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.DialogPanel
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.dsl.builder.panel
import io.github.free_appstore.kmp_module_sync.idea.wizard.DependencySource
import io.github.free_appstore.kmp_module_sync.idea.wizard.TemplateOption

/**
 * IDEA 设置 -> 工具 -> KMP Module Sync 配置页面。
 */
class KmpModuleSyncConfigurable : BoundConfigurable("KMP Module Sync") {

    private var groupDependenciesCheckBox: JBCheckBox? = null
    private var hideEmptyGroupsCheckBox: JBCheckBox? = null
    private var openRunWindowOnStartCheckBox: JBCheckBox? = null
    private var defaultTemplateSourceComboBox: ComboBox<String>? = null
    private var defaultDependencySourceComboBox: ComboBox<String>? = null
    private var defaultCreateGitRepositoryCheckBox: JBCheckBox? = null
    private var defaultIncludeTestsCheckBox: JBCheckBox? = null

    override fun createPanel(): DialogPanel = panel {
        group("工具窗口设置") {
            row {
                checkBox("依赖项按组分类")
                    .applyToComponent {
                        groupDependenciesCheckBox = this
                    }
                    .comment("开启后依赖项按 group 分类显示，关闭后合并显示 group:name")
            }
            row {
                checkBox("隐藏空的组")
                    .applyToComponent {
                        hideEmptyGroupsCheckBox = this
                    }
                    .comment("开启后隐藏没有依赖项的空分组")
            }
            row {
                checkBox("启动时打开运行窗口")
                    .applyToComponent {
                        openRunWindowOnStartCheckBox = this
                    }
                    .comment("开启后执行同步或发布任务时会自动打开“运行”工具窗口")
            }
        }
        group("生成器设置") {
            row("默认模版来源") {
                comboBox(TemplateOption.entries.map { it.displayName })
                    .applyToComponent {
                        defaultTemplateSourceComboBox = this
                    }
            }
            row("默认依赖来源") {
                comboBox(DependencySource.entries.map { it.displayName })
                    .applyToComponent {
                        defaultDependencySourceComboBox = this
                    }
            }
            row {
                checkBox("默认创建 Git 仓库")
                    .applyToComponent {
                        defaultCreateGitRepositoryCheckBox = this
                    }
            }
            row {
                checkBox("默认包含测试")
                    .applyToComponent {
                        defaultIncludeTestsCheckBox = this
                    }
            }
        }
        onReset {
            val settings = KmpModuleSyncSettings.getInstance()
            groupDependenciesCheckBox?.isSelected = settings.groupDependencies
            hideEmptyGroupsCheckBox?.isSelected = settings.hideEmptyGroups
            openRunWindowOnStartCheckBox?.isSelected = settings.openRunWindowOnStart
            defaultTemplateSourceComboBox?.selectedItem = settings.defaultTemplateSource
            defaultDependencySourceComboBox?.selectedItem = settings.defaultDependencySource
            defaultCreateGitRepositoryCheckBox?.isSelected = settings.defaultCreateGitRepository
            defaultIncludeTestsCheckBox?.isSelected = settings.defaultIncludeTests
        }
        onApply {
            val settings = KmpModuleSyncSettings.getInstance()
            settings.groupDependencies = groupDependenciesCheckBox?.isSelected ?: true
            settings.hideEmptyGroups =
                hideEmptyGroupsCheckBox?.isSelected ?: KmpModuleSyncSettings.DEFAULT_HIDE_EMPTY_GROUPS
            settings.openRunWindowOnStart =
                openRunWindowOnStartCheckBox?.isSelected
                    ?: KmpModuleSyncSettings.DEFAULT_OPEN_RUN_WINDOW_ON_START
            settings.defaultTemplateSource = defaultTemplateSourceComboBox?.selectedItem as? String
                ?: KmpModuleSyncSettings.DEFAULT_TEMPLATE_SOURCE
            settings.defaultDependencySource = defaultDependencySourceComboBox?.selectedItem as? String
                ?: KmpModuleSyncSettings.DEFAULT_DEPENDENCY_SOURCE
            settings.defaultCreateGitRepository = defaultCreateGitRepositoryCheckBox?.isSelected ?: true
            settings.defaultIncludeTests = defaultIncludeTestsCheckBox?.isSelected ?: false
        }
        onIsModified {
            val settings = KmpModuleSyncSettings.getInstance()
            (groupDependenciesCheckBox?.isSelected ?: true) != settings.groupDependencies ||
                (hideEmptyGroupsCheckBox?.isSelected
                    ?: KmpModuleSyncSettings.DEFAULT_HIDE_EMPTY_GROUPS) != settings.hideEmptyGroups ||
                (openRunWindowOnStartCheckBox?.isSelected
                    ?: KmpModuleSyncSettings.DEFAULT_OPEN_RUN_WINDOW_ON_START) !=
                settings.openRunWindowOnStart ||
                (defaultTemplateSourceComboBox?.selectedItem as? String ?: settings.defaultTemplateSource) !=
                settings.defaultTemplateSource ||
                (defaultDependencySourceComboBox?.selectedItem as? String ?: settings.defaultDependencySource) !=
                settings.defaultDependencySource ||
                (defaultCreateGitRepositoryCheckBox?.isSelected ?: true) !=
                settings.defaultCreateGitRepository ||
                (defaultIncludeTestsCheckBox?.isSelected ?: false) != settings.defaultIncludeTests
        }
    }
}
