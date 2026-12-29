package io.github.free_appstore.kmp_module_sync.idea.settings

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.util.messages.Topic

/**
 * KMP Module Sync 的持久化设置。
 */
@State(
    name = "KmpModuleSyncSettings",
    storages = [Storage("kmpModuleSync.xml")]
)
class KmpModuleSyncSettings : PersistentStateComponent<KmpModuleSyncSettings.State> {

    class State {
        var projectLocation: String = DEFAULT_PROJECT_LOCATION
        var groupDependencies: Boolean = true
        var hideEmptyGroups: Boolean = DEFAULT_HIDE_EMPTY_GROUPS
        var openRunWindowOnStart: Boolean = DEFAULT_OPEN_RUN_WINDOW_ON_START
        var defaultTemplateSource: String = DEFAULT_TEMPLATE_SOURCE
        var defaultDependencySource: String = DEFAULT_DEPENDENCY_SOURCE
        var defaultCreateGitRepository: Boolean = true
        var defaultIncludeTests: Boolean = false
    }

    /**
     * 工具窗口依赖项分组显示设置变化监听器。
     */
    fun interface GroupDependenciesListener {
        fun groupDependenciesChanged(enabled: Boolean)
    }

    /**
     * 工具窗口隐藏空分组设置变化监听器。
     */
    fun interface HideEmptyGroupsListener {
        fun hideEmptyGroupsChanged(enabled: Boolean)
    }

    private var state = State()

    var projectLocation: String
        get() = state.projectLocation.trim().ifEmpty { DEFAULT_PROJECT_LOCATION }
        set(value) {
            state.projectLocation = value.trim().ifEmpty { DEFAULT_PROJECT_LOCATION }
        }

    var groupDependencies: Boolean
        get() = state.groupDependencies
        set(value) {
            if (state.groupDependencies == value) return
            state.groupDependencies = value
            ApplicationManager.getApplication()?.messageBus
                ?.syncPublisher(GROUP_DEPENDENCIES_CHANGED)
                ?.groupDependenciesChanged(value)
        }

    var hideEmptyGroups: Boolean
        get() = state.hideEmptyGroups
        set(value) {
            if (state.hideEmptyGroups == value) return
            state.hideEmptyGroups = value
            ApplicationManager.getApplication()?.messageBus
                ?.syncPublisher(HIDE_EMPTY_GROUPS_CHANGED)
                ?.hideEmptyGroupsChanged(value)
        }

    var openRunWindowOnStart: Boolean
        get() = state.openRunWindowOnStart
        set(value) {
            state.openRunWindowOnStart = value
        }

    var defaultTemplateSource: String
        get() = state.defaultTemplateSource.takeIf { it in VALID_TEMPLATE_SOURCES }
            ?: DEFAULT_TEMPLATE_SOURCE
        set(value) {
            state.defaultTemplateSource = value.takeIf { it in VALID_TEMPLATE_SOURCES }
                ?: DEFAULT_TEMPLATE_SOURCE
        }

    var defaultDependencySource: String
        get() = state.defaultDependencySource.takeIf { it in VALID_DEPENDENCY_SOURCES }
            ?: DEFAULT_DEPENDENCY_SOURCE
        set(value) {
            state.defaultDependencySource = value.takeIf { it in VALID_DEPENDENCY_SOURCES }
                ?: DEFAULT_DEPENDENCY_SOURCE
        }

    var defaultCreateGitRepository: Boolean
        get() = state.defaultCreateGitRepository
        set(value) {
            state.defaultCreateGitRepository = value
        }

    var defaultIncludeTests: Boolean
        get() = state.defaultIncludeTests
        set(value) {
            state.defaultIncludeTests = value
        }

    override fun getState(): State = state

    override fun loadState(state: State) {
        this.state = state
    }

    companion object {
        const val DEFAULT_PROJECT_LOCATION = "~/IdeaProjects"
        const val DEFAULT_HIDE_EMPTY_GROUPS = false
        const val DEFAULT_OPEN_RUN_WINDOW_ON_START = false
        const val DEFAULT_TEMPLATE_SOURCE = "Github"
        const val DEFAULT_DEPENDENCY_SOURCE = "默认"
        private val VALID_TEMPLATE_SOURCES =
            setOf("Github", "Github 测试版", "GitCode", "GitCode 测试版")
        private val VALID_DEPENDENCY_SOURCES = setOf("默认", "阿里云", "腾讯云")

        val GROUP_DEPENDENCIES_CHANGED: Topic<GroupDependenciesListener> = Topic.create(
            "KMP Module Sync group dependencies changed",
            GroupDependenciesListener::class.java
        )

        val HIDE_EMPTY_GROUPS_CHANGED: Topic<HideEmptyGroupsListener> = Topic.create(
            "KMP Module Sync hide empty groups changed",
            HideEmptyGroupsListener::class.java
        )

        fun getInstance(): KmpModuleSyncSettings =
            ApplicationManager.getApplication().getService(KmpModuleSyncSettings::class.java)
    }
}
