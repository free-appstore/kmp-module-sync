package io.github.free_appstore.kmp_module_sync.idea.wizard

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path
import java.util.Comparator

class ProjectPathResolverTest {

    @Test
    fun `detects existing project directory`() {
        val root = Files.createTempDirectory("kmp-path-resolver-test-")
        try {
            val location = root.resolve("projects").toString()
            assertFalse(ProjectPathResolver.exists(location, "demo"))

            val projectDir = ProjectPathResolver.resolve(location, "demo")
            Files.createDirectories(projectDir)

            assertTrue(ProjectPathResolver.exists(location, "demo"))
            assertFalse(ProjectPathResolver.exists(location, "other"))
            assertEquals(
                Path.of(location, "demo").normalize(),
                projectDir
            )
            assertEquals(
                Path.of(location, "a").resolve("..").resolve("demo").normalize(),
                ProjectPathResolver.resolve(location + "/a/..", "demo")
            )
        } finally {
            deleteRecursively(root)
        }
    }

    private fun deleteRecursively(path: Path) {
        if (!Files.exists(path)) return
        Files.walk(path).use { stream ->
            stream.sorted(Comparator.reverseOrder()).forEach { Files.deleteIfExists(it) }
        }
    }
}
