package io.github.free_appstore.kmp_module_sync.idea.wizard

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.projectRoots.ProjectJdkTable
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.Comparator
import java.util.Date
import java.util.concurrent.TimeUnit

internal data class ProjectGenerationConfig(
    val projectName: String,
    val packageName: String,
    val includeHarmonyOS: Boolean,
    val includeAndroid: Boolean,
    val includeIos: Boolean,
    val includeDesktop: Boolean,
    val includeWeb: Boolean,
    val includeServer: Boolean,
    val includeTests: Boolean,
    val serverFramework: String,
    val createGitRepository: Boolean,
    val templateSource: TemplateSource = TemplateSource.GITHUB,
    val useDevBranch: Boolean = false,
    val dependencySource: DependencySource = DependencySource.DEFAULT,
    val agpVersion: String = "9.1.1",
    val androidMinSdk: String = "26",
    val androidCompileSdk: String = "37",
    val androidCompileSdkMinor: String = "0"
)

/**
 * 从模板仓库下载项目模板，替换占位符并按所选平台裁剪后写入目标目录。
 */
internal object TemplateProjectGenerator {

    fun generate(
        config: ProjectGenerationConfig,
        targetRoot: Path,
        progress: (message: String, fraction: Double) -> Unit = { _, _ -> }
    ) {
        val tempRoot = Files.createTempDirectory("kmp-module-sync-template-")
        try {
            val templateRoot = tempRoot.resolve("template")
            progress("正在从 ${config.templateSource.displayName} 下载项目模板…", 0.05)
            cloneTemplate(templateRoot, config.templateSource, config.useDevBranch)
            generateFromTemplate(templateRoot, targetRoot, config, progress)
        } finally {
            try {
                deleteRecursively(tempRoot)
            } catch (_: Exception) {
                // 临时目录清理失败不应覆盖真实的生成结果或异常
            }
        }
    }

    internal fun generateFromTemplate(
        templateRoot: Path,
        targetRoot: Path,
        config: ProjectGenerationConfig,
        progress: (message: String, fraction: Double) -> Unit = { _, _ -> }
    ) {
        val target = targetRoot.toAbsolutePath().normalize()
        progress("正在按所选平台生成项目结构…", 0.45)
        applyPlatformSelections(templateRoot, config)
        progress("正在替换占位符并同步模板文件…", 0.55)
        copyTemplate(templateRoot, target, config) { message, fraction ->
            progress(message, 0.55 + fraction * 0.4)
        }
        if (config.includeAndroid) {
            writeLocalProperties(target)
        }
        if (config.createGitRepository) {
            progress("正在初始化 Git 仓库…", 0.97)
            initGitRepository(target)
        }
        progress("项目模板同步完成", 1.0)
    }

