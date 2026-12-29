package io.github.free_appstore.kmp_module_sync.idea.toolwindow;

import com.intellij.openapi.project.DumbAware;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import org.jetbrains.annotations.NotNull;

/**
 * KMP Module Sync 工具窗口工厂。
 *
 * 使用 Java 实现以避免 Kotlin 编译器为 ToolWindowFactory 默认方法生成桥接方法。
 */
public final class SyncToolWindowFactory implements ToolWindowFactory, DumbAware {

    @Override
    public void createToolWindowContent(@NotNull Project project, @NotNull ToolWindow toolWindow) {
        new SyncToolWindowContent().createContent(project, toolWindow);
    }
}
