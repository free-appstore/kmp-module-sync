package io.github.free_appstore.kmp_module_sync.idea.module

import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile
import java.nio.file.Paths

/**
 * 模块应用的 KMP Module Sync Gradle 插件类型。
 */
internal enum class SyncGradlePlugin(
    val pluginId: String
) {
    SOURCE("io.github.free-appstore.kmp-module-sync.source"),
    OHOS_TARGET("io.github.free-appstore.kmp-module-sync.ohos-target")
}

/**
 * 模块应用的 Gradle 插件信息。
 */
internal data class GradlePluginInfo(
    val id: String,
    val version: String,
    val location: SourceLocation?,
    val dependencyLocation: SourceLocation? = null
)

/**
 * 本地 project 依赖的模块信息。
 *
 * [moduleName] 为完整的模块路径（例如 `kmp-app/core`、`harmony-app/core-bridge`），
 * [directoryPath] 为该模块对应的本地目录路径。
 */
internal data class LocalModuleDependency(
    val moduleName: String,
    val directoryPath: String
)

/**
 * 应用了同步插件的模块信息。
 */
internal data class SyncModule(
    val relativePath: String,
    val directoryPath: String,
    val plugins: List<SyncGradlePlugin>,
    val dependencies: List<CatalogDependency>,
    val testDependencies: List<CatalogDependency> = emptyList(),
    val nativeMainDependencies: List<CatalogDependency> = emptyList(),
    val nativeTestDependencies: List<CatalogDependency> = emptyList(),
    val localDependencies: List<LocalModuleDependency> = emptyList(),
    val localTestDependencies: List<LocalModuleDependency> = emptyList(),
    val localNativeMainDependencies: List<LocalModuleDependency> = emptyList(),
    val localNativeTestDependencies: List<LocalModuleDependency> = emptyList(),
    val gradlePlugins: List<GradlePluginInfo> = emptyList(),
    val targetProjectPath: String? = null,
    val sourceProjectPath: String? = null,
    val harmonyAppEnabled: Boolean = false,
    val cinteropEnabled: Boolean = false,
    val hasCommonTest: Boolean = false
)

/**
 * 扫描项目中的同步模块并解析其 commonMain / commonTest / nativeMain / nativeTest 依赖。
 */
internal object SyncModuleScanner {

    private val BUILD_FILE_NAMES = setOf("build.gradle.kts", "build.gradle")
    private val EXCLUDED_DIRECTORY_NAMES = setOf(
        ".git", ".gradle", ".idea", ".kotlin", ".intellijPlatform",
        "build", "node_modules", "oh_modules", ".hvigor", ".cxx", "out", "src"
    )
    private val DEPENDENCIES_BLOCK = Regex("""\bdependencies\s*\{""")
    private val PLUGIN_ID_CALL = Regex(
        """\bid\s*(?:\(\s*)?["']([^"']+)["']\s*\)?(?:\s*version\s*["'][^"']+["'])?(\s*apply\s+false)?"""
    )
    private val PLUGIN_ALIAS_CALL = Regex(
        """\balias\s*\(\s*libs\s*\.\s*plugins\s*\.\s*([A-Za-z0-9_.]+)\s*\)(\s*\.?\s*apply\s+false)?"""
    )
    private val PLUGIN_DECLARATION_CALL = Regex(
        """\bid\s*\(\s*["']([^"']+)["']\s*\)(?:\s*\.?\s*version\s*\(?\s*["']([^"']+)["']\s*\)?)?(\s*\.?\s*apply\s+false)?"""
    )
    private val KOTLIN_PLUGIN_CALL = Regex(
        """\bkotlin\s*\(\s*["']([^"']+)["']\s*\)(?:\s*\.?\s*version\s*\(?\s*["']([^"']+)["']\s*\)?)?(\s*\.?\s*apply\s+false)?"""
    )
    private val DEPENDENCY_CALL = Regex(
        """\b(?:implementation|api|compileOnly|runtimeOnly|compileOnlyApi|export)\s*\(\s*([^)\n]+?)\s*\)"""
    )
    private val QUOTED_STRING = Regex("""["']([^"']+)["']""")
    private val PROJECT_DEPENDENCY_CALL = Regex(
        """\bproject\s*\(\s*(?:path\s*=\s*)?["']([^"']+)["']"""
    )
    private val INCLUDE_CALL = Regex("""\binclude\s*\(([^)]*)\)""")
    private val CINTEROP_CALL = Regex("""\bcinterop\s*[{(]""")
    private val CINTEROP_DOTTED_CALL = Regex(
        """\bmoduleSyncOhosTarget\s*\.\s*cinterop\s*[{(]"""
    )
    private val INCLUDE_STATEMENT = Regex("""(?m)^\s*include\s+(.+)$""")

