package io.github.free_appstore.kmp_module_sync.idea.editor

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.nio.file.Path

class EditorSyncServiceTest {

    @Test
    fun `recognizes commonMain and commonTest source set files`() {
        assertEquals(
            EditorSyncService.COMMON_MAIN,
            EditorSyncService.sourceSetNameOf(
                Path.of("/tmp/project/kmp-app/shared/src/commonMain/kotlin/A.kt")
            )
        )
        assertEquals(
            EditorSyncService.COMMON_TEST,
            EditorSyncService.sourceSetNameOf(
                Path.of("/tmp/project/kmp-app/shared/src/commonTest/kotlin/ATest.kt")
            )
        )
        assertNull(
            EditorSyncService.sourceSetNameOf(
                Path.of("/tmp/project/kmp-app/shared/src/androidMain/kotlin/A.kt")
            )
        )
        assertNull(
            EditorSyncService.sourceSetNameOf(
                Path.of("/tmp/project/kmp-app/shared/build.gradle.kts")
            )
        )
    }
}
