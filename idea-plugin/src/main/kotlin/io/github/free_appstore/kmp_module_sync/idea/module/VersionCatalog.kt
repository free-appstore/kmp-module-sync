package io.github.free_appstore.kmp_module_sync.idea.module

import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile

/**
 * 读取文件文本内容，如果文件在编辑器中有未保存修改则优先使用编辑器中的内容。
 */
internal fun loadFileText(virtualFile: VirtualFile): String? = runCatching {
    val documentManager = FileDocumentManager.getInstance()
    val document = documentManager.getCachedDocument(virtualFile)
    if (document != null && documentManager.isDocumentUnsaved(document)) {
        document.text
    } else {
        VfsUtilCore.loadText(virtualFile)
    }
}.getOrNull()

/**
 * 依赖声明在源码文件中的位置，line 从 1 开始。
 */
internal data class SourceLocation(
    val filePath: String,
    val line: Int
)

/**
 * 依赖坐标信息，包含 group、name、version 以及定义位置。
 *
 * [location] 为版本号位置，[dependencyLocation] 为依赖项声明位置（不是版本号）。
 */
internal data class CatalogDependency(
    val group: String,
    val name: String,
    val version: String,
    val location: SourceLocation? = null,
    val dependencyLocation: SourceLocation? = null
) {

    /**
     * 格式化为 group:name:version 形式的文本。
     */
    override fun toString(): String =
        if (version.isBlank()) "$group:$name" else "$group:$name:$version"
}

/**
 * 版本目录中的 Gradle 插件信息。
 *
 * [location] 为版本号位置，[dependencyLocation] 为插件声明位置（不是版本号）。
 */
internal data class CatalogPlugin(
    val id: String,
    val version: String,
    val location: SourceLocation?,
    val dependencyLocation: SourceLocation? = null
)

/**
 * 版本目录信息，包含 libraries、bundles 与 plugins 的映射关系。
 */