    /**
     * 扫描当前项目，返回应用了同步插件的模块列表。
     */
    fun scan(project: Project): List<SyncModule> = ReadAction.computeBlocking<List<SyncModule>, RuntimeException> {
        val basePath = project.basePath ?: return@computeBlocking emptyList()
        val projectDirectory = LocalFileSystem.getInstance().findFileByPath(basePath)
            ?: return@computeBlocking emptyList()
        val buildFiles = mutableListOf<VirtualFile>()
        VfsUtilCore.iterateChildrenRecursively(projectDirectory, { file ->
            !file.isDirectory || file.name !in EXCLUDED_DIRECTORY_NAMES
        }, { file ->
            if (!file.isDirectory && file.name in BUILD_FILE_NAMES) {
                buildFiles.add(file)
            }
            true
        })
        val catalogCache = mutableMapOf<String, VersionCatalog>()
        val localDependencyResolverCache = mutableMapOf<String, LocalDependencyResolver>()
        buildFiles.sortedBy { it.path }
            .mapNotNull { buildFile ->
                parseModule(projectDirectory, buildFile, catalogCache, localDependencyResolverCache)
            }
    }

    private fun parseModule(
        projectDirectory: VirtualFile,
        buildFile: VirtualFile,
        catalogCache: MutableMap<String, VersionCatalog>,
        localDependencyResolverCache: MutableMap<String, LocalDependencyResolver>
    ): SyncModule? {
        val buildText = loadFileText(buildFile) ?: return null
        val pluginsBlock = findTopLevelBlock(buildText, "plugins")
        val moduleDirectory = buildFile.parent ?: return null
        val catalog = findVersionCatalog(projectDirectory, moduleDirectory)
            ?.let { catalogFile ->
                catalogCache.getOrPut(catalogFile.path) { VersionCatalog.parse(catalogFile) }
            }
            ?: VersionCatalog.EMPTY
        val plugins = detectAppliedPlugins(pluginsBlock, catalog)
        if (plugins.isEmpty()) return null
        val relativePath = VfsUtilCore.getRelativePath(moduleDirectory, projectDirectory, '/')
            ?.takeIf { it.isNotBlank() }
            ?: moduleDirectory.name
        val localDependencyResolver = getLocalDependencyResolver(
            projectDirectory,
            moduleDirectory,
            localDependencyResolverCache
        )
        val commonMainSourceSetDependencies = parseSourceSetDependencies(
            buildText,
            buildFile.path,
            "commonMain",
            catalog,
            localDependencyResolver
        )
        val commonTestSourceSetDependencies = parseSourceSetDependencies(
            buildText,
            buildFile.path,
            "commonTest",
            catalog,
            localDependencyResolver
        )
        val nativeMainSourceSetDependencies = parseSourceSetDependencies(
            buildText,
            buildFile.path,
            "nativeMain",
            catalog,
            localDependencyResolver
        )
        val nativeTestSourceSetDependencies = parseSourceSetDependencies(
            buildText,
            buildFile.path,
            "nativeTest",
            catalog,
            localDependencyResolver
        )
        val gradlePlugins = parseGradlePlugins(pluginsBlock, buildText, buildFile.path, catalog)
        val targetProjectPath = findTopLevelBlock(buildText, "moduleSyncSource")
            ?.text?.let { extractProjectPath(it, "targetProjectPath") }
        val ohosTargetBlockText = findTopLevelBlock(buildText, "moduleSyncOhosTarget")?.text
        val sourceProjectPath = ohosTargetBlockText?.let { extractProjectPath(it, "sourceProjectPath") }
        val isOhosTarget = SyncGradlePlugin.OHOS_TARGET in plugins
        val harmonyAppEnabled = isOhosTarget &&
            extractHarmonyAppEnabled(ohosTargetBlockText, buildText)
        val cinteropEnabled = isOhosTarget &&
            extractCinteropEnabled(ohosTargetBlockText, buildText)
        val hasCommonTest = moduleDirectory.findFileByRelativePath("src/commonTest")?.isDirectory == true
        val directoryPath = Paths.get(moduleDirectory.path).toAbsolutePath().normalize().toString()
        return SyncModule(
            relativePath = relativePath,
            directoryPath = directoryPath,
            plugins = plugins,
            dependencies = commonMainSourceSetDependencies.catalogDependencies,
            testDependencies = commonTestSourceSetDependencies.catalogDependencies,
            nativeMainDependencies = nativeMainSourceSetDependencies.catalogDependencies,
            nativeTestDependencies = nativeTestSourceSetDependencies.catalogDependencies,
            localDependencies = commonMainSourceSetDependencies.localDependencies,
            localTestDependencies = commonTestSourceSetDependencies.localDependencies,
            localNativeMainDependencies = nativeMainSourceSetDependencies.localDependencies,
            localNativeTestDependencies = nativeTestSourceSetDependencies.localDependencies,
            gradlePlugins = gradlePlugins,
            targetProjectPath = targetProjectPath,
            sourceProjectPath = sourceProjectPath,
            harmonyAppEnabled = harmonyAppEnabled,
            cinteropEnabled = cinteropEnabled,
            hasCommonTest = hasCommonTest
        )
    }

