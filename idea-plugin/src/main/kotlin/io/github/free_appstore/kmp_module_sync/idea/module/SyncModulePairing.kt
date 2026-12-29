package io.github.free_appstore.kmp_module_sync.idea.module

import java.nio.file.Paths

/**
 * 单个依赖在 source 与 ohos-target 两侧的版本对比信息。
 */
internal data class DependencyVersionPair(
    val group: String,
    val name: String,
    val sourceVersion: String?,
    val targetVersion: String?,
    val sourceLocation: SourceLocation?,
    val targetLocation: SourceLocation?,
    val sourceDependencyLocation: SourceLocation? = null,
    val targetDependencyLocation: SourceLocation? = null,
    val isPlugin: Boolean = false
)

/**
 * 按 group 聚合后的依赖列表。
 */
internal data class DependencyGroup(
    val group: String,
    val dependencies: List<DependencyVersionPair>,
    val isPluginGroup: Boolean = false
)

/**
 * source 模块与 ohos-target 模块的配对结果及依赖对比。
 */
internal data class SyncModulePair(
    val source: SyncModule?,
    val target: SyncModule?,
    val dependencyGroups: List<DependencyGroup>,
    val testDependencyGroups: List<DependencyGroup>,
    val pluginGroup: DependencyGroup?,
    val nativeMainDependencyGroups: List<DependencyGroup> = emptyList(),
    val nativeTestDependencyGroups: List<DependencyGroup> = emptyList()
) {

    /**
     * 是否在 ohos-target 模块中开启了 `moduleSyncOhosTarget.harmonyApp.enabled`，
     * 只有开启后才能发布到 HarmonyApp。
     */
    val isHarmonyAppEnabled: Boolean
        get() = target
            ?.takeIf { SyncGradlePlugin.OHOS_TARGET in it.plugins }
            ?.harmonyAppEnabled == true

    /**
     * 是否在 ohos-target 模块中调用了 `moduleSyncOhosTarget.cinterop {}`。
     */
    val isCinteropEnabled: Boolean
        get() = target
            ?.takeIf { SyncGradlePlugin.OHOS_TARGET in it.plugins }
            ?.cinteropEnabled == true

    /**
     * source 模块是否包含 commonTest 测试源集。
     */
    val hasCommonTest: Boolean
        get() = source?.hasCommonTest == true
}

/**
 * 根据 source 的 targetProjectPath 与 ohos-target 的 sourceProjectPath 将模块两两绑定。
 */
internal object SyncModulePairing {

    /**
     * 配对扫描到的模块，并合并两侧 commonMain / commonTest / nativeMain / nativeTest 依赖的 group、name 与版本信息。
     */
    fun pair(modules: List<SyncModule>): List<SyncModulePair> {
        val sourceModules = modules.filter { SyncGradlePlugin.SOURCE in it.plugins }
        val targetModules = modules.filter { SyncGradlePlugin.OHOS_TARGET in it.plugins }
        val sourcesByPath = sourceModules.associateBy { it.directoryPath }
        val targetsByPath = targetModules.associateBy { it.directoryPath }

        val targetBySourcePath = LinkedHashMap<String, SyncModule>()
        val pairedTargetPaths = mutableSetOf<String>()

        sourceModules.forEach { source ->
            val configuredPath = source.targetProjectPath ?: return@forEach
            val target = targetsByPath[resolvePath(source.directoryPath, configuredPath)]
                ?: return@forEach
            if (pairedTargetPaths.add(target.directoryPath)) {
                targetBySourcePath[source.directoryPath] = target
            }
        }

        targetModules.forEach { target ->
            if (target.directoryPath in pairedTargetPaths) return@forEach
            val configuredPath = target.sourceProjectPath ?: return@forEach
            val source = sourcesByPath[resolvePath(target.directoryPath, configuredPath)]
                ?: return@forEach
            if (source.directoryPath !in targetBySourcePath && pairedTargetPaths.add(target.directoryPath)) {
                targetBySourcePath[source.directoryPath] = target
            }
        }

        val pairs = mutableListOf<SyncModulePair>()
        sourceModules.forEach { source ->
            pairs.add(createPair(source, targetBySourcePath[source.directoryPath]))
        }
        targetModules.forEach { target ->
            if (target.directoryPath !in pairedTargetPaths) {
                pairs.add(createPair(null, target))
            }
        }
        return pairs
    }

