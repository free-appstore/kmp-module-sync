package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.file.Files
import java.nio.file.Path
import java.util.Comparator

class ModuleSyncStatusEvaluatorTest {

    @Test
    fun `sync status follows generated source set contents`() {
        val root = Files.createTempDirectory("kmp-sync-status-")
        try {
            val source = root.resolve("source")
            val target = root.resolve("target")
            write(source, "src/commonMain/kotlin/A.kt", "package a\n")
            write(source, "src/commonTest/kotlin/ATest.kt", "class ATest\n")

            assertEquals(
                ModuleSyncStatus.UNSYNCED,
                ModuleSyncStatusEvaluator.evaluate(source.toString(), target.toString())
            )

            val generated = target.resolve("build/generated/syncModuleSync")
            write(generated, "src/commonMain/kotlin/A.kt", "package a\n")
            write(generated, "src/commonTest/kotlin/ATest.kt", "class ATest\n")
            assertEquals(
                ModuleSyncStatus.SYNCED,
                ModuleSyncStatusEvaluator.evaluate(source.toString(), target.toString())
            )

            write(source, "src/commonMain/kotlin/A.kt", "package b\n")
            assertEquals(
                ModuleSyncStatus.UNSYNCED,
                ModuleSyncStatusEvaluator.evaluate(source.toString(), target.toString())
            )

            write(generated, "src/commonMain/kotlin/A.kt", "package b\n")
            assertEquals(
                ModuleSyncStatus.SYNCED,
                ModuleSyncStatusEvaluator.evaluate(source.toString(), target.toString())
            )

            write(source, "src/commonTest/kotlin/ExtraTest.kt", "class ExtraTest\n")
            assertEquals(
                ModuleSyncStatus.UNSYNCED,
                ModuleSyncStatusEvaluator.evaluate(source.toString(), target.toString())
            )
        } finally {
            deleteRecursively(root)
        }
    }

    @Test
    fun `supports kmpModuleSync generated directory name`() {
        val root = Files.createTempDirectory("kmp-sync-status-legacy-")
        try {
            val source = root.resolve("source")
            val target = root.resolve("target")
            write(source, "src/commonMain/kotlin/A.kt", "package a\n")
            val generated = target.resolve("build/generated/kmpModuleSync")
            write(generated, "src/commonMain/kotlin/A.kt", "package a\n")
            assertEquals(
                ModuleSyncStatus.SYNCED,
                ModuleSyncStatusEvaluator.evaluate(source.toString(), target.toString())
            )
        } finally {
            deleteRecursively(root)
        }
    }

    private fun write(root: Path, relative: String, content: String) {
        val file = root.resolve(relative)
        Files.createDirectories(file.parent)
        Files.writeString(file, content)
    }

    private fun deleteRecursively(path: Path) {
        if (!Files.exists(path)) return
        Files.walk(path).use { stream ->
            stream.sorted(Comparator.reverseOrder()).forEach { Files.deleteIfExists(it) }
        }
    }
}