    /**
     * 判断 `moduleSyncOhosTarget.harmonyApp.enabled` 是否为 true。
     */
    internal fun extractHarmonyAppEnabled(
        ohosTargetBlockText: String?,
        buildText: String
    ): Boolean = extractNestedEnabled(ohosTargetBlockText, buildText, "harmonyApp")

    /**
     * 判断是否调用了 `moduleSyncOhosTarget.cinterop {}`。
     *
     * 支持 `moduleSyncOhosTarget { cinterop { ... } }` 以及
     * `moduleSyncOhosTarget.cinterop { ... }` 两种写法。
     */
    internal fun extractCinteropEnabled(
        ohosTargetBlockText: String?,
        buildText: String
    ): Boolean {
        val blockText = ohosTargetBlockText.orEmpty()
        return CINTEROP_CALL.containsMatchIn(blockText) ||
            CINTEROP_DOTTED_CALL.containsMatchIn(buildText)
    }

    /**
     * 判断 `moduleSyncOhosTarget.<featureName>.enabled` 是否为 true。
     *
     * 支持以下写法：
     * - `moduleSyncOhosTarget { harmonyApp { enabled = true } }`
     * - `moduleSyncOhosTarget { harmonyApp { enabled.set(true) } }`
     * - `moduleSyncOhosTarget { harmonyApp.enabled = true }`
     * - `moduleSyncOhosTarget.harmonyApp.enabled = true`
     */
    private fun extractNestedEnabled(
        ohosTargetBlockText: String?,
        buildText: String,
        featureName: String
    ): Boolean {
        val blockText = ohosTargetBlockText.orEmpty()
        findTopLevelBlock(blockText, featureName)?.let { featureBlock ->
            extractBooleanProperty(featureBlock.text, "enabled")?.let { return it }
        }
        extractBooleanProperty(blockText, "$featureName.enabled")?.let { return it }
        findBlock(blockText, Regex("""\b${Regex.escape(featureName)}\s*\{"""))
            ?.let { featureBlock ->
                extractBooleanProperty(featureBlock, "enabled")?.let { return it }
            }
        extractBooleanProperty(buildText, "moduleSyncOhosTarget.$featureName.enabled")
            ?.let { return it }
        findBlock(
            buildText,
            Regex("""\bmoduleSyncOhosTarget\s*\.\s*${Regex.escape(featureName)}\s*\{""")
        )?.let { featureBlock -> extractBooleanProperty(featureBlock, "enabled") }
            ?.let { return it }
        return false
    }

    private fun extractBooleanProperty(text: String, propertyName: String): Boolean? {
        val pattern = Regex(
            """\b${Regex.escape(propertyName)}\s*(?:=\s*|\.set\s*\(\s*)(true|false)\b"""
        )
        return pattern.find(text)?.groupValues?.get(1)?.toBooleanStrictOrNull()
    }

