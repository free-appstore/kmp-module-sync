package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.nio.file.Path

class TargetSourceSetNavigatorTest {

    @Test
    fun `resolves generated source set directory under target build directory`() {
        assertEquals(
            Path.of("/tmp/target/build/generated/syncModuleSync"),
            TargetSourceSetNavigator.generatedDirectoryPath("/tmp/target", "syncModuleSync")
        )
        assertEquals(
            Path.of("/tmp/target/build/generated/kmpModuleSync"),
            TargetSourceSetNavigator.generatedDirectoryPath("/tmp/target", "kmpModuleSync")
        )
    }
}
