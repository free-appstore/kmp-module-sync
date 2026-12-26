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
    }

    /**
     * 工具窗口依赖项分组显示设置变化监听器。
     */
    fun interface GroupDependenciesListener {
        fun groupDependenciesChanged(enabled: Boolean)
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

    override fun getState(): State = state

    override fun loadState(state: State) {
        this.state = state
    }

    companion object {
        const val DEFAULT_PROJECT_LOCATION = "~/IdeaProjects"

        val GROUP_DEPENDENCIES_CHANGED: Topic<GroupDependenciesListener> = Topic.create(
            "KMP Module Sync group dependencies changed",
            GroupDependenciesListener::class.java
        )

        fun getInstance(): KmpModuleSyncSettings =
            ApplicationManager.getApplication().getService(KmpModuleSyncSettings::class.java)
    }
}
