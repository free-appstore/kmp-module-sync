package io.github.free_appstore.kmp_module_sync.idea.wizard

import com.intellij.ide.wizard.GeneratorNewProjectWizardBuilderAdapter

/**
 * 将 Kotlin Multiplatform for OHOS 生成器注册到新建项目对话框的 Generators 分组中。
 */
internal class KotlinMultiplatformOhosModuleBuilder :
    GeneratorNewProjectWizardBuilderAdapter(KotlinMultiplatformOhosProjectGenerator())
