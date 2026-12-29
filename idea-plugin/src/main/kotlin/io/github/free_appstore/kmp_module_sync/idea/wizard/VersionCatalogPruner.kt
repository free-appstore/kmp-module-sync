package io.github.free_appstore.kmp_module_sync.idea.wizard

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/**
 * 按项目实际引用裁剪 gradle/libs.versions.toml 中未使用的依赖、插件和版本。
 *
 * 根项目与 harmony-app 各自拥有独立的版本目录，分别按各自目录内的引用进行裁剪。
 */
internal object VersionCatalogPruner {

    private const val ROOT_CATALOG_PATH = "gradle/libs.versions.toml"
    private const val HARMONY_APP_CATALOG_PATH = "harmony-app/gradle/libs.versions.toml"
    private const val HARMONY_APP_DIR = "harmony-app"
    private val TARGET_SECTIONS = setOf("versions", "libraries", "bundles", "plugins")
    private val SCANNED_EXTENSIONS = setOf("kts", "gradle", "kt")
    private val EXCLUDED_DIRS = setOf(
        ".git", ".gradle", ".idea", ".kotlin", ".intellijPlatform",
        "build", "node_modules", "oh_modules", ".hvigor", ".cxx", "out"
    )
    private val ENTRY_PATTERN = Regex("""^\s*("?[A-Za-z0-9_.-]+"?)\s*=""")
    private val REFERENCE_PATTERN = Regex("""(?<![A-Za-z0-9_.])libs\.([A-Za-z_][A-Za-z0-9_.]*)""")
    private val QUOTED_STRING = Regex("""["']([^"']+)["']""")
    private val VERSION_REF_PATTERN = Regex("""\bref\s*=\s*["']([^"']+)["']""")

    private data class References(
        val libraries: MutableSet<String> = mutableSetOf(),
        val plugins: MutableSet<String> = mutableSetOf(),
        val versions: MutableSet<String> = mutableSetOf(),
        val bundles: MutableSet<String> = mutableSetOf()
    )

    private sealed interface Element {
        data class Raw(val line: String) : Element
        data class Entry(
            val section: String,
            val key: String,
            val value: String,
            val lines: List<String>
        ) : Element
    }

    fun prune(root: Path) {
        pruneCatalog(
            catalogFile = root.resolve(ROOT_CATALOG_PATH),
            scanRoot = root,
            skipTopLevelDir = HARMONY_APP_DIR
        )
        pruneCatalog(
            catalogFile = root.resolve(HARMONY_APP_CATALOG_PATH),
            scanRoot = root.resolve(HARMONY_APP_DIR),
            skipTopLevelDir = null
        )
    }

    private fun pruneCatalog(
        catalogFile: Path,
        scanRoot: Path,
        skipTopLevelDir: String?
    ) {
        if (!Files.isRegularFile(catalogFile)) return
        val original = String(Files.readAllBytes(catalogFile), StandardCharsets.UTF_8)
        val references = collectReferences(scanRoot, catalogFile, skipTopLevelDir)
        val updated = pruneCatalogText(original, references)
        if (updated != original) {
            Files.write(catalogFile, updated.toByteArray(StandardCharsets.UTF_8))
        }
    }

