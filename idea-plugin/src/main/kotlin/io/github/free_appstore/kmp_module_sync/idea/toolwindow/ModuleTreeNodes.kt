package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import io.github.free_appstore.kmp_module_sync.idea.module.DependencyGroup
import io.github.free_appstore.kmp_module_sync.idea.module.DependencyVersionPair
import io.github.free_appstore.kmp_module_sync.idea.module.LocalModuleDependency
import io.github.free_appstore.kmp_module_sync.idea.module.SyncModulePair

/**
 * 模块树节点数据，提供用于刷新前后保持展开状态的稳定 key。
 */
internal sealed interface ModuleTreeNode {
    val key: String
}

/**
 * source / ohos-target 配对节点。
 *
 * [syncStatus] 为 Main 源集（commonMain、nativeMain）的同步状态，
 * [testSyncStatus] 为 Test 源集（commonTest、nativeTest）的同步状态。
 */
internal data class PairTreeNode(
    val pair: SyncModulePair,
    val syncStatus: ModuleSyncStatus = ModuleSyncStatus.UNSYNCED,
    val testSyncStatus: ModuleSyncStatus = ModuleSyncStatus.UNSYNCED
) : ModuleTreeNode {

    override val key: String = "pair:${pair.source?.directoryPath.orEmpty()}->${pair.target?.directoryPath.orEmpty()}"
}

/**
 * 依赖作用域标题节点，例如 commonMain、commonTest、nativeMain、nativeTest。
 */
internal data class DependencyScopeTreeNode(
    val pairKey: String,
    val scope: String,
    val count: Int
) : ModuleTreeNode {

    override val key: String = "$pairKey:scope:$scope"
}

/**
 * 依赖 group 节点。
 */
internal data class DependencyGroupTreeNode(
    val pairKey: String,
    val group: DependencyGroup
) : ModuleTreeNode {

    override val key: String = "$pairKey:group:${group.group}"
}

/**
 * 本地 project 依赖节点，表示某个源集下 source 或 ohos-target 一侧的本地模块。
 */
internal data class LocalModuleTreeNode(
    val pairKey: String,
    val scope: String,
    val side: String,
    val module: LocalModuleDependency
) : ModuleTreeNode {

    override val key: String = buildString {
        append(pairKey).append(":local:").append(scope).append(':').append(side).append(':')
        append(module.moduleName).append(':').append(module.directoryPath)
    }
}

/**
 * 依赖 name 节点，包含 source 与 ohos-target 两侧版本号。
 */
internal data class DependencyVersionTreeNode(
    val dependency: DependencyVersionPair,
    val showGroup: Boolean = false
) : ModuleTreeNode {

    override val key: String = buildString {
        if (showGroup) {
            append(dependency.group).append(':')
        }
        append(dependency.name)
            .append(':')
            .append(dependency.sourceVersion.orEmpty())
            .append(':')
            .append(dependency.targetVersion.orEmpty())
    }
}