    private fun createPair(source: SyncModule?, target: SyncModule?): SyncModulePair {
        val dependencyGroups = createDependencyGroups(
            sourceDependencies = source?.dependencies.orEmpty(),
            targetDependencies = target?.dependencies.orEmpty()
        )
        val testDependencyGroups = createDependencyGroups(
            sourceDependencies = source?.testDependencies.orEmpty(),
            targetDependencies = target?.testDependencies.orEmpty()
        )
        val nativeMainDependencyGroups = createDependencyGroups(
            sourceDependencies = source?.nativeMainDependencies.orEmpty(),
            targetDependencies = target?.nativeMainDependencies.orEmpty()
        )
        val nativeTestDependencyGroups = createDependencyGroups(
            sourceDependencies = source?.nativeTestDependencies.orEmpty(),
            targetDependencies = target?.nativeTestDependencies.orEmpty()
        )
        val pluginGroup = createPluginGroup(source, target)
        return SyncModulePair(
            source = source,
            target = target,
            dependencyGroups = dependencyGroups,
            testDependencyGroups = testDependencyGroups,
            pluginGroup = pluginGroup,
            nativeMainDependencyGroups = nativeMainDependencyGroups,
            nativeTestDependencyGroups = nativeTestDependencyGroups
        )
    }

    private fun createDependencyGroups(
        sourceDependencies: List<CatalogDependency>,
        targetDependencies: List<CatalogDependency>
    ): List<DependencyGroup> {
        val sourceByKey = sourceDependencies.associateBy { it.group to it.name }
        val targetByKey = targetDependencies.associateBy { it.group to it.name }
        val keys = (sourceByKey.keys + targetByKey.keys)
            .distinct()
            .sortedWith(compareBy({ it.first }, { it.second }))
        return keys
            .groupBy({ it.first }, { it.second })
            .map { [group, names] ->
                DependencyGroup(
                    group = group,
                    dependencies = names.map { name ->
                        val sourceDependency = sourceByKey[group to name]
                        val targetDependency = targetByKey[group to name]
                        DependencyVersionPair(
                            group = group,
                            name = name,
                            sourceVersion = sourceDependency?.version?.takeIf { it.isNotBlank() },
                            targetVersion = targetDependency?.version?.takeIf { it.isNotBlank() },
                            sourceLocation = sourceDependency?.location,
                            targetLocation = targetDependency?.location,
                            sourceDependencyLocation = sourceDependency?.dependencyLocation,
                            targetDependencyLocation = targetDependency?.dependencyLocation
                        )
                    }
                )
            }
    }

    private fun createPluginGroup(source: SyncModule?, target: SyncModule?): DependencyGroup? {
        val sourcePlugins = source?.gradlePlugins.orEmpty().associateBy { it.id }
        val targetPlugins = target?.gradlePlugins.orEmpty().associateBy { it.id }
        val ids = (sourcePlugins.keys + targetPlugins.keys).distinct().sorted()
        if (ids.isEmpty()) return null
        val dependencies = ids.map { id ->
            val sourcePlugin = sourcePlugins[id]
            val targetPlugin = targetPlugins[id]
            DependencyVersionPair(
                group = PLUGIN_GROUP_NAME,
                name = id,
                sourceVersion = sourcePlugin?.pluginVersionDisplay(),
                targetVersion = targetPlugin?.pluginVersionDisplay(),
                sourceLocation = sourcePlugin?.location,
                targetLocation = targetPlugin?.location,
                sourceDependencyLocation = sourcePlugin?.dependencyLocation,
                targetDependencyLocation = targetPlugin?.dependencyLocation,
                isPlugin = true
            )
        }
        return DependencyGroup(PLUGIN_GROUP_NAME, dependencies, isPluginGroup = true)
    }

    private fun GradlePluginInfo.pluginVersionDisplay(): String =
        version.takeIf { it.isNotBlank() } ?: LOCAL_PLUGIN_VERSION

    private const val PLUGIN_GROUP_NAME = "Gradle Plugin"
    private const val LOCAL_PLUGIN_VERSION = "本地"

    private fun resolvePath(moduleDirectoryPath: String, configuredPath: String): String {
        val path = Paths.get(configuredPath)
        val resolved = if (path.isAbsolute) path else Paths.get(moduleDirectoryPath).resolve(path)
        return resolved.normalize().toString()
    }
}