    private fun findBlock(text: String, headerRegex: Regex): String? {
        val match = headerRegex.find(text) ?: return null
        val openBraceIndex = match.range.last
        val closeBraceIndex = findMatchingBrace(text, openBraceIndex) ?: return null
        return text.substring(openBraceIndex + 1, closeBraceIndex)
    }

    private fun extractProjectPath(blockText: String, propertyName: String): String? {
        val pattern = Regex(
            """\b${Regex.escape(propertyName)}\s*(?:=\s*|\.set\s*\(\s*)?(?:file\s*\(\s*)?["']([^"']+)["']"""
        )
        return pattern.find(blockText)?.groupValues?.get(1)
    }

    private fun detectAppliedPlugins(
        pluginsBlock: TextBlock?,
        catalog: VersionCatalog
    ): List<SyncGradlePlugin> {
        val blockText = pluginsBlock?.text ?: return emptyList()
        return detectAppliedSyncPlugins(blockText, catalog)
    }

    internal fun detectAppliedSyncPlugins(
        pluginsBlockText: String,
        catalog: VersionCatalog
    ): List<SyncGradlePlugin> {
        val appliedPluginIds = mutableSetOf<String>()
        PLUGIN_ID_CALL.findAll(pluginsBlockText)
            .filter { it.groupValues[2].isBlank() }
            .mapTo(appliedPluginIds) { it.groupValues[1] }
        PLUGIN_ALIAS_CALL.findAll(pluginsBlockText)
            .filter { it.groupValues[2].isBlank() }
            .forEach { match ->
                catalog.resolvePlugin(match.groupValues[1])?.id?.let { appliedPluginIds.add(it) }
            }
        return SyncGradlePlugin.entries.filter { it.pluginId in appliedPluginIds }
    }

    private fun parseGradlePlugins(
        pluginsBlock: TextBlock?,
        buildText: String,
        buildFilePath: String,
        catalog: VersionCatalog
    ): List<GradlePluginInfo> {
        val block = pluginsBlock ?: return emptyList()
        val declarations = mutableListOf<PluginDeclaration>()
        PLUGIN_ALIAS_CALL.findAll(block.text).forEach { match ->
            declarations.add(
                PluginDeclaration(
                    startOffset = match.range.first,
                    value = match.groupValues[1],
                    version = null,
                    isAlias = true,
                    applyFalse = match.groupValues[2].isNotBlank()
                )
            )
        }
        PLUGIN_DECLARATION_CALL.findAll(block.text).forEach { match ->
            declarations.add(
                PluginDeclaration(
                    startOffset = match.range.first,
                    value = match.groupValues[1],
                    version = match.groupValues[2].takeIf { it.isNotBlank() },
                    isAlias = false,
                    applyFalse = match.groupValues[3].isNotBlank()
                )
            )
        }
        KOTLIN_PLUGIN_CALL.findAll(block.text).forEach { match ->
            val pluginName = match.groupValues[1]
            val id = if (pluginName.startsWith("org.jetbrains.kotlin.")) {
                pluginName
            } else {
                "org.jetbrains.kotlin.$pluginName"
            }
            declarations.add(
                PluginDeclaration(
                    startOffset = match.range.first,
                    value = id,
                    version = match.groupValues[2].takeIf { it.isNotBlank() },
                    isAlias = false,
                    applyFalse = match.groupValues[3].isNotBlank()
                )
            )
        }
        return declarations
            .sortedBy { it.startOffset }
            .mapNotNull { declaration ->
                if (declaration.applyFalse) return@mapNotNull null
                val buildLocation = SourceLocation(
                    buildFilePath,
                    lineNumberAt(buildText, block.startOffset + declaration.startOffset)
                )
                if (declaration.isAlias) {
                    val plugin = catalog.resolvePlugin(declaration.value) ?: return@mapNotNull null
                    GradlePluginInfo(
                        id = plugin.id,
                        version = plugin.version,
                        location = plugin.location ?: buildLocation,
                        dependencyLocation = plugin.dependencyLocation ?: buildLocation
                    )
                } else {
                    GradlePluginInfo(
                        id = declaration.value,
                        version = declaration.version.orEmpty(),
                        location = buildLocation,
                        dependencyLocation = buildLocation
                    )
                }
            }
            .distinctBy { it.id }
    }

