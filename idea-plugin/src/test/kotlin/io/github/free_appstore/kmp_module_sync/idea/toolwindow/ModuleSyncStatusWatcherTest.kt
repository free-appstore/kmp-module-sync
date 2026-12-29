package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.ui.treeStructure.Tree
import io.github.free_appstore.kmp_module_sync.idea.module.SyncGradlePlugin
import io.github.free_appstore.kmp_module_sync.idea.module.SyncModule
import io.github.free_appstore.kmp_module_sync.idea.module.SyncModulePair
import java.nio.file.Files
import java.nio.file.Path
import java.util.Comparator
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeModel

class ModuleSyncStatusWatcherTest : BasePlatformTestCase() {

    fun testRefreshSyncStatusesChangesSyncedToUnsyncedAfterTargetDirectoryDeleted() {
        val root = Files.createTempDirectory("kmp-watcher-status-")
        try {
            val sourcePath = root.resolve("source")
            val targetPath = root.resolve("target")
            write(sourcePath, "src/commonMain/kotlin/A.kt", "package a\n")
            write(sourcePath, "src/commonTest/kotlin/ATest.kt", "class ATest\n")
            val generated = targetPath.resolve("build/generated/syncModuleSync")
            write(generated, "src/commonMain/kotlin/A.kt", "package a\n")
            write(generated, "src/commonTest/kotlin/ATest.kt", "class ATest\n")

            val pair = SyncModulePair(
                source = SyncModule("source", sourcePath.toString(), listOf(SyncGradlePlugin.SOURCE), emptyList()),
                target = SyncModule("target", targetPath.toString(), listOf(SyncGradlePlugin.OHOS_TARGET), emptyList()),
                dependencyGroups = emptyList(),
                testDependencyGroups = emptyList(),
                pluginGroup = null
            )
            val rootNode = DefaultMutableTreeNode()
            val pairNode = DefaultMutableTreeNode(
                PairTreeNode(pair, ModuleSyncStatus.SYNCED)
            )
            rootNode.add(pairNode)
            val tree = Tree(DefaultTreeModel(rootNode))

            deleteRecursively(generated)

            assertTrue(ModuleSyncStatusWatcher.refreshSyncStatuses(tree))
            assertEquals(
                ModuleSyncStatus.UNSYNCED,
                (pairNode.userObject as PairTreeNode).syncStatus
            )
        } finally {
            deleteRecursively(root)
        }
    }

    fun testWatchedPathsAndRelevantChangesCoverSourceAndTargetDirectories() {
        val source = SyncModule(
            "source",
            "/tmp/project/source",
            listOf(SyncGradlePlugin.SOURCE),
            emptyList()
        )
        val target = SyncModule(
            "target",
            "/tmp/project/target",
            listOf(SyncGradlePlugin.OHOS_TARGET),
            emptyList()
        )
        val watched = ModuleSyncStatusWatcher.collectWatchedPaths(listOf(source, target))

        assertTrue(
            ModuleSyncStatusWatcher.isRelevantPathChange(
                Path.of("/tmp/project/target/build/generated/kmpModuleSync/src/commonMain/kotlin/A.kt"),
                watched
            )
        )
        assertTrue(
            ModuleSyncStatusWatcher.isRelevantPathChange(
                Path.of("/tmp/project/target/build/generated"),
                watched
            )
        )
        assertTrue(
            ModuleSyncStatusWatcher.isRelevantPathChange(
                Path.of("/tmp/project/source/src/commonMain/kotlin/A.kt"),
                watched
            )
        )
        assertTrue(
            ModuleSyncStatusWatcher.isRelevantPathChange(
                Path.of("/tmp/project/source/src/nativeMain/kotlin/A.kt"),
                watched
            )
        )
        assertTrue(
            ModuleSyncStatusWatcher.isRelevantPathChange(
                Path.of("/tmp/project/source/src/nativeTest/kotlin/ATest.kt"),
                watched
            )
        )
        assertTrue(
            ModuleSyncStatusWatcher.isRelevantPathChange(
                Path.of("/tmp/project/target/build/generated/kmpModuleSync/src/nativeMain/kotlin/A.kt"),
                watched
            )
        )
        assertFalse(
            ModuleSyncStatusWatcher.isRelevantPathChange(
                Path.of("/tmp/project/target/build/classes/kotlin/main/A.class"),
                watched
            )
        )
    }

    fun testModuleConfigPathAndDirectoryFiltering() {
        assertTrue(
            ModuleSyncStatusWatcher.isModuleConfigPath(
                Path.of("/tmp/project/kmp-app/shared/build.gradle.kts")
            )
        )
        assertTrue(
            ModuleSyncStatusWatcher.isModuleConfigPath(
                Path.of("/tmp/project/gradle/libs.versions.toml")
            )
        )
        assertFalse(
            ModuleSyncStatusWatcher.isModuleConfigPath(
                Path.of("/tmp/project/kmp-app/shared/src/commonMain/kotlin/A.kt")
            )
        )

        val projectBase = "/tmp/build/project"
        assertTrue(
            ModuleSyncStatusWatcher.isRelevantDirectoryPath(
                Path.of("/tmp/build/project/new-module"),
                projectBase
            )
        )
        assertFalse(
            ModuleSyncStatusWatcher.isRelevantDirectoryPath(
                Path.of("/tmp/build/project/new-module/build"),
                projectBase
            )
        )
        assertFalse(
            ModuleSyncStatusWatcher.isRelevantDirectoryPath(
                Path.of("/tmp/build/project/kmp-app/shared/src"),
                projectBase
            )
        )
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
