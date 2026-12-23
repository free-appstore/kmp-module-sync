package io.github.free_appstore.kmp_module_sync

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import io.github.free_appstore.kmp_module_sync.shared.App

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "kmp-module-sync",
    ) {
        LaunchedEffect(Unit) {
            window.rootPane.putClientProperty("apple.awt.fullWindowContent", true)
            window.rootPane.putClientProperty("apple.awt.transparentTitleBar", true)
            window.rootPane.putClientProperty("apple.awt.windowTitleVisible", false)
        }
        App()
    }
}