    private fun findTopLevelBlock(buildText: String, blockName: String): TextBlock? {
        var index = 0
        var quote: Char? = null
        var depth = 0
        var identifierStart = -1
        while (index < buildText.length) {
            val char = buildText[index]
            if (quote != null) {
                if (char == '\\') {
                    index += 2
                    continue
                }
                if (char == quote) quote = null
                index++
                continue
            }
            when {
                char == '\'' || char == '"' -> {
                    quote = char
                    identifierStart = -1
                }

                char == '/' && index + 1 < buildText.length && buildText[index + 1] == '/' -> {
                    val lineEnd = buildText.indexOf('\n', index)
                    if (lineEnd < 0) break
                    index = lineEnd
                    identifierStart = -1
                }

                char == '/' && index + 1 < buildText.length && buildText[index + 1] == '*' -> {
                    val commentEnd = buildText.indexOf("*/", index + 2)
                    if (commentEnd < 0) break
                    index = commentEnd + 1
                    identifierStart = -1
                }

                char.isLetter() || char == '_' -> {
                    if (identifierStart < 0) identifierStart = index
                }

                else -> {
                    if (identifierStart >= 0) {
                        val identifier = buildText.substring(identifierStart, index)
                        identifierStart = -1
                        if (depth == 0 && identifier == blockName) {
                            var nextIndex = index
                            while (nextIndex < buildText.length && buildText[nextIndex].isWhitespace()) {
                                nextIndex++
                            }
                            if (nextIndex < buildText.length && buildText[nextIndex] == '{') {
                                val closeBraceIndex = findMatchingBrace(buildText, nextIndex)
                                    ?: return null
                                return TextBlock(
                                    text = buildText.substring(nextIndex + 1, closeBraceIndex),
                                    startOffset = nextIndex + 1
                                )
                            }
                        }
                    }
                    when (char) {
                        '{' -> depth++
                        '}' -> if (depth > 0) depth--
                    }
                }
            }
            index++
        }
        return null
    }

    private fun findVersionCatalog(projectDirectory: VirtualFile, moduleDirectory: VirtualFile): VirtualFile? {
        var directory: VirtualFile? = moduleDirectory
        while (directory != null) {
            val catalogFile = directory.findFileByRelativePath("gradle/libs.versions.toml")
            if (catalogFile != null && !catalogFile.isDirectory) return catalogFile
            if (directory == projectDirectory) break
            directory = directory.parent
        }
        return null
    }

    private fun parseSourceSetDependencies(
        buildText: String,
        buildFilePath: String,
        sourceSetName: String,
        catalog: VersionCatalog,
        localDependencyResolver: LocalDependencyResolver?
    ): SourceSetDependencies {
        val catalogDependencies = mutableListOf<CatalogDependency>()
        val localDependencies = mutableListOf<LocalModuleDependency>()
        extractSourceSetDependencyBlocks(buildText, sourceSetName).forEach { block ->
            DEPENDENCY_CALL.findAll(block.text).forEach { match ->
                val argument = match.groupValues[1]
                val localDependency = resolveLocalDependencyArgument(argument, localDependencyResolver)
                if (localDependency != null) {
                    localDependencies.add(localDependency)
                } else {
                    val line = lineNumberAt(buildText, block.startOffset + match.range.first)
                    val buildLocation = SourceLocation(buildFilePath, line)
                    catalogDependencies.addAll(
                        resolveDependencyArgument(argument, catalog, buildLocation)
                    )
                }
            }
        }
        return SourceSetDependencies(catalogDependencies, localDependencies)
    }

    private fun resolveLocalDependencyArgument(
        argument: String,
        resolver: LocalDependencyResolver?
    ): LocalModuleDependency? {
        if (resolver == null) return null
        val expression = argument.trim().removeSuffix(".get()").trim()
        PROJECT_DEPENDENCY_CALL.find(expression)?.let { match ->
            return resolver.resolveProjectPath(match.groupValues[1])
        }
        if (expression.startsWith("projects.")) {
            return resolver.resolveAccessor(expression.removePrefix("projects."))
        }
        return null
    }

