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
 * 应用了同步插件的模块信息。
 */
internal data class SyncModule(
    val relativePath: String,
    val directoryPath: String,
    val plugins: List<SyncGradlePlugin>,
    val dependencies: List<CatalogDependency>,
    val testDependencies: List<CatalogDependency> = emptyList(),
    val gradlePlugins: List<GradlePluginInfo> = emptyList(),
    val targetProjectPath: String? = null,
    val sourceProjectPath: String? = null,
    val harmonyAppEnabled: Boolean = false,
    val cinteropEnabled: Boolean = false
)

/**
 * 扫描项目中的同步模块并解析其 commonMain 依赖。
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
        buildFiles.sortedBy { it.path }
            .mapNotNull { buildFile -> parseModule(projectDirectory, buildFile) }
    }

    private fun parseModule(projectDirectory: VirtualFile, buildFile: VirtualFile): SyncModule? {
        val buildText = runCatching { VfsUtilCore.loadText(buildFile) }.getOrNull() ?: return null
        val pluginsBlock = findTopLevelBlock(buildText, "plugins")
        val moduleDirectory = buildFile.parent ?: return null
        val catalog = findVersionCatalog(projectDirectory, moduleDirectory)
            ?.let { VersionCatalog.parse(it) }
            ?: VersionCatalog.EMPTY
        val plugins = detectAppliedPlugins(pluginsBlock, catalog)
        if (plugins.isEmpty()) return null
        val relativePath = VfsUtilCore.getRelativePath(moduleDirectory, projectDirectory, '/')
            ?.takeIf { it.isNotBlank() }
            ?: moduleDirectory.name
        val dependencies = parseSourceSetDependencies(
            buildText,
            buildFile.path,
            "commonMain",
            catalog
        )
        val testDependencies = parseSourceSetDependencies(
            buildText,
            buildFile.path,
            "commonTest",
            catalog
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
        val directoryPath = Paths.get(moduleDirectory.path).toAbsolutePath().normalize().toString()
        return SyncModule(
            relativePath = relativePath,
            directoryPath = directoryPath,
            plugins = plugins,
            dependencies = dependencies,
            testDependencies = testDependencies,
            gradlePlugins = gradlePlugins,
            targetProjectPath = targetProjectPath,
            sourceProjectPath = sourceProjectPath,
            harmonyAppEnabled = harmonyAppEnabled,
            cinteropEnabled = cinteropEnabled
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
     * 判断 `moduleSyncOhosTarget.cinterop.enabled` 是否为 true。
     */
    internal fun extractCinteropEnabled(
        ohosTargetBlockText: String?,
        buildText: String
    ): Boolean = extractNestedEnabled(ohosTargetBlockText, buildText, "cinterop")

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
        catalog: VersionCatalog
    ): List<CatalogDependency> {
        return extractSourceSetDependencyBlocks(buildText, sourceSetName).flatMap { block ->
            DEPENDENCY_CALL.findAll(block.text).flatMap { match ->
                val line = lineNumberAt(buildText, block.startOffset + match.range.first)
                val buildLocation = SourceLocation(buildFilePath, line)
                resolveDependencyArgument(match.groupValues[1], catalog, buildLocation)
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
