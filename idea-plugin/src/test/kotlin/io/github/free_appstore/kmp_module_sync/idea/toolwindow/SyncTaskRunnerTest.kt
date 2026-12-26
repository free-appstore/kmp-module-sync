package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.testFramework.runInEdtAndWait
import java.nio.file.Files
import java.nio.file.Path

class SyncTaskRunnerTest : BasePlatformTestCase() {

    fun testReloadProjectFromDiskRefreshesGeneratedDirectory() {
        val basePath = requireNotNull(project.basePath)
        val projectRoot = LocalFileSystem.getInstance().findFileByPath(basePath)
        assertNotNull(projectRoot)
        assertNull(projectRoot!!.findChild("generated-by-sync"))

        val generatedDir = Path.of(
            basePath,
            "generated-by-sync",
            "src",
            "commonMain"
        )
        Files.createDirectories(generatedDir)
        val generatedFile = generatedDir.resolve("Sample.kt")
        Files.writeString(generatedFile, "package sample\n")
        assertNull(projectRoot.findChild("generated-by-sync"))

        runInEdtAndWait {
            SyncTaskRunner.reloadProjectFromDisk(project)
        }

        PlatformTestUtil.waitWithEventsDispatching(
            "Generated directory was not refreshed",
            { LocalFileSystem.getInstance().findFileByPath(generatedFile.toString()) != null },
            10
        )
        val refreshedDir = LocalFileSystem.getInstance().findFileByPath(generatedDir.toString())
        assertNotNull(refreshedDir)
        assertTrue(refreshedDir!!.isDirectory)
        assertNotNull(refreshedDir.findChild("Sample.kt"))
    }
}
