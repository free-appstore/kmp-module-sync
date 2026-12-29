package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import com.intellij.openapi.actionSystem.ActionGroup
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.ActionPlaces
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.actionSystem.ex.ActionUtil
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.project.Project
import com.intellij.ui.treeStructure.Tree
import io.github.free_appstore.kmp_module_sync.idea.icons.PluginIcons
import io.github.free_appstore.kmp_module_sync.idea.module.DependencyVersionPair
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.Icon
import javax.swing.tree.DefaultMutableTreeNode

/**
 * 模块树节点的右键菜单。
 */
internal class ModuleContextMenu(
    private val tree: Tree,
    private val project: Project,
    private val onSyncRequested: () -> Unit
) : MouseAdapter() {

    override fun mousePressed(e: MouseEvent) {
        showPopupMenuIfNeeded(e)
    }

    override fun mouseReleased(e: MouseEvent) {
        showPopupMenuIfNeeded(e)
    }

    private fun showPopupMenuIfNeeded(e: MouseEvent) {
        if (!e.isPopupTrigger) return
        val path = tree.getPathForLocation(e.x, e.y) ?: return
        val node = path.lastPathComponent as? DefaultMutableTreeNode ?: return
        val actionGroup = when (val userObject = node.userObject) {
            is PairTreeNode -> {
                tree.selectionPath = path
                createPairActionGroup(userObject)
            }

            is DependencyVersionTreeNode -> {
                tree.selectionPath = path
                createDependencyActionGroup(userObject.dependency)
            }

            else -> return
        }
        val popupMenu = ActionManager.getInstance().createActionPopupMenu(
            ActionPlaces.TOOLWINDOW_POPUP,
            actionGroup
        )
        popupMenu.setTargetComponent(tree)
        popupMenu.component.show(tree, e.x, e.y)
    }

    private fun createPairActionGroup(pairNode: PairTreeNode): ActionGroup {
        val pair = pairNode.pair
        return DefaultActionGroup().apply {
            add(
                createAction(
                    text = syncTitleWithStatus(pairNode),
                    icon = PluginIcons.Refresh,
                    enabled = pair.source != null
                ) {
                    pair.source?.let { source ->
                        SyncTaskRunner.syncMainSourceSetsToTarget(project, source) {
                            onSyncRequested()
                        }
                    }
                }
            )
            if (pair.hasCommonTest) {
                add(
                    createAction(
                        text = "同步 Test 源集至目标模块 ${pairNode.testSyncStatus.label}",
                        icon = PluginIcons.Refresh,
                        enabled = pair.source != null
                    ) {
                        pair.source?.let { source ->
                            SyncTaskRunner.syncTestSourceSetsToTarget(project, source) {
                                onSyncRequested()
                            }
                        }
                    }
                )
            }
            if (pair.isHarmonyAppEnabled) {
                addSeparator()
                PublishVariant.entries.forEach { variant ->
                    add(
                        createAction(
                            text = "发布 ${variant.label} 至 harmonyApp",
                            icon = variant.icon,
                            enabled = pair.target != null
                        ) {
                            pair.target?.let { target ->
                                SyncTaskRunner.publishToHarmonyApp(project, target, variant)
                            }
                        }
                    )
                }
            }
            addSeparator()
            add(
                createAction(
                    text = "前往 source 模块",
                    icon = PluginIcons.Module,
                    enabled = pair.source != null
                ) {
                    pair.source?.let { source ->
                        ModuleDirectoryNavigator.open(project, source)
                    }
                }
            )
            add(
                createAction(
                    text = "前往 ohos-target 模块",
                    icon = PluginIcons.Module,
                    enabled = pair.target != null
                ) {
                    pair.target?.let { target ->
                        ModuleDirectoryNavigator.open(project, target)
                    }
                }
            )
            add(
                createAction(
                    text = "前往目标源集目录",
                    icon = PluginIcons.Module,
                    enabled = pair.target != null
                ) {
                    pair.target?.let { target ->
                        TargetSourceSetNavigator.open(project, target)
                    }
                }
            )
        }
    }

    private fun syncTitleWithStatus(pairNode: PairTreeNode): String =
        "同步 Main 源集至目标模块 ${pairNode.syncStatus.label}"

    private fun createDependencyActionGroup(dependency: DependencyVersionPair): ActionGroup =
        DefaultActionGroup().apply {
            add(
                createAction(
                    text = "编辑 source 依赖版本",
                    icon = PluginIcons.Edit,
                    enabled = dependency.sourceLocation != null
                ) {
                    dependency.sourceLocation?.let { SourceLocationNavigator.open(project, it) }
                }
            )
            add(
                createAction(
                    text = "编辑 ohos-target 依赖版本",
                    icon = PluginIcons.Edit,
                    enabled = dependency.targetLocation != null
                ) {
                    dependency.targetLocation?.let { SourceLocationNavigator.open(project, it) }
                }
            )
            add(
                createAction(
                    text = "前往 source 依赖项",
                    icon = PluginIcons.Locate,
                    enabled = dependency.sourceDependencyLocation != null
                ) {
                    dependency.sourceDependencyLocation?.let {
                        SourceLocationNavigator.open(project, it)
                    }
                }
            )
            add(
                createAction(
                    text = "前往 ohos-target 依赖项",
                    icon = PluginIcons.Locate,
                    enabled = dependency.targetDependencyLocation != null
                ) {
                    dependency.targetDependencyLocation?.let {
                        SourceLocationNavigator.open(project, it)
                    }
                }
            )
        }

    private fun createAction(
        text: String,
        icon: Icon,
        enabled: Boolean,
        iconOnRight: Boolean = false,
        action: () -> Unit
    ): DumbAwareAction = object : DumbAwareAction() {
        init {
            templatePresentation.text = text
            if (iconOnRight) {
                templatePresentation.putClientProperty(ActionUtil.SECONDARY_ICON, icon)
            } else {
                templatePresentation.icon = icon
            }
        }

        override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.EDT

        override fun update(e: AnActionEvent) {
            e.presentation.isEnabled = enabled
            if (iconOnRight) {
                e.presentation.putClientProperty(ActionUtil.SECONDARY_ICON, icon)
            }
        }

        override fun actionPerformed(e: AnActionEvent) {
            action()
        }
    }
}
