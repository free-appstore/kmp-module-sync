package io.github.free_appstore.kmp_module_sync.idea.settings

import com.intellij.openapi.options.BoundConfigurable
import com.intellij.openapi.ui.DialogPanel
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.dsl.builder.panel

/**
 * IDEA 设置 -> 工具 -> KMP Module Sync 配置页面。
 */
class KmpModuleSyncConfigurable : BoundConfigurable("KMP Module Sync") {

    private var groupDependenciesCheckBox: JBCheckBox? = null

    override fun createPanel(): DialogPanel = panel {
        group("工具窗口设置") {
            row {
                checkBox("依赖项按组分类")
                    .applyToComponent {
                        groupDependenciesCheckBox = this
                    }
                    .comment("开启后依赖项按 group 分类显示，关闭后合并显示 group:name")
            }
        }
        onReset {
            groupDependenciesCheckBox?.isSelected =
                KmpModuleSyncSettings.getInstance().groupDependencies
        }
        onApply {
            KmpModuleSyncSettings.getInstance().groupDependencies =
                groupDependenciesCheckBox?.isSelected ?: true
        }
        onIsModified {
            val current = groupDependenciesCheckBox?.isSelected ?: true
            current != KmpModuleSyncSettings.getInstance().groupDependencies
        }
    }
}