    private fun pruneCatalogText(text: String, references: References): String {
        val elements = parseElements(text)
        val entries = elements.filterIsInstance<Element.Entry>()
        val entriesBySection = entries.groupBy { it.section }
        val versionEntries = entriesBySection["versions"].orEmpty()
        val libraryEntries = entriesBySection["libraries"].orEmpty()
        val bundleEntries = entriesBySection["bundles"].orEmpty()

        val versionKeysByNormalized = versionEntries.associate { normalizeAlias(it.key) to it.key }
        val libraryKeysByNormalized = libraryEntries.associate { normalizeAlias(it.key) to it.key }
        val usedBundles = references.bundles.toMutableSet()
        val usedLibraries = references.libraries.toMutableSet()
        val usedPlugins = references.plugins.toMutableSet()
        val usedVersionKeys = mutableSetOf<String>()

        references.versions.forEach { normalized ->
            versionKeysByNormalized[normalized]?.let(usedVersionKeys::add)
        }

        bundleEntries.forEach { bundle ->
            if (normalizeAlias(bundle.key) in usedBundles) {
                QUOTED_STRING.findAll(bundle.value).forEach { match ->
                    val alias = normalizeAlias(match.groupValues[1])
                    usedLibraries.add(alias)
                    libraryKeysByNormalized[alias]?.let { usedLibraries.add(normalizeAlias(it)) }
                }
            }
        }

        fun collectVersionRefs(value: String) {
            VERSION_REF_PATTERN.findAll(value).forEach { match ->
                val ref = match.groupValues[1]
                usedVersionKeys.add(ref)
                versionKeysByNormalized[normalizeAlias(ref)]?.let(usedVersionKeys::add)
            }
        }

        libraryEntries.forEach { entry ->
            if (normalizeAlias(entry.key) in usedLibraries) {
                collectVersionRefs(entry.value)
            }
        }
        entriesBySection["plugins"].orEmpty().forEach { entry ->
            if (normalizeAlias(entry.key) in usedPlugins) {
                collectVersionRefs(entry.value)
            }
        }

        val output = mutableListOf<String>()
        for (element in elements) {
            when (element) {
                is Element.Raw -> output.add(element.line)
                is Element.Entry -> {
                    val keep = when (element.section) {
                        "libraries" -> normalizeAlias(element.key) in usedLibraries
                        "plugins" -> normalizeAlias(element.key) in usedPlugins
                        "bundles" -> normalizeAlias(element.key) in usedBundles
                        "versions" -> element.key in usedVersionKeys ||
                            normalizeAlias(element.key) in references.versions
                        else -> true
                    }
                    if (keep) output.addAll(element.lines)
                }
            }
        }
        return output.joinToString("\n")
    }

    private fun parseElements(text: String): List<Element> {
        val lines = text.split("\n")
        val elements = mutableListOf<Element>()
        var section = ""
        var index = 0
        while (index < lines.size) {
            val line = lines[index]
            val header = parseSectionHeader(line)
            if (header != null) {
                section = header
                elements.add(Element.Raw(line))
                index++
                continue
            }
            val trimmed = line.trim()
            val match = if (section in TARGET_SECTIONS && trimmed.isNotEmpty() && !trimmed.startsWith("#")) {
                ENTRY_PATTERN.find(line)
            } else {
                null
            }
            if (match == null) {
                elements.add(Element.Raw(line))
                index++
                continue
            }
            val entryLines = mutableListOf(line)
            var balance = bracketBalance(line.substring(match.range.last + 1))
            index++
            while (balance > 0 && index < lines.size) {
                val continuation = lines[index]
                entryLines.add(continuation)
                balance += bracketBalance(continuation)
                index++
            }
            val joined = entryLines.joinToString("\n")
            val equalsIndex = joined.indexOf('=')
            val value = if (equalsIndex >= 0) joined.substring(equalsIndex + 1) else joined
            elements.add(
                Element.Entry(
                    section = section,
                    key = unquote(match.groupValues[1]),
                    value = value,
                    lines = entryLines
                )
            )
        }
        return elements
    }

    private fun parseSectionHeader(line: String): String? {
        val stripped = line.substringBefore('#').trim()
        if (!stripped.startsWith("[") || !stripped.endsWith("]")) return null
        if (stripped.startsWith("[[") && stripped.endsWith("]]")) {
            return stripped.substring(2, stripped.length - 2).trim()
        }
        return stripped.substring(1, stripped.length - 1).trim()
    }

