package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import io.github.free_appstore.kmp_module_sync.idea.module.SyncModulePair
import java.nio.file.Files
import java.nio.file.Path

/**
 * 项目配对节点的同步状态。
 */
internal enum class ModuleSyncStatus(val label: String) {
    SYNCED("已同步"),
    UNSYNCED("未同步")
}

/**
 * 判断 source 的 Main / Test 源集是否与目标模块的生成源集目录一致。
 *
 * Main 状态同时检查 commonMain 与 nativeMain；Test 状态同时检查 commonTest 与 nativeTest。
 * 模块项状态根据 Main 源集判断，Test 状态单独用于右键菜单中的测试源集同步项。
 */
internal object ModuleSyncStatusEvaluator {

    private const val COMMON_MAIN = "commonMain"
    private const val COMMON_TEST = "commonTest"
    private const val NATIVE_MAIN = "nativeMain"
    private const val NATIVE_TEST = "nativeTest"

    private val MAIN_SOURCE_SETS = listOf(COMMON_MAIN, NATIVE_MAIN)
    private val TEST_SOURCE_SETS = listOf(COMMON_TEST, NATIVE_TEST)

    /**
     * 模块项状态：根据 commonMain 与 nativeMain 判断。
     */
    fun evaluate(
        pair: SyncModulePair,
        unsavedContent: (Path) -> ByteArray? = { null }
    ): ModuleSyncStatus =
        evaluate(sourceDirectoryPath = pair.source?.directoryPath, targetDirectoryPath = pair.target?.directoryPath, sourceSetNames = MAIN_SOURCE_SETS, unsavedContent = unsavedContent)

    /**
     * 测试源集状态：根据 commonTest 与 nativeTest 判断。
     */
    fun evaluateTest(
        pair: SyncModulePair,
        unsavedContent: (Path) -> ByteArray? = { null }
    ): ModuleSyncStatus =
        evaluate(sourceDirectoryPath = pair.source?.directoryPath, targetDirectoryPath = pair.target?.directoryPath, sourceSetNames = TEST_SOURCE_SETS, unsavedContent = unsavedContent)

    internal fun evaluate(
        sourceDirectoryPath: String?,
        targetDirectoryPath: String?,
        unsavedContent: (Path) -> ByteArray? = { null }
    ): ModuleSyncStatus =
        evaluate(sourceDirectoryPath, targetDirectoryPath, MAIN_SOURCE_SETS, unsavedContent)

    internal fun evaluateTest(
        sourceDirectoryPath: String?,
        targetDirectoryPath: String?,
        unsavedContent: (Path) -> ByteArray? = { null }
    ): ModuleSyncStatus =
        evaluate(sourceDirectoryPath, targetDirectoryPath, TEST_SOURCE_SETS, unsavedContent)

    private fun evaluate(
        sourceDirectoryPath: String?,
        targetDirectoryPath: String?,
        sourceSetNames: List<String>,
        unsavedContent: (Path) -> ByteArray?
    ): ModuleSyncStatus {
        if (sourceDirectoryPath == null || targetDirectoryPath == null) {
            return ModuleSyncStatus.UNSYNCED
        }
        val generatedRoot = TargetSourceSetNavigator
            .findExistingGeneratedDirectoryPath(targetDirectoryPath)
            ?: return ModuleSyncStatus.UNSYNCED
        return if (sourceSetNames.all { sourceSetName ->
                val sourceDir = Path.of(sourceDirectoryPath, "src", sourceSetName)
                val targetDir = generatedRoot.resolve("src").resolve(sourceSetName)
                directoriesEqual(sourceDir, targetDir, unsavedContent)
            }
        ) {
            ModuleSyncStatus.SYNCED
        } else {
            ModuleSyncStatus.UNSYNCED
        }
    }

    private fun directoriesEqual(
        sourceDir: Path,
        targetDir: Path,
        unsavedContent: (Path) -> ByteArray?
    ): Boolean {
        val sourceFiles = collectRegularFiles(sourceDir)
        val targetFiles = collectRegularFiles(targetDir)
        if (sourceFiles.keys != targetFiles.keys) return false
        return sourceFiles.all { (relativePath, sourceFile) ->
            val targetFile = targetFiles.getValue(relativePath)
            val unsavedBytes = unsavedContent(sourceFile)
            if (unsavedBytes != null) {
                val targetBytes = runCatching { Files.readAllBytes(targetFile) }.getOrNull()
                    ?: return@all false
                unsavedBytes.contentEquals(targetBytes)
            } else {
                val sourceSize = runCatching { Files.size(sourceFile) }.getOrNull() ?: return@all false
                val targetSize = runCatching { Files.size(targetFile) }.getOrNull() ?: return@all false
                if (sourceSize != targetSize) return@all false
                runCatching { Files.mismatch(sourceFile, targetFile) == -1L }.getOrDefault(false)
            }
        }
    }

    private fun collectRegularFiles(root: Path): Map<String, Path> {
        if (!Files.isDirectory(root)) return emptyMap()
        val files = mutableListOf<Path>()
        try {
            Files.walk(root).use { stream ->
                stream.filter { Files.isRegularFile(it) }.forEach { files.add(it) }
            }
        } catch (exception: Exception) {
            return emptyMap()
        }
        return files.associate { file ->
            root.relativize(file).toString().replace('\\', '/') to file
        }
    }
}
