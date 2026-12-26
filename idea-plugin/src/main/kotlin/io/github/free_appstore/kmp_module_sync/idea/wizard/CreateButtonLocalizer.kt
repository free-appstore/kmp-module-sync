package io.github.free_appstore.kmp_module_sync.idea.wizard

import com.intellij.openapi.util.Key
import java.awt.Component
import java.awt.Container
import java.awt.event.HierarchyEvent
import javax.swing.Action
import javax.swing.JButton
import javax.swing.JComponent
import javax.swing.RootPaneContainer
import javax.swing.SwingUtilities

/**
 * 将新建项目对话框右下角的 Create 按钮文本改为“创建”，切换离开当前生成器时恢复原文本。
 */
internal object CreateButtonLocalizer {

    private val ORIGINAL_TEXT_KEY = Key.create<String>("kmp.module.sync.createButton.originalText")
    private val ORIGINAL_ACTION_NAME_KEY =
        Key.create<String>("kmp.module.sync.createButton.originalActionName")

    fun attach(component: JComponent) {
        component.addHierarchyListener { event ->
            if ((event.changeFlags and HierarchyEvent.SHOWING_CHANGED.toLong()) != 0L) {
                if (component.isShowing) {
                    SwingUtilities.invokeLater { apply(component) }
                } else {
                    SwingUtilities.invokeLater { restore(component) }
                }
            }
        }
        SwingUtilities.invokeLater { apply(component) }
    }

    private fun apply(component: JComponent) {
        val root = rootOf(component) ?: return
        findButtons(root).forEach { button ->
            val text = button.text ?: return@forEach
            if (normalize(text) != "Create") return@forEach
            val action = button.action
            val actionName = action?.getValue(Action.NAME)?.toString()
            if (action != null && normalize(actionName.orEmpty()) == "Create") {
                button.putClientProperty(ORIGINAL_ACTION_NAME_KEY, actionName)
                action.putValue(Action.NAME, "创建")
            }
            button.putClientProperty(ORIGINAL_TEXT_KEY, text)
            button.text = "创建"
        }
    }

    private fun restore(component: JComponent) {
        val root = rootOf(component) ?: return
        findButtons(root).forEach { button ->
            val originalText = button.getClientProperty(ORIGINAL_TEXT_KEY) as? String
                ?: return@forEach
            button.putClientProperty(ORIGINAL_TEXT_KEY, null)
            button.text = originalText
            val action = button.action
            val originalActionName = button.getClientProperty(ORIGINAL_ACTION_NAME_KEY) as? String
            if (action != null && originalActionName != null) {
                button.putClientProperty(ORIGINAL_ACTION_NAME_KEY, null)
                action.putValue(Action.NAME, originalActionName)
            }
        }
    }

    private fun rootOf(component: JComponent): JComponent? {
        val window = SwingUtilities.getWindowAncestor(component) ?: return null
        return (window as? RootPaneContainer)?.rootPane
    }

    private fun findButtons(component: Component): List<JButton> {
        val result = mutableListOf<JButton>()
        collectButtons(component, result)
        return result
    }

    private fun collectButtons(component: Component, result: MutableList<JButton>) {
        if (component is JButton) {
            result.add(component)
        }
        if (component is Container) {
            for (child in component.components) {
                collectButtons(child, result)
            }
        }
    }

    private fun normalize(text: String): String =
        text.replace("&", "").trim().trimEnd('…', '.').trim()
}
