package io.github.free_appstore.kmp_module_sync.idea.module

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncModulePairingTest {

    @Test
    fun `harmonyApp enabled is read from ohos-target module`() {
        val pair = pair(
            source = module("kmp-app/shared", SyncGradlePlugin.SOURCE, harmonyAppEnabled = false),
            target = module("harmony-app/shared-bridge", SyncGradlePlugin.OHOS_TARGET, harmonyAppEnabled = true)
        )

        assertTrue(pair.isHarmonyAppEnabled)
    }

    @Test
    fun `source module flag does not enable harmonyApp`() {
        val pair = pair(
            source = module("kmp-app/shared", SyncGradlePlugin.SOURCE, harmonyAppEnabled = true),
            target = module("harmony-app/shared-bridge", SyncGradlePlugin.OHOS_TARGET, harmonyAppEnabled = false)
        )

        assertFalse(pair.isHarmonyAppEnabled)
    }

    @Test
    fun `source-only module is not treated as harmonyApp enabled`() {
        val pair = pair(
            source = module("kmp-app/shared", SyncGradlePlugin.SOURCE, harmonyAppEnabled = true),
            target = null
        )

        assertFalse(pair.isHarmonyAppEnabled)
    }

    private fun module(
        relativePath: String,
        plugin: SyncGradlePlugin,
        harmonyAppEnabled: Boolean
    ): SyncModule = SyncModule(
        relativePath = relativePath,
        directoryPath = "/tmp/$relativePath",
        plugins = listOf(plugin),
        dependencies = emptyList(),
        harmonyAppEnabled = harmonyAppEnabled
    )

    private fun pair(source: SyncModule?, target: SyncModule?): SyncModulePair = SyncModulePair(
        source = source,
        target = target,
        dependencyGroups = emptyList(),
        testDependencyGroups = emptyList(),
        pluginGroup = null
    )
}