internal class VersionCatalog private constructor(
    private val libraries: Map<String, CatalogDependency>,
    bundles: Map<String, List<String>>,
    private val plugins: Map<String, CatalogPlugin>
) {

    private val librariesByAccessor: Map<String, CatalogDependency> =
        libraries.entries.associate { [alias, library] -> normalizeAlias(alias) to library }

    private val bundlesByAccessor: Map<String, List<String>> =
        bundles.entries.associate { [alias, entries] -> normalizeAlias(alias) to entries }

    private val pluginsByAccessor: Map<String, CatalogPlugin> =
        plugins.entries.associate { [alias, plugin] -> normalizeAlias(alias) to plugin }

    /**
     * 根据 bundle 访问器名称解析出其中的依赖列表。
     */
    fun resolveBundle(accessor: String): List<CatalogDependency> {
        val aliases = bundlesByAccessor[normalizeAlias(accessor)] ?: return emptyList()
        return aliases.mapNotNull { alias ->
            libraries[alias] ?: librariesByAccessor[normalizeAlias(alias)]
        }
    }

    /**
     * 根据 library 访问器名称解析出依赖坐标。
     */
    fun resolveLibrary(accessor: String): CatalogDependency? {
        return librariesByAccessor[normalizeAlias(accessor)] ?: libraries[accessor]
    }

    /**
     * 根据 plugin 访问器名称解析出 Gradle 插件信息。
     */
    fun resolvePlugin(accessor: String): CatalogPlugin? {
        return pluginsByAccessor[normalizeAlias(accessor)] ?: plugins[accessor]
    }

    companion object {

        /**
         * 空版本目录实例。
         */
        val EMPTY = VersionCatalog(emptyMap(), emptyMap(), emptyMap())

        /**
         * 从版本目录文件中解析版本目录信息。
         */
        fun parse(catalogFile: VirtualFile): VersionCatalog {
            val text = loadFileText(catalogFile) ?: return EMPTY
            return parse(text, catalogFile.path)
        }

        /**
         * 从版本目录文本解析版本目录信息。
         */
        internal fun parseText(text: String, filePath: String? = null): VersionCatalog =
            parse(text, filePath)

        private fun parse(text: String, filePath: String?): VersionCatalog {
            val versions = mutableMapOf<String, String>()
            val versionLines = mutableMapOf<String, Int>()
            val rawLibraries = mutableMapOf<String, RawLibrary>()
            val rawPlugins = mutableMapOf<String, RawPlugin>()
            val bundles = mutableMapOf<String, List<String>>()
            var section = ""
            var lineNumber = 0
            var pendingBundleKey: String? = null
            val pendingBundleValue = StringBuilder()

            fun finishPendingBundle() {
                val key = pendingBundleKey ?: return
                bundles[key] = extractQuotedStrings(pendingBundleValue.toString())
                pendingBundleKey = null
                pendingBundleValue.clear()
            }

            for (rawLine in text.lineSequence()) {
                lineNumber++
                val line = stripComment(rawLine).trim()
                if (line.isEmpty()) continue
                if (pendingBundleKey != null) {
                    pendingBundleValue.append(' ').append(line)
                    if (line.contains(']')) finishPendingBundle()
                    continue
                }
                if (line.startsWith("[") && line.endsWith("]")) {
                    section = line.substring(1, line.length - 1).trim()
                    continue
                }
                val equalsIndex = line.indexOf('=')
                if (equalsIndex <= 0) continue
                val key = unquote(line.substring(0, equalsIndex).trim())
                val value = line.substring(equalsIndex + 1).trim()
                when (section) {
                    "versions" -> {
                        versions[key] = parseVersionValue(value)
                        versionLines[key] = lineNumber
                    }

                    "libraries" -> rawLibraries[key] = parseRawLibrary(value, lineNumber)
                    "plugins" -> rawPlugins[key] = parseRawPlugin(value, lineNumber)
                    "bundles" -> {
                        if (value.startsWith("[") && !value.contains(']')) {
                            pendingBundleKey = key
                            pendingBundleValue.append(value)
                        } else {
                            bundles[key] = extractQuotedStrings(value)
                        }
                    }
                }
            }
            if (pendingBundleKey != null) finishPendingBundle()

            val libraries = rawLibraries.mapNotNull { [alias, rawLibrary] ->
                val group = rawLibrary.group?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val name = rawLibrary.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val version = rawLibrary.version
                    ?: rawLibrary.versionRef?.let { versions[it] }
                    ?: ""
                val line = rawLibrary.versionRef?.let { versionLines[it] } ?: rawLibrary.line
                val location = filePath?.let { SourceLocation(it, line) }
                val dependencyLocation = filePath?.let { SourceLocation(it, rawLibrary.line) }
                alias to CatalogDependency(group, name, version, location, dependencyLocation)
            }.toMap()
            val plugins = rawPlugins.mapNotNull { [alias, rawPlugin] ->
                val id = rawPlugin.id?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val version = rawPlugin.version
                    ?: rawPlugin.versionRef?.let { versions[it] }
                    ?: ""
                val line = rawPlugin.versionRef?.let { versionLines[it] } ?: rawPlugin.line
                val location = filePath?.let { SourceLocation(it, line) }
                val dependencyLocation = filePath?.let { SourceLocation(it, rawPlugin.line) }
                alias to CatalogPlugin(id, version, location, dependencyLocation)
            }.toMap()
            return VersionCatalog(libraries, bundles, plugins)
        }

        private fun parseVersionValue(value: String): String {
            val trimmed = value.trim()
            if (trimmed.startsWith("\"") || trimmed.startsWith("'")) return unquote(trimmed)
            val inlineTable = if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
                trimmed.substring(1, trimmed.length - 1)
            } else {
                trimmed
            }
            return listOf("strictly", "require", "prefer")
                .firstNotNullOfOrNull { extractStringProperty(inlineTable, it) }
                .orEmpty()
        }

        private fun parseRawLibrary(value: String, line: Int): RawLibrary {
            val trimmed = value.trim()
            if (trimmed.startsWith("\"") || trimmed.startsWith("'")) {
                val coordinate = parseCoordinate(unquote(trimmed))
                return RawLibrary(coordinate?.group, coordinate?.name, coordinate?.version, null, line)
            }
            val module = extractStringProperty(trimmed, "module")
            val moduleParts = module?.split(":")
            val group = extractStringProperty(trimmed, "group") ?: moduleParts?.getOrNull(0)
            val name = extractStringProperty(trimmed, "name") ?: moduleParts?.getOrNull(1)
            val directVersionRef = VERSION_REF_PATTERN.find(trimmed)?.groupValues?.get(1)
            val directVersion = VERSION_PATTERN.find(trimmed)?.groupValues?.get(1)
            var versionRef = directVersionRef
            var version = directVersion
            if (version == null && versionRef == null) {
                val inlineVersion = VERSION_INLINE_TABLE_PATTERN.find(trimmed)?.groupValues?.get(1)
                if (inlineVersion != null) {
                    val ref = extractStringProperty(inlineVersion, "ref")
                    if (ref != null) {
                        versionRef = ref
                    } else {
                        version = listOf("strictly", "require", "prefer")
                            .firstNotNullOfOrNull { extractStringProperty(inlineVersion, it) }
                    }
                }
            }
            return RawLibrary(group, name, version, versionRef, line)
        }

        private fun parseRawPlugin(value: String, line: Int): RawPlugin {
            val trimmed = value.trim()
            if (trimmed.startsWith("\"") || trimmed.startsWith("'")) {
                val coordinate = unquote(trimmed)
                val colonIndex = coordinate.indexOf(':')
                return if (colonIndex >= 0) {
                    RawPlugin(
                        id = coordinate.substring(0, colonIndex).trim(),
                        version = coordinate.substring(colonIndex + 1).trim(),
                        versionRef = null,
                        line = line
                    )
                } else {
                    RawPlugin(coordinate.trim(), null, null, line)
                }
            }
            val id = extractStringProperty(trimmed, "id")
            val directVersionRef = VERSION_REF_PATTERN.find(trimmed)?.groupValues?.get(1)
            val directVersion = VERSION_PATTERN.find(trimmed)?.groupValues?.get(1)
            var versionRef = directVersionRef
            var version = directVersion
            if (version == null && versionRef == null) {
                val inlineVersion = VERSION_INLINE_TABLE_PATTERN.find(trimmed)?.groupValues?.get(1)
                if (inlineVersion != null) {
                    val ref = extractStringProperty(inlineVersion, "ref")
                    if (ref != null) {
                        versionRef = ref
                    } else {
                        version = listOf("strictly", "require", "prefer")
                            .firstNotNullOfOrNull { extractStringProperty(inlineVersion, it) }
                    }
                }
            }
            return RawPlugin(id, version, versionRef, line)
        }

        private fun extractStringProperty(entry: String, property: String): String? =
            Regex("""\b${Regex.escape(property)}\s*=\s*["']([^"']*)["']""")
                .find(entry)
                ?.groupValues
                ?.get(1)

        private fun extractQuotedStrings(value: String): List<String> =
            Regex("""["']([^"']+)["']""")
                .findAll(value)
                .map { it.groupValues[1] }
                .toList()

        private fun stripComment(line: String): String {
            var inSingleQuote = false
            var inDoubleQuote = false
            line.forEachIndexed { index, char ->
                when (char) {
                    '\'' if !inDoubleQuote -> inSingleQuote = !inSingleQuote
                    '"' if !inSingleQuote -> inDoubleQuote = !inDoubleQuote
                    '#' if !inSingleQuote && !inDoubleQuote -> return line.substring(0, index)
                }
            }
            return line
        }

        private fun unquote(value: String): String = value.trim().trim('"', '\'')

        private fun normalizeAlias(alias: String): String =
            alias.trim().replace('-', '.').replace('_', '.')

        private val VERSION_REF_PATTERN = Regex("""\bversion\.ref\s*=\s*["']([^"']+)["']""")
        private val VERSION_PATTERN = Regex("""\bversion\s*=\s*["']([^"']+)["']""")
        private val VERSION_INLINE_TABLE_PATTERN = Regex("""\bversion\s*=\s*\{([^}]*)\}""")
    }

    private data class RawLibrary(
        val group: String?,
        val name: String?,
        val version: String?,
        val versionRef: String?,
        val line: Int
    )

    private data class RawPlugin(
        val id: String?,
        val version: String?,
        val versionRef: String?,
        val line: Int
    )
}

/**
 * 解析 group:name:version 格式的依赖坐标。
 */
internal fun parseCoordinate(coordinate: String): CatalogDependency? {
    val parts = coordinate.trim().split(":")
    if (parts.size < 2) return null
    val group = parts[0].trim()
    val name = parts[1].trim()
    if (group.isEmpty() || name.isEmpty()) return null
    val version = parts.getOrNull(2)?.trim().orEmpty()
    return CatalogDependency(group, name, version)
}
