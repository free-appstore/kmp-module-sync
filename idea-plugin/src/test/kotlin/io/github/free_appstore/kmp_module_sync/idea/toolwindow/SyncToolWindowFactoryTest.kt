package io.github.free_appstore.kmp_module_sync.idea.toolwindow

import com.intellij.openapi.project.DumbAware
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncToolWindowFactoryTest {

    @Test
    fun `tool window factory is dumb aware to avoid flicker during indexing`() {
        assertTrue(DumbAware::class.java.isAssignableFrom(SyncToolWindowFactory::class.java))
    }
}