    private fun getLocalDependencyResolver(
        projectDirectory: VirtualFile,
        moduleDirectory: VirtualFile,
        cache: MutableMap<String, LocalDependencyResolver>
    ): LocalDependencyResolver {
        val buildRoot = findGradleBuildRoot(moduleDirectory, projectDirectory)
        return cache.getOrPut(buildRoot.path) {
            val settingsFile = buildRoot.findChild("settings.gradle.kts")?.takeIf { !it.isDirectory }
                ?: buildRoot.findChild("settings.gradle")?.takeIf { !it.isDirectory }
            val projectPaths = settingsFile
                ?.let { loadFileText(it) }
                ?.let { parseIncludedProjectPaths(it) }
                .orEmpty()
            LocalDependencyResolver(
                workspaceRootPath = projectDirectory.path,
                buildRootPath = buildRoot.path,
                projectPathByAccessor = projectPaths.associateBy {
                    projectPathToAccessorSegments(it)
                }
            )
        }
    }

    private fun findGradleBuildRoot(moduleDirectory: VirtualFile, projectDirectory: VirtualFile): VirtualFile {
        var current: VirtualFile? = moduleDirectory
        while (current != null) {
            if (current.findChild("settings.gradle.kts")?.isDirectory == false ||
                current.findChild("settings.gradle")?.isDirectory == false
            ) {
                return current
            }
            if (current == projectDirectory) break
            current = current.parent
        }
        return projectDirectory
    }

    private fun parseIncludedProjectPaths(settingsText: String): List<String> {
        val result = mutableListOf<String>()
        INCLUDE_CALL.findAll(settingsText).forEach { match ->
            QUOTED_STRING.findAll(match.groupValues[1]).forEach { stringMatch ->
                result.add(stringMatch.groupValues[1])
            }
        }
        INCLUDE_STATEMENT.findAll(settingsText).forEach { match ->
            QUOTED_STRING.findAll(match.groupValues[1]).forEach { stringMatch ->
                result.add(stringMatch.groupValues[1])
            }
        }
        return result.distinct()
    }

    private fun projectPathToAccessorSegments(projectPath: String): List<String> =
        projectPath.split(':')
            .filter { it.isNotBlank() }
            .map { segment ->
                val parts = segment.split('-', '_')
                parts.first() + parts.drop(1).joinToString("") { part ->
                    part.replaceFirstChar { char -> char.uppercaseChar() }
                }
            }

    private fun accessorSegmentsToProjectPath(segments: List<String>): String =
        ":" + segments.joinToString(":") { segment ->
            buildString {
                segment.forEachIndexed { index, char ->
                    if (char.isUpperCase() && index > 0) append('-')
                    append(char.lowercaseChar())
                }
            }
        }

    private fun extractSourceSetDependencyBlocks(
        buildText: String,
        sourceSetName: String
    ): List<TextBlock> {
        val dependenciesBlockRegex = Regex(
            """\b${Regex.escape(sourceSetName)}\s*\.\s*dependencies\s*\{"""
        )
        val sourceSetBlockRegex = Regex("""\b${Regex.escape(sourceSetName)}\s*\{""")
        val blocks = mutableListOf<TextBlock>()
        for (match in dependenciesBlockRegex.findAll(buildText)) {
            val openBraceIndex = match.range.last
            val closeBraceIndex = findMatchingBrace(buildText, openBraceIndex) ?: continue
            blocks.add(
                TextBlock(
                    text = buildText.substring(openBraceIndex + 1, closeBraceIndex),
                    startOffset = openBraceIndex + 1
                )
            )
        }
        for (match in sourceSetBlockRegex.findAll(buildText)) {
            val openBraceIndex = match.range.last
            val closeBraceIndex = findMatchingBrace(buildText, openBraceIndex) ?: continue
            val sourceSetBlock = buildText.substring(openBraceIndex + 1, closeBraceIndex)
            val sourceSetStart = openBraceIndex + 1
            for (dependencyMatch in DEPENDENCIES_BLOCK.findAll(sourceSetBlock)) {
                val dependencyOpenBraceIndex = dependencyMatch.range.last
                val dependencyCloseBraceIndex = findMatchingBrace(sourceSetBlock, dependencyOpenBraceIndex)
                    ?: continue
                blocks.add(
                    TextBlock(
                        text = sourceSetBlock.substring(
                            dependencyOpenBraceIndex + 1,
                            dependencyCloseBraceIndex
                        ),
                        startOffset = sourceSetStart + dependencyOpenBraceIndex + 1
                    )
                )
            }
        }
        return blocks
    }

