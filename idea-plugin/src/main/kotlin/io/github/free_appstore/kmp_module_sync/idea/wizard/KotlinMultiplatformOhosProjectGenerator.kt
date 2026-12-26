package io.github.free_appstore.kmp_module_sync.idea.wizard

import com.intellij.ide.util.projectWizard.WizardContext
import com.intellij.ide.wizard.GeneratorNewProjectWizard
import com.intellij.ide.wizard.NewProjectWizardStep
import com.intellij.openapi.util.IconLoader
import javax.swing.Icon

/**
 * Kotlin Multiplatform for OHOS 项目生成器。
 */
internal class KotlinMultiplatformOhosProjectGenerator : GeneratorNewProjectWizard {

    override val id: String = "kmp-module-sync.kotlin-multiplatform-ohos"
    override val name: String = "Kotlin Multiplatform for OHOS"
    override val icon: Icon = IconLoader.getIcon(
        "/icons/kmpModuleSync.svg",
        KotlinMultiplatformOhosProjectGenerator::class.java
    )

    override fun createStep(context: WizardContext): NewProjectWizardStep =
        KotlinMultiplatformOhosProjectWizardStep(context)
}
