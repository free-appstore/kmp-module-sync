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
 * 判断 source 的 commonMain/commonTest 是否与目标模块的生成源集目录一致。
 */
internal object ModuleSyncStatusEvaluator {

    fun evaluate(pair: SyncModulePair): ModuleSyncStatus =
        evaluate(pair.source?.directoryPath, pair.target?.directoryPath)

    internal fun evaluate(sourceDirectoryPath: String?, targetDirectoryPath: String?): ModuleSyncStatus {
        if (sourceDirectoryPath == null || targetDirectoryPath == null) {
            return ModuleSyncStatus.UNSYNCED
        }
        val generatedRoot = TargetSourceSetNavigator
            .findExistingGeneratedDirectoryPath(targetDirectoryPath)
            ?: return ModuleSyncStatus.UNSYNCED
        val sourceRoot = Path.of(sourceDirectoryPath, "src")
        val targetRoot = generatedRoot.resolve("src")
        val synced = directoriesEqual(
            sourceRoot.resolve("commonMain"),
            targetRoot.resolve("commonMain")
        ) && directoriesEqual(
            sourceRoot.resolve("commonTest"),
            targetRoot.resolve("commonTest")
        )
        return if (synced) ModuleSyncStatus.SYNCED else ModuleSyncStatus.UNSYNCED
    }

    private fun directoriesEqual(sourceDir: Path, targetDir: Path): Boolean {
        val sourceFiles = collectRegularFiles(sourceDir)
        val targetFiles = collectRegularFiles(targetDir)
        if (sourceFiles.keys != targetFiles.keys) return false
        return sourceFiles.all { (relativePath, sourceFile) ->
            val targetFile = targetFiles.getValue(relativePath)
            val sourceSize = runCatching { Files.size(sourceFile) }.getOrNull() ?: return@all false
            val targetSize = runCatching { Files.size(targetFile) }.getOrNull() ?: return@all false
            if (sourceSize != targetSize) return@all false
            runCatching { Files.mismatch(sourceFile, targetFile) == -1L }.getOrDefault(false)
        }
    }

    private fun collectRegularFiles(root: Path): Map<String, Path> {
        if (!Files.isDirectory(root)) return emptyMap()
        val files = mutableListOf<Path>()
        Files.walk(root).use { stream ->
            stream.filter { Files.isRegularFile(it) }.forEach { files.add(it) }
        }
        return files.associate { file ->
            root.relativize(file).toString().replace('\\', '/') to file
        }
    }
}