    private fun cloneTemplate(templateRoot: Path, source: TemplateSource, useDevBranch: Boolean) {
        val outputFile = templateRoot.parent.resolve("git-clone.log")
        val process = try {
            ProcessBuilder(
                "git",
                "clone",
                "--depth",
                "1",
                "--branch",
                source.branchFor(useDevBranch),
                "--single-branch",
                source.repoUrl,
                templateRoot.toString()
            )
                .redirectErrorStream(true)
                .redirectOutput(outputFile.toFile())
                .apply { environment()["GIT_TERMINAL_PROMPT"] = "0" }
                .start()
        } catch (e: IOException) {
            throw IOException("无法启动 git：${e.message ?: "请确认已安装 Git"}", e)
        }
        val finished = process.waitFor(TEMPLATE_CLONE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        if (!finished) {
            process.descendants().forEach { it.destroyForcibly() }
            process.destroyForcibly()
            try {
                process.waitFor(PROCESS_DESTROY_WAIT_SECONDS, TimeUnit.SECONDS)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
            throw IOException(TEMPLATE_DOWNLOAD_TIMEOUT_MESSAGE)
        }
        val output = if (Files.isRegularFile(outputFile)) {
            String(Files.readAllBytes(outputFile), StandardCharsets.UTF_8).trim()
        } else {
            ""
        }
        if (process.exitValue() != 0) {
            throw IOException(
                "从 ${source.displayName} 下载模板失败：" +
                    output.ifEmpty { "git 退出码 ${process.exitValue()}" }
            )
        }
        deleteRecursively(templateRoot.resolve(".git"))
    }

    private fun applyPlatformSelections(root: Path, config: ProjectGenerationConfig) {
        val hasModularServer = Files.isDirectory(root.resolve(SERVER_KTOR_MODULE)) ||
            Files.isDirectory(root.resolve(SERVER_SPRING_BOOT_MODULE))
        editFile(root.resolve("settings.gradle.kts")) { content ->
            var result = content
            if (!config.includeHarmonyOS) {
                result = removeLine(result) { it.trim() == "includeBuild(\"harmony-app\")" }
            }
            if (!config.includeAndroid) {
                result = removeLine(result) { it.trim() == "include(\":kmp-app:androidApp\")" }
            }
            if (!config.includeDesktop) {
                result = removeLine(result) { it.trim() == "include(\":kmp-app:desktopApp\")" }
            }
            if (!config.includeWeb) {
                result = removeLine(result) { it.trim() == "include(\":kmp-app:webApp\")" }
            }
            result = updateServerIncludes(result, config, hasModularServer)
            applyDependencySource(result, config.dependencySource)
        }

        editFile(root.resolve("core/build.gradle.kts")) { content ->
            var result = content
            if (!config.includeAndroid) {
                result = removeLine(result) {
                    it.trim() == "alias(libs.plugins.androidMultiplatformLibrary)"
                }
                result = removeCallBlock(result, Regex("""(?m)^[ \t]*android(?=\s*\{)"""))
            }
            if (!config.includeIos) {
                result = removeLine(result) {
                    val trimmed = it.trim()
                    trimmed == "iosArm64()" || trimmed == "iosSimulatorArm64()"
                }
            }
            if (!config.includeDesktop) {
                result = removeLine(result, ::isDesktopJvmTargetLine)
                result = removeCallBlock(
                    result,
                    Regex("""(?m)^[ \t]*desktop(?:Main|Test)\.dependencies(?=\s*\{)""")
                )
            }
            if (!config.includeWeb) {
                result = removeCallBlock(result, Regex("""(?m)^[ \t]*js(?=\s*\{)"""))
                result = removeCallBlock(
                    result,
                    Regex("""(?m)^[ \t]*wasmJs(?=\s*\{)"""),
                    removePrecedingOptIn = true
                )
                result = removeLine(result) {
                    it.trim() == "import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl"
                }
            }
            if (!config.includeHarmonyOS) {
                result = removeCallBlock(result, Regex("""(?m)^[ \t]*moduleSyncSource(?=\s*\{)"""))
                result = removeLine(result) { it.trim() == "alias(libs.plugins.source)" }
            }
            result
        }

        editFile(root.resolve("kmp-app/shared/build.gradle.kts")) { content ->
            var result = content
            if (!config.includeAndroid) {
                result = removeLine(result) {
                    it.trim() == "alias(libs.plugins.androidMultiplatformLibrary)"
                }
                result = removeCallBlock(result, Regex("""(?m)^[ \t]*android(?=\s*\{)"""))
                result = removeCallBlock(
                    result,
                    Regex("""(?m)^[ \t]*android[A-Za-z0-9]*\.dependencies(?=\s*\{)""")
                )
                result = removeCallBlock(
                    result,
                    Regex("""(?m)^[ \t]*getByName\("android[^"]*"\)\.dependencies(?=\s*\{)""")
                )
                result = removeCallBlock(
                    result,
                    Regex("""(?m)^[ \t]*dependencies(?=\s*\{)"""),
                    requiredText = "androidRuntimeClasspath"
                )
            }
            if (!config.includeIos) {
                result = removeCallBlock(
                    result,
                    Regex("""(?m)^[ \t]*listOf\(\s*iosArm64\(\)""")
                )
            }
            if (!config.includeDesktop) {
                result = removeLine(result, ::isDesktopJvmTargetLine)
                result = removeCallBlock(
                    result,
                    Regex("""(?m)^[ \t]*desktop(?:Main|Test)\.dependencies(?=\s*\{)""")
                )
            }
            if (!config.includeWeb) {
                result = removeCallBlock(result, Regex("""(?m)^[ \t]*js(?=\s*\{)"""))
                result = removeCallBlock(
                    result,
                    Regex("""(?m)^[ \t]*jsMain\.dependencies(?=\s*\{)""")
                )
                result = removeCallBlock(
                    result,
                    Regex("""(?m)^[ \t]*wasmJs(?=\s*\{)"""),
                    removePrecedingOptIn = true
                )
                result = removeLine(result) {
                    it.trim() == "import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl"
                }
            }
            if (!config.includeHarmonyOS) {
                result = removeCallBlock(result, Regex("""(?m)^[ \t]*moduleSyncSource(?=\s*\{)"""))
                result = removeLine(result) { it.trim() == "alias(libs.plugins.source)" }
            }
            result
        }

        deletePlatformFiles(root, config)
        if (!config.includeTests) {
            removeTestConfiguration(root)
            deleteTestFiles(root)
        }
        removeUnusedRootPlugins(root)
        VersionCatalogPruner.prune(root)
    }

    private fun deletePlatformFiles(
        root: Path,
        config: ProjectGenerationConfig
    ) {
        if (!config.includeAndroid) {
            delete(root, "kmp-app/androidApp")
            deleteChildrenStartingWith(root.resolve("kmp-app/shared/src"), "android")
            deleteChildrenStartingWith(root.resolve("core/src"), "android")
        }
        if (!config.includeIos) {
            delete(root, "kmp-app/iosApp")
            delete(root, "kmp-app/shared/src/iosMain")
            delete(root, "kmp-app/shared/src/iosTest")
            deleteChildrenStartingWith(root.resolve("core/src"), "ios")
        }
        if (!config.includeDesktop) {
            delete(root, "kmp-app/desktopApp")
            deleteChildrenStartingWith(root.resolve("kmp-app/shared/src"), "desktop")
            deleteChildrenStartingWith(root.resolve("kmp-app/shared/src"), "jvm")
            deleteChildrenStartingWith(root.resolve("core/src"), "desktop")
            deleteChildrenStartingWith(root.resolve("core/src"), "jvm")
        }
        if (!config.includeWeb) {
            delete(root, "kmp-app/webApp")
            delete(root, "kmp-app/shared/src/jsMain")
            delete(root, "kmp-app/shared/src/jsTest")
            delete(root, "kmp-app/shared/src/wasmJsMain")
            delete(root, "kmp-app/shared/src/wasmJsTest")
            deleteChildrenStartingWith(root.resolve("kmp-app/shared/src"), "web")
            deleteChildrenStartingWith(root.resolve("core/src"), "js")
            deleteChildrenStartingWith(root.resolve("core/src"), "wasmJs")
            deleteChildrenStartingWith(root.resolve("core/src"), "web")
        }
        if (!config.includeHarmonyOS) {
            delete(root, "harmony-app")
            delete(root, "kmp-app/shared/src/ohosMain")
            delete(root, "kmp-app/shared/src/ohosTest")
            deleteChildrenStartingWith(root.resolve("core/src"), "ohos")
        }
        if (!config.includeServer) {
            delete(root, "server")
        } else {
            delete(root, unselectedServerModule(config))
        }
    }

    private fun deleteTestFiles(root: Path) {
        listOf(
            "kmp-app/shared/src/commonTest",
            "kmp-app/shared/src/androidHostTest",
            "kmp-app/shared/src/androidDeviceTest",
            "kmp-app/shared/src/androidUnitTest",
            "kmp-app/shared/src/iosTest",
            "kmp-app/shared/src/desktopTest",
            "kmp-app/shared/src/jvmTest",
            "kmp-app/shared/src/ohosTest",
            "kmp-app/shared/src/webTest",
            "kmp-app/shared/src/jsTest",
            "kmp-app/shared/src/wasmJsTest",
            "kmp-app/androidApp/src/test",
            "kmp-app/androidApp/src/androidTest",
            "kmp-app/desktopApp/src/test",
            "kmp-app/desktopApp/src/desktopTest",
            "kmp-app/webApp/src/test",
            "core/src/commonTest",
            "server/ktor-app/src/test",
            "server/spring-boot-app/src/test",
            "server/src/test",
            "harmony-app/harmonyApp/entry/src/test",
            "harmony-app/harmonyApp/entry/src/ohosTest"
        ).forEach { delete(root, it) }
    }

    private fun removeTestConfiguration(root: Path) {
        if (!Files.isDirectory(root)) return
        Files.walk(root).use { stream ->
            stream.filter { Files.isRegularFile(it) }.forEach { file ->
                val name = file.fileName.toString()
                if (name != "build.gradle.kts" && name != "build.gradle") return@forEach
                val relative = root.relativize(file)
                if (relative.any { it.toString() in EXCLUDED_DIRECTORY_NAMES }) return@forEach
                editFile(file) { content -> removeTestConfigurationFromBuildFile(content) }
            }
        }
    }

    private fun removeUnusedRootPlugins(root: Path) {
        if (!Files.isDirectory(root)) return
        val rootBuildFiles = ROOT_BUILD_FILE_NAMES
            .map { root.resolve(it).normalize() }
            .filter { Files.isRegularFile(it) }
        if (rootBuildFiles.isEmpty()) return
        val rootBuildSet = rootBuildFiles.toSet()
        val usedPlugins = collectUsedPluginAliases(root, rootBuildSet)
        rootBuildFiles.forEach { file ->
            editFile(file) { content -> removeUnusedPluginLines(content, usedPlugins) }
        }
    }

    private fun collectUsedPluginAliases(root: Path, rootBuildFiles: Set<Path>): Set<String> {
        val used = mutableSetOf<String>()
        Files.walk(root).use { stream ->
            stream.filter { Files.isRegularFile(it) }.forEach { file ->
                val name = file.fileName.toString()
                if (name != "build.gradle.kts" && name != "build.gradle") return@forEach
                val normalized = file.normalize()
                if (normalized in rootBuildFiles) return@forEach
                val relative = root.relativize(file)
                if (relative.nameCount == 0) return@forEach
                if (relative.first().toString() == HARMONY_APP_DIR_NAME) return@forEach
                if (relative.any { it.toString() in EXCLUDED_DIRECTORY_NAMES }) return@forEach
                val text = runCatching {
                    String(Files.readAllBytes(file), StandardCharsets.UTF_8)
                }.getOrNull() ?: return@forEach
                if (text.any { it == '\u0000' }) return@forEach
                val sanitized = stripLineComments(text)
                PLUGIN_ALIAS_REFERENCE_PATTERN.findAll(sanitized).forEach { match ->
                    used.add(normalizePluginAlias(match.groupValues[1]))
                }
            }
        }
        return used
    }

    private fun removeUnusedPluginLines(content: String, usedPlugins: Set<String>): String =
        removeLine(content) { line ->
            val match = ROOT_PLUGIN_ALIAS_PATTERN.find(line) ?: return@removeLine false
            normalizePluginAlias(match.groupValues[1]) !in usedPlugins
        }

    private fun normalizePluginAlias(alias: String): String {
        var result = alias.trimEnd('.')
        while (true) {
            val suffix = listOf(".getOrNull", ".getOrElse", ".get").firstOrNull { result.endsWith(it) }
                ?: break
            result = result.removeSuffix(suffix)
        }
        return result.replace('-', '.').replace('_', '.')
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

    private fun isDesktopJvmTargetLine(line: String): Boolean {
        val trimmed = line.trim()
        return trimmed == "jvm()" || DESKTOP_JVM_TARGET_PATTERN.matches(trimmed)
    }

    private fun removeTestConfigurationFromBuildFile(source: String): String {
        var result = source
        result = removeCallBlock(
            result,
            Regex(
                """(?m)^[ \t]*(?:[A-Za-z0-9_]*Test\.dependencies|getByName\("[^"]*Test"\)\.dependencies)(?=\s*\{)"""
            )
        )
        result = removeCallBlock(result, Regex("""(?m)^[ \t]*withHostTest(?=\s*\{)"""))
        result = removeChainedCallBlock(
            result,
            Regex("""(?m)^[ \t]*withDeviceTestBuilder(?=\s*\{)""")
        )
        result = removeCallBlock(
            result,
            Regex("""(?m)^[ \t]*tasks\.withType<Test>(?:\(\))?(?=\s*\{)""")
        )
        result = removeLine(result, ::isTestDependencyLine)
        return result
    }

    private fun isTestDependencyLine(line: String): Boolean {
        val trimmed = line.trim()
        return TEST_DEPENDENCY_CONFIGURATIONS.any { configuration ->
            trimmed.startsWith("$configuration(") || trimmed.startsWith("$configuration (")
        }
    }

    private fun removeChainedCallBlock(source: String, marker: Regex): String {
        val match = marker.find(source) ?: return source
        val braceOpen = source.indexOf('{', match.range.last + 1)
        if (braceOpen < 0) return source
        var end = findMatchingBrace(source, braceOpen)
        if (end < 0) return source
        end++
        while (true) {
            var cursor = end
            while (cursor < source.length && (source[cursor] == ' ' || source[cursor] == '\t')) cursor++
            if (cursor >= source.length || source[cursor] != '.') break
            var nameEnd = cursor + 1
            while (nameEnd < source.length &&
                (source[nameEnd].isLetterOrDigit() || source[nameEnd] == '_')
            ) {
                nameEnd++
            }
            if (nameEnd == cursor + 1) break
            var nextBrace = nameEnd
            while (nextBrace < source.length && (source[nextBrace] == ' ' || source[nextBrace] == '\t')) {
                nextBrace++
            }
            if (nextBrace >= source.length || source[nextBrace] != '{') break
            val nextClose = findMatchingBrace(source, nextBrace)
            if (nextClose < 0) break
            end = nextClose + 1
        }
        var start = source.lastIndexOf('\n', match.range.first)
        start = if (start < 0) 0 else start + 1
        if (end < source.length && source[end] == '\r') end++
        if (end < source.length && source[end] == '\n') end++
        return source.removeRange(start, end)
    }

    private fun applyDependencySource(content: String, source: DependencySource): String {
        var result = content
        if (source == DependencySource.DEFAULT || source == DependencySource.TENCENT) {
            result = removeLine(result) {
                it.contains(ALIYUN_MAVEN_HOST) || isMirrorComment(it, ALIYUN_COMMENT_LABEL)
            }
        }
        if (source == DependencySource.DEFAULT || source == DependencySource.ALIYUN) {
            result = removeLine(result) {
                it.contains(TENCENT_MAVEN_HOST) || isMirrorComment(it, TENCENT_COMMENT_LABEL)
            }
        }
        return result
    }

    private fun isMirrorComment(line: String, label: String): Boolean {
        val trimmed = line.trim()
        return trimmed.startsWith("//") && trimmed.contains(label)
    }

    private fun updateServerIncludes(
        content: String,
        config: ProjectGenerationConfig,
        hasModularServer: Boolean
    ): String {
        val selectedInclude = if (config.includeServer) {
            if (hasModularServer) {
                "include(\"${if (isSpringBoot(config)) SERVER_SPRING_BOOT_GRADLE_PATH else SERVER_KTOR_GRADLE_PATH}\")"
            } else {
                "include(\":server\")"
            }
        } else {
            null
        }
        val lines = content.split("\n")
        val result = mutableListOf<String>()
        var inserted = false
        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed in SERVER_INCLUDE_LINES) {
                if (selectedInclude != null && !inserted) {
                    result.add(line.substringBefore(trimmed) + selectedInclude)
                    inserted = true
                }
                continue
            }
            result.add(line)
        }
        if (selectedInclude != null && !inserted) {
            if (result.lastOrNull()?.isEmpty() == true) {
                result.add(result.size - 1, selectedInclude)
            } else {
                result.add(selectedInclude)
            }
        }
        return result.joinToString("\n")
    }

    private fun isSpringBoot(config: ProjectGenerationConfig): Boolean =
        config.serverFramework == SERVER_FRAMEWORK_SPRING_BOOT

    private fun unselectedServerModule(config: ProjectGenerationConfig): String =
        if (isSpringBoot(config)) SERVER_KTOR_MODULE else SERVER_SPRING_BOOT_MODULE

    private fun copyTemplate(
        templateRoot: Path,
        targetRoot: Path,
        config: ProjectGenerationConfig,
        progress: (message: String, fraction: Double) -> Unit
    ) {
        val packagePath = config.packageName.replace('.', '/')
        val replacements = mapOf(
            "{{PROJECT_NAME}}" to config.projectName,
            "{{PROJECT_ID}}" to config.packageName,
            "{{PROJECT_ID_PATH}}" to packagePath,
            "{{AGP_VERSION}}" to config.agpVersion,
            "{{ANDROID_MIN_SDK}}" to config.androidMinSdk,
            "{{ANDROID_COMPILE_SDK}}" to config.androidCompileSdk,
            "{{ANDROID_COMPILE_SDK_MINOR}}" to config.androidCompileSdkMinor
        )
        Files.createDirectories(targetRoot)
        val entries = Files.walk(templateRoot).use { it.toList() }
        val total = entries.size.coerceAtLeast(1)
        entries.forEachIndexed { index, sourceEntry ->
            val relative = templateRoot.relativize(sourceEntry)
            if (relative.nameCount == 0) return@forEachIndexed
            val targetSegments = mutableListOf<String>()
            relative.forEach { segment ->
                targetSegments.addAll(transformPathSegment(segment.toString(), config, packagePath))
            }
            if (targetSegments.isEmpty()) return@forEachIndexed
            val targetEntry = targetSegments.fold(targetRoot) { path, segment ->
                path.resolve(segment)
            }
            if (Files.isDirectory(sourceEntry)) {
                Files.createDirectories(targetEntry)
                return@forEachIndexed
            }
            if (!Files.isRegularFile(sourceEntry)) return@forEachIndexed
            Files.createDirectories(targetEntry.parent)
            val bytes = Files.readAllBytes(sourceEntry)
            val text = decodeUtf8TextOrNull(bytes)
            val outputBytes = if (text == null) {
                bytes
            } else {
                replacePlaceholders(text, replacements).toByteArray(StandardCharsets.UTF_8)
            }
            Files.write(targetEntry, outputBytes)
            if (relative.fileName.toString() == "gradlew") {
                targetEntry.toFile().setExecutable(true, false)
            }
            if (index % 5 == 0 || index == entries.lastIndex) {
                progress(
                    "正在替换占位符并同步模板文件 (${index + 1}/$total)",
                    (index + 1).toDouble() / total
                )
            }
        }
    }

    private fun transformPathSegment(
        segment: String,
        config: ProjectGenerationConfig,
        packagePath: String
    ): List<String> {
        if (segment == "{{PROJECT_ID_PATH}}") {
            return packagePath.split('/').filter { it.isNotEmpty() }
        }
        val replaced = segment
            .replace("{{PROJECT_NAME}}", config.projectName)
            .replace("{{PROJECT_ID}}", config.packageName)
            .replace("{{PROJECT_ID_PATH}}", packagePath)
            .replace("{{AGP_VERSION}}", config.agpVersion)
            .replace("{{ANDROID_MIN_SDK}}", config.androidMinSdk)
            .replace("{{ANDROID_COMPILE_SDK}}", config.androidCompileSdk)
            .replace("{{ANDROID_COMPILE_SDK_MINOR}}", config.androidCompileSdkMinor)
        if (replaced.contains('/')) {
            return replaced.split('/').filter { it.isNotEmpty() }
        }
        return listOf(replaced)
    }

    private fun replacePlaceholders(content: String, replacements: Map<String, String>): String {
        var result = content
        replacements.forEach { (placeholder, value) ->
            result = result.replace(placeholder, value)
        }
        return result
    }

    private const val TEMPLATE_CLONE_TIMEOUT_SECONDS = 10L
    private const val PROCESS_DESTROY_WAIT_SECONDS = 2L
    private const val TEMPLATE_DOWNLOAD_TIMEOUT_MESSAGE = "模版下载失败，请切换模版来源后再尝试"
    private const val ALIYUN_MAVEN_HOST = "maven.aliyun.com"
    private const val TENCENT_MAVEN_HOST = "mirrors.cloud.tencent.com"
    private const val ALIYUN_COMMENT_LABEL = "阿里云"
    private const val TENCENT_COMMENT_LABEL = "腾讯云"
    private const val SERVER_FRAMEWORK_SPRING_BOOT = "Spring Boot"
    private const val SERVER_KTOR_MODULE = "server/ktor-app"
    private const val SERVER_SPRING_BOOT_MODULE = "server/spring-boot-app"
    private const val SERVER_KTOR_GRADLE_PATH = ":server:ktor-app"
    private const val SERVER_SPRING_BOOT_GRADLE_PATH = ":server:spring-boot-app"
    private val SERVER_INCLUDE_LINES = setOf(
        "include(\":server\")",
        "include(\"$SERVER_KTOR_GRADLE_PATH\")",
        "include(\"$SERVER_SPRING_BOOT_GRADLE_PATH\")"
    )
    private const val HARMONY_APP_DIR_NAME = "harmony-app"
    private val ROOT_BUILD_FILE_NAMES = listOf("build.gradle.kts", "build.gradle")
    private val DESKTOP_JVM_TARGET_PATTERN = Regex("""^jvm\s*\([^)]*\)$""")
    private val ROOT_PLUGIN_ALIAS_PATTERN = Regex("""alias\s*\(\s*libs\.plugins\.([A-Za-z_][A-Za-z0-9_.]*)\s*\)""")
    private val PLUGIN_ALIAS_REFERENCE_PATTERN = Regex("""libs\.plugins\.([A-Za-z_][A-Za-z0-9_.]*)""")
    private val EXCLUDED_DIRECTORY_NAMES = setOf(
        ".git", ".gradle", ".idea", ".kotlin", ".intellijPlatform",
        "build", "node_modules", "oh_modules", ".hvigor", ".cxx", "out"
    )
    private val TEST_DEPENDENCY_CONFIGURATIONS = setOf(
        "testImplementation",
        "testRuntimeOnly",
        "testCompileOnly",
        "testApi",
        "testCompileOnlyApi",
        "androidTestImplementation",
        "androidTestRuntimeOnly",
        "commonTestImplementation",
        "commonTestApi"
    )

    private fun writeLocalProperties(targetRoot: Path) {
        val sdkDir = resolveAndroidSdkDir() ?: return
        val content = buildString {
            appendLine("## This file must *NOT* be checked into Version Control Systems,")
            appendLine("# as it contains information specific to your local configuration.")
            appendLine("#")
            appendLine("# Location of the SDK. This is only used by Gradle.")
            appendLine("# For customization when using a Version Control System, please read the")
            appendLine("# header note.")
            appendLine("#${Date()}")
            appendLine("sdk.dir=${sdkDir.replace('\\', '/')}")
        }
        Files.write(
            targetRoot.resolve("local.properties"),
            content.toByteArray(StandardCharsets.UTF_8)
        )
    }

    private fun resolveAndroidSdkDir(): String? {
        val candidates = buildList {
            System.getenv("ANDROID_HOME")?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
            System.getenv("ANDROID_SDK_ROOT")?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
            findAndroidSdkFromJdkTable()?.let(::add)
            defaultAndroidSdkPath()?.let(::add)
        }
        return candidates.firstOrNull { path ->
            try {
                Files.isDirectory(Path.of(path))
            } catch (_: Exception) {
                false
            }
        } ?: candidates.firstOrNull()
    }

    private fun findAndroidSdkFromJdkTable(): String? {
        if (ApplicationManager.getApplication() == null) return null
        return try {
            ProjectJdkTable.getInstance()
                .allJdks
                .firstOrNull { jdk -> jdk.sdkType.name == "Android SDK" }
                ?.homePath
                ?.takeIf { it.isNotBlank() }
        } catch (_: Throwable) {
            null
        }
    }

    private fun defaultAndroidSdkPath(): String? {
        val osName = System.getProperty("os.name").orEmpty().lowercase()
        val home = System.getProperty("user.home")?.takeIf { it.isNotBlank() }
        return when {
            osName.contains("mac") || osName.contains("darwin") -> home?.let {
                Path.of(it, "Library", "Android", "sdk").toString()
            }

            osName.contains("win") -> {
                val localAppData = System.getenv("LOCALAPPDATA")?.takeIf { it.isNotBlank() }
                if (localAppData != null) {
                    Path.of(localAppData, "Android", "Sdk").toString()
                } else {
                    home?.let { Path.of(it, "AppData", "Local", "Android", "Sdk").toString() }
                }
            }

            else -> home?.let { Path.of(it, "Android", "Sdk").toString() }
        }
    }

    private fun decodeUtf8TextOrNull(bytes: ByteArray): String? {
        val limit = minOf(bytes.size, 4096)
        for (index in 0 until limit) {
            if (bytes[index] == 0.toByte()) return null
        }
        return try {
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        } catch (_: Exception) {
            null
        }
    }

    private fun editFile(path: Path, transform: (String) -> String) {
        if (!Files.isRegularFile(path)) return
        val original = String(Files.readAllBytes(path), StandardCharsets.UTF_8)
        val updated = transform(original)
        if (updated != original) {
            Files.write(path, updated.toByteArray(StandardCharsets.UTF_8))
        }
    }

    private fun removeLine(source: String, predicate: (String) -> Boolean): String {
        val lines = source.split("\n")
        val kept = ArrayList<String>(lines.size)
        for (line in lines) {
            if (!predicate(line)) kept.add(line)
        }
        return kept.joinToString("\n")
    }

    private fun removeCallBlock(
        source: String,
        marker: Regex,
        requiredText: String? = null,
        removePrecedingOptIn: Boolean = false
    ): String {
        var result = source
        var searchFrom = 0
        while (searchFrom < result.length) {
            val match = marker.find(result, searchFrom) ?: break
            val braceOpen = result.indexOf('{', match.range.last + 1)
            if (braceOpen < 0) break
            val braceClose = findMatchingBrace(result, braceOpen)
            if (braceClose < 0) break
            if (requiredText != null &&
                !result.substring(braceOpen, braceClose + 1).contains(requiredText)
            ) {
                searchFrom = match.range.last + 1
                continue
            }
            var start = result.lastIndexOf('\n', match.range.first)
            start = if (start < 0) 0 else start + 1
            if (removePrecedingOptIn) {
                val previousLineEnd = start - 1
                if (previousLineEnd >= 0) {
                    val previousNewline = result.lastIndexOf('\n', start - 2)
                    val previousStart = if (previousNewline < 0) 0 else previousNewline + 1
                    val previousLine = result.substring(previousStart, previousLineEnd).trim()
                    if (previousLine.startsWith("@OptIn(") &&
                        previousLine.contains("ExperimentalWasmDsl")
                    ) {
                        start = previousStart
                    }
                }
            }
            var end = braceClose + 1
            if (end < result.length && result[end] == '\r') end++
            if (end < result.length && result[end] == '\n') end++
            result = result.removeRange(start, end)
            searchFrom = start
        }
        return result
    }

    private fun findMatchingBrace(source: String, openIndex: Int): Int {
        var depth = 0
        var index = openIndex
        var inSingleQuote = false
        var inDoubleQuote = false
        var inLineComment = false
        var inBlockComment = false
        while (index < source.length) {
            val ch = source[index]
            val next = if (index + 1 < source.length) source[index + 1] else null
            when {
                inLineComment -> {
                    if (ch == '\n') inLineComment = false
                }

                inBlockComment -> {
                    if (ch == '*' && next == '/') {
                        inBlockComment = false
                        index++
                    }
                }

                inSingleQuote -> {
                    if (ch == '\\') {
                        index++
                    } else if (ch == '\'') {
                        inSingleQuote = false
                    }
                }

                inDoubleQuote -> {
                    if (ch == '\\') {
                        index++
                    } else if (ch == '"') {
                        inDoubleQuote = false
                    }
                }

                else -> when {
                    ch == '/' && next == '/' -> {
                        inLineComment = true
                        index++
                    }

                    ch == '/' && next == '*' -> {
                        inBlockComment = true
                        index++
                    }

                    ch == '\'' -> inSingleQuote = true
                    ch == '"' -> inDoubleQuote = true
                    ch == '{' -> depth++
                    ch == '}' -> {
                        depth--
                        if (depth == 0) return index
                    }
                }
            }
            index++
        }
        return -1
    }

    private fun delete(root: Path, relative: String) {
        val target = root.resolve(relative).normalize()
        if (!target.startsWith(root)) return
        deleteRecursively(target)
    }

    private fun deleteChildrenStartingWith(parent: Path, prefix: String) {
        if (!Files.isDirectory(parent)) return
        Files.list(parent).use { stream ->
            stream.filter { it.fileName.toString().startsWith(prefix) }.forEach { child ->
                deleteRecursively(child)
            }
        }
    }

    private fun deleteRecursively(path: Path) {
        if (!Files.exists(path)) return
        Files.walk(path).use { stream ->
            stream.sorted(Comparator.reverseOrder()).forEach { current ->
                Files.deleteIfExists(current)
            }
        }
    }

    private fun initGitRepository(targetRoot: Path) {
        if (!runGitCommand(targetRoot, 30, "init")) return
        runGitCommand(targetRoot, 60, "add", "-A")
    }

    private fun runGitCommand(
        targetRoot: Path,
        timeoutSeconds: Long,
        vararg args: String
    ): Boolean {
        val outputFile = Files.createTempFile("kmp-module-sync-git-", ".log")
        try {
            val process = ProcessBuilder(listOf("git") + args)
                .directory(targetRoot.toFile())
                .redirectErrorStream(true)
                .redirectOutput(outputFile.toFile())
                .apply { environment()["GIT_TERMINAL_PROMPT"] = "0" }
                .start()
            if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                return false
            }
            return process.exitValue() == 0
        } catch (_: Exception) {
            // Git 命令失败不影响模板项目生成
            return false
        } finally {
            try {
                Files.deleteIfExists(outputFile)
            } catch (_: Exception) {
            }
        }
    }
}