    private fun resolveDependencyArgument(
        argument: String,
        catalog: VersionCatalog,
        buildLocation: SourceLocation
    ): List<CatalogDependency> {
        val expression = argument.trim().removeSuffix(".get()").trim()
        return when {
            expression.startsWith("libs.bundles.") -> {
                catalog.resolveBundle(expression.removePrefix("libs.bundles."))
                    .map { it.withFallbackLocation(buildLocation) }
            }

            expression.startsWith("libs.") -> {
                listOfNotNull(
                    catalog.resolveLibrary(expression.removePrefix("libs."))
                        ?.withFallbackLocation(buildLocation)
                )
            }

            else -> {
                val coordinate = QUOTED_STRING.find(expression)?.groupValues?.get(1)
                listOfNotNull(coordinate?.let {
                    parseCoordinate(it)?.copy(
                        location = buildLocation,
                        dependencyLocation = buildLocation
                    )
                })
            }
        }
    }

    private fun CatalogDependency.withFallbackLocation(fallback: SourceLocation): CatalogDependency =
        copy(
            location = location ?: fallback,
            dependencyLocation = dependencyLocation ?: fallback
        )

    private fun lineNumberAt(text: String, offset: Int): Int {
        var line = 1
        val safeOffset = offset.coerceIn(0, text.length)
        for (index in 0 until safeOffset) {
            if (text[index] == '\n') line++
        }
        return line
    }

    private data class SourceSetDependencies(
        val catalogDependencies: List<CatalogDependency>,
        val localDependencies: List<LocalModuleDependency>
    )

    private data class LocalDependencyResolver(
        val workspaceRootPath: String,
        val buildRootPath: String,
        val projectPathByAccessor: Map<List<String>, String>
    ) {

        fun resolveProjectPath(projectPath: String): LocalModuleDependency {
            val normalizedProjectPath = if (projectPath.startsWith(":")) projectPath else ":$projectPath"
            val relativeSegments = normalizedProjectPath
                .removePrefix(":")
                .split(':')
                .filter { it.isNotBlank() }
            val directory = Paths.get(
                buildRootPath,
                *relativeSegments.toTypedArray()
            ).toAbsolutePath().normalize()
            val workspaceRelativePath = runCatching {
                Paths.get(workspaceRootPath).toAbsolutePath().normalize()
                    .relativize(directory)
                    .toString()
                    .replace('\\', '/')
            }.getOrNull()
            val moduleName = workspaceRelativePath
                ?.takeIf { it.isNotBlank() }
                ?: relativeSegments.joinToString("/")
            return LocalModuleDependency(
                moduleName = moduleName,
                directoryPath = directory.toString()
            )
        }

        fun resolveAccessor(accessor: String): LocalModuleDependency {
            val segments = accessor.split('.').filter { it.isNotBlank() }
            val projectPath = projectPathByAccessor[segments]
                ?: accessorSegmentsToProjectPath(segments)
            return resolveProjectPath(projectPath)
        }
    }

    private data class TextBlock(
        val text: String,
        val startOffset: Int
    )

    private data class PluginDeclaration(
        val startOffset: Int,
        val value: String,
        val version: String?,
        val isAlias: Boolean,
        val applyFalse: Boolean
    )

    private fun findMatchingBrace(text: String, openBraceIndex: Int): Int? {
        var depth = 0
        var index = openBraceIndex
        var quote: Char? = null
        while (index < text.length) {
            val char = text[index]
            if (quote != null) {
                if (char == '\\') {
                    index += 2
                    continue
                }
                if (char == quote) quote = null
            } else {
                when (char) {
                    '\'', '"' -> quote = char
                    '/' if index + 1 < text.length && text[index + 1] == '/' -> {
                        val lineEnd = text.indexOf('\n', index)
                        if (lineEnd < 0) return null
                        index = lineEnd
                    }

                    '/' if index + 1 < text.length && text[index + 1] == '*' -> {
                        val commentEnd = text.indexOf("*/", index + 2)
                        if (commentEnd < 0) return null
                        index = commentEnd + 1
                    }

                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) return index
                    }
                }
            }
            index++
        }
        return null
    }
}
