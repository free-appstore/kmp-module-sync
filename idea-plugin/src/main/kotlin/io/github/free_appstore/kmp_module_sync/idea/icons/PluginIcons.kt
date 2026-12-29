package io.github.free_appstore.kmp_module_sync.idea.icons

import com.intellij.icons.AllIcons
import com.intellij.openapi.util.IconLoader
import com.intellij.ui.LayeredIcon
import javax.swing.Icon

/**
 * 插件自定义图标的统一加载入口，避免各处重复加载图标。
 */
internal object PluginIcons {

    val GearKotlin = layeredIcon(Actions.Kotlin, Modifiers.Gear)

    @JvmField
    val RefreshKotlin = layeredIcon(Actions.Kotlin, Modifiers.Refresh)

    val Refresh = AllIcons.Actions.Refresh

    val GreenUpload = Actions.GreenUpload

    val BlueUpload = Actions.BlueUpload

    val Forward = AllIcons.Actions.Forward

    val Expandall = AllIcons.Actions.Expandall

    val Module = AllIcons.Nodes.Module

    val ModuleFolder = layeredIcon(Actions.Folder, Modifiers.Module)

    val RunFolder = layeredIcon(Actions.Folder, Modifiers.Run)

    val C = AllIcons.FileTypes.C

    val Gradle = AllIcons.FileTypes.Gradle

    val ShowLibraryContents = AllIcons.ObjectBrowser.ShowLibraryContents

    val LibraryFolder = layeredIcon(Actions.Folder, Modifiers.Library)

    val Edit = AllIcons.Actions.Edit

    val Collapseall = AllIcons.Actions.Collapseall

    val Locate = AllIcons.General.Locate

    val Settings = AllIcons.General.Settings

    private object Actions {

        val Folder = load("actions/folder.svg")

        val Kotlin = load("actions/kotlin.svg")

        val BlueUpload = load("actions/upload_blue.svg")

        val GreenUpload = load("actions/upload_green.svg")
    }

    private object Modifiers {

        val Gear = load("modifiers/gear.svg")

        val Library = load("modifiers/library.svg")

        val Module = load("modifiers/module.svg")

        val Refresh = load("modifiers/refresh.svg")

        val Run = load("modifiers/run.svg")
    }

    private fun load(path: String): Icon = IconLoader.getIcon("/icons/$path", PluginIcons::class.java)

    private fun layeredIcon(icon: Icon, modifier: Icon): Icon {
        return LayeredIcon(2).apply {
            setIcon(icon, 0)
            setIcon(modifier, 1)
        }
    }
}
