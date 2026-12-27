package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import io.github.free_appstore.kmp_module_sync.idea.module.DependencyGroup
import io.github.free_appstore.kmp_module_sync.idea.module.DependencyVersionPair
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
 * [syncStatus] 为 commonMain 的同步状态，[testSyncStatus] 为 commonTest 的同步状态。
 */
internal data class PairTreeNode(
    val pair: SyncModulePair,
    val syncStatus: ModuleSyncStatus = ModuleSyncStatus.UNSYNCED,
    val testSyncStatus: ModuleSyncStatus = ModuleSyncStatus.UNSYNCED
) : ModuleTreeNode {

    override val key: String = "pair:${pair.source?.directoryPath.orEmpty()}->${pair.target?.directoryPath.orEmpty()}"
}

/**
 * 依赖作用域标题节点，例如 commonMain、commonTest。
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
