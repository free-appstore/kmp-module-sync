package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path
import java.util.Comparator

class ModuleSyncStatusEvaluatorTest {

    @Test
    fun `main status only follows commonMain contents`() {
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
            assertEquals(
                ModuleSyncStatus.SYNCED,
                ModuleSyncStatusEvaluator.evaluateTest(source.toString(), target.toString())
            )

            write(source, "src/commonMain/kotlin/A.kt", "package b\n")
            assertEquals(
                ModuleSyncStatus.UNSYNCED,
                ModuleSyncStatusEvaluator.evaluate(source.toString(), target.toString())
            )
            assertEquals(
                ModuleSyncStatus.SYNCED,
                ModuleSyncStatusEvaluator.evaluateTest(source.toString(), target.toString())
            )

            write(generated, "src/commonMain/kotlin/A.kt", "package b\n")
            assertEquals(
                ModuleSyncStatus.SYNCED,
                ModuleSyncStatusEvaluator.evaluate(source.toString(), target.toString())
            )

            write(source, "src/commonTest/kotlin/ExtraTest.kt", "class ExtraTest\n")
            assertEquals(
                ModuleSyncStatus.SYNCED,
                ModuleSyncStatusEvaluator.evaluate(source.toString(), target.toString())
            )
            assertEquals(
                ModuleSyncStatus.UNSYNCED,
                ModuleSyncStatusEvaluator.evaluateTest(source.toString(), target.toString())
            )
        } finally {
            deleteRecursively(root)
        }
    }

    @Test
    fun `test status follows commonTest contents`() {
        val root = Files.createTempDirectory("kmp-sync-test-status-")
        try {
            val source = root.resolve("source")
            val target = root.resolve("target")
            write(source, "src/commonTest/kotlin/ATest.kt", "class ATest\n")
            val generated = target.resolve("build/generated/syncModuleSync")
            write(generated, "src/commonTest/kotlin/ATest.kt", "class ATest\n")

            assertEquals(
                ModuleSyncStatus.SYNCED,
                ModuleSyncStatusEvaluator.evaluateTest(source.toString(), target.toString())
            )

            write(source, "src/commonTest/kotlin/ATest.kt", "class ATest2\n")
            assertEquals(
                ModuleSyncStatus.UNSYNCED,
                ModuleSyncStatusEvaluator.evaluateTest(source.toString(), target.toString())
            )

            write(generated, "src/commonTest/kotlin/ATest.kt", "class ATest2\n")
            assertEquals(
                ModuleSyncStatus.SYNCED,
                ModuleSyncStatusEvaluator.evaluateTest(source.toString(), target.toString())
            )
        } finally {
            deleteRecursively(root)
        }
    }

    @Test
    fun `unsaved document content marks source set as unsynced`() {
        val root = Files.createTempDirectory("kmp-sync-unsaved-")
        try {
            val source = root.resolve("source")
            val target = root.resolve("target")
            write(source, "src/commonMain/kotlin/A.kt", "package a\n")
            val generated = target.resolve("build/generated/syncModuleSync")
            write(generated, "src/commonMain/kotlin/A.kt", "package a\n")
            assertEquals(
                ModuleSyncStatus.SYNCED,
                ModuleSyncStatusEvaluator.evaluate(source.toString(), target.toString())
            )

            val sourceFile = source.resolve("src/commonMain/kotlin/A.kt")
            assertEquals(
                ModuleSyncStatus.UNSYNCED,
                ModuleSyncStatusEvaluator.evaluate(
                    source.toString(),
                    target.toString()
                ) { path ->
                    if (path == sourceFile) "package changed\n".toByteArray() else null
                }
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


    @Test
    fun `main status checks both commonMain and nativeMain`() {
        val root = Files.createTempDirectory("kmp-sync-native-main-status-")
        try {
            val source = root.resolve("source")
            val target = root.resolve("target")
            write(source, "src/commonMain/kotlin/A.kt", "package a\n")
            write(source, "src/nativeMain/kotlin/Native.kt", "package a\n")
            val generated = target.resolve("build/generated/kmpModuleSync")
            write(generated, "src/commonMain/kotlin/A.kt", "package a\n")

            assertEquals(
                ModuleSyncStatus.UNSYNCED,
                ModuleSyncStatusEvaluator.evaluate(source.toString(), target.toString())
            )
            assertEquals(
                ModuleSyncStatus.SYNCED,
                ModuleSyncStatusEvaluator.evaluateTest(source.toString(), target.toString())
            )

            write(generated, "src/nativeMain/kotlin/Native.kt", "package a\n")
            assertEquals(
                ModuleSyncStatus.SYNCED,
                ModuleSyncStatusEvaluator.evaluate(source.toString(), target.toString())
            )

            write(source, "src/nativeMain/kotlin/Native.kt", "package b\n")
            assertEquals(
                ModuleSyncStatus.UNSYNCED,
                ModuleSyncStatusEvaluator.evaluate(source.toString(), target.toString())
            )
            assertEquals(
                ModuleSyncStatus.SYNCED,
                ModuleSyncStatusEvaluator.evaluateTest(source.toString(), target.toString())
            )
        } finally {
            deleteRecursively(root)
        }
    }

    @Test
    fun `test status checks both commonTest and nativeTest`() {
        val root = Files.createTempDirectory("kmp-sync-native-test-status-")
        try {
            val source = root.resolve("source")
            val target = root.resolve("target")
            write(source, "src/commonTest/kotlin/ATest.kt", "class ATest\n")
            write(source, "src/nativeTest/kotlin/NativeTest.kt", "class NativeTest\n")
            val generated = target.resolve("build/generated/kmpModuleSync")
            write(generated, "src/commonTest/kotlin/ATest.kt", "class ATest\n")

            assertEquals(
                ModuleSyncStatus.UNSYNCED,
                ModuleSyncStatusEvaluator.evaluateTest(source.toString(), target.toString())
            )
            assertEquals(
                ModuleSyncStatus.SYNCED,
                ModuleSyncStatusEvaluator.evaluate(source.toString(), target.toString())
            )

            write(generated, "src/nativeTest/kotlin/NativeTest.kt", "class NativeTest\n")
            assertEquals(
                ModuleSyncStatus.SYNCED,
                ModuleSyncStatusEvaluator.evaluateTest(source.toString(), target.toString())
            )

            write(source, "src/nativeTest/kotlin/NativeTest.kt", "class NativeTest2\n")
            assertEquals(
                ModuleSyncStatus.UNSYNCED,
                ModuleSyncStatusEvaluator.evaluateTest(source.toString(), target.toString())
            )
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