    private fun collectReferences(
        root: Path,
        catalogFile: Path,
        skipTopLevelDir: String?
    ): References {
        val references = References()
        if (!Files.isDirectory(root)) return references
        val normalizedRoot = root.toAbsolutePath().normalize()
        val normalizedCatalog = catalogFile.toAbsolutePath().normalize()
        Files.walk(normalizedRoot).use { stream ->
            stream.filter { Files.isRegularFile(it) }.forEach { file ->
                val normalizedFile = file.toAbsolutePath().normalize()
                if (normalizedFile == normalizedCatalog) return@forEach
                val relative = normalizedRoot.relativize(normalizedFile)
                if (relative.nameCount == 0) return@forEach
                if (skipTopLevelDir != null && relative.first().toString() == skipTopLevelDir) {
                    return@forEach
                }
                if (relative.any { it.toString() in EXCLUDED_DIRS }) return@forEach
                val extension = normalizedFile.fileName.toString().substringAfterLast('.', "")
                if (extension !in SCANNED_EXTENSIONS) return@forEach
                val text = runCatching {
                    String(Files.readAllBytes(normalizedFile), StandardCharsets.UTF_8)
                }.getOrNull() ?: return@forEach
                if (text.any { it == '\u0000' }) return@forEach
                val sanitized = stripLineComments(text)
                REFERENCE_PATTERN.findAll(sanitized).forEach { match ->
                    val reference = stripTrailingAccessors(match.groupValues[1])
                    when {
                        reference.startsWith("plugins.") -> {
                            references.plugins.add(reference.removePrefix("plugins."))
                        }

                        reference.startsWith("versions.") -> {
                            references.versions.add(reference.removePrefix("versions."))
                        }

                        reference.startsWith("bundles.") -> {
                            references.bundles.add(reference.removePrefix("bundles."))
                        }

                        else -> references.libraries.add(reference)
                    }
                }
            }
        }
        return references
    }

    private fun stripTrailingAccessors(reference: String): String {
        var result = reference.trimEnd('.')
        while (true) {
            val suffix = listOf(".getOrNull", ".getOrElse", ".get").firstOrNull {
                result.endsWith(it)
            } ?: break
            result = result.removeSuffix(suffix)
        }
        return result
    }

    private fun stripLineComments(text: String): String {
        val result = StringBuilder(text.length)
        var inSingle = false
        var inDouble = false
        var escaping = false
        var index = 0
        while (index < text.length) {
            val ch = text[index]
            when {
                escaping -> {
                    result.append(ch)
                    escaping = false
                }

                inSingle -> {
                    result.append(ch)
                    if (ch == '\\') escaping = true
                    else if (ch == '\'') inSingle = false
                }

                inDouble -> {
                    result.append(ch)
                    if (ch == '\\') escaping = true
                    else if (ch == '"') inDouble = false
                }

                ch == '\'' -> {
                    inSingle = true
                    result.append(ch)
                }

                ch == '"' -> {
                    inDouble = true
                    result.append(ch)
                }

                ch == '/' && index + 1 < text.length && text[index + 1] == '/' -> {
                    while (index < text.length && text[index] != '\n') index++
                    if (index < text.length) {
                        result.append('\n')
                        index++
                    }
                    continue
                }

                else -> result.append(ch)
            }
            index++
        }
        return result.toString()
    }

    private fun bracketBalance(line: String): Int {
        var balance = 0
        var inSingle = false
        var inDouble = false
        var escaping = false
        for (ch in line) {
            when {
                escaping -> escaping = false
                inSingle -> {
                    if (ch == '\\') escaping = true else if (ch == '\'') inSingle = false
                }

                inDouble -> {
                    if (ch == '\\') escaping = true else if (ch == '"') inDouble = false
                }

                ch == '\'' -> inSingle = true
                ch == '"' -> inDouble = true
                ch == '#' -> break
                ch == '{' || ch == '[' -> balance++
                ch == '}' || ch == ']' -> balance--
            }
        }
        return balance
    }

    private fun unquote(value: String): String = value.trim().trim('"', '\'')

    private fun normalizeAlias(alias: String): String =
        unquote(alias).replace('-', '.').replace('_', '.')
}
