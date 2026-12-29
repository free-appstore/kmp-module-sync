package io.github.free_appstore.kmp_module_sync.idea.module

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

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

    @Test
    fun `hasCommonTest follows source module test source set presence`() {
        val withTest = pair(
            source = module(
                "kmp-app/shared",
                SyncGradlePlugin.SOURCE,
                harmonyAppEnabled = false,
                hasCommonTest = true
            ),
            target = module("harmony-app/shared-bridge", SyncGradlePlugin.OHOS_TARGET, harmonyAppEnabled = true)
        )
        val withoutTest = pair(
            source = module(
                "core",
                SyncGradlePlugin.SOURCE,
                harmonyAppEnabled = false,
                hasCommonTest = false
            ),
            target = module("harmony-app/core-bridge", SyncGradlePlugin.OHOS_TARGET, harmonyAppEnabled = false)
        )

        assertTrue(withTest.hasCommonTest)
        assertFalse(withoutTest.hasCommonTest)
    }


    @Test
    fun `pairs nativeMain and nativeTest dependencies across both sides`() {
        val source = SyncModule(
            relativePath = "kmp-app/shared",
            directoryPath = "/tmp/kmp-app/shared",
            plugins = listOf(SyncGradlePlugin.SOURCE),
            dependencies = emptyList(),
            targetProjectPath = "/tmp/harmony-app/shared-bridge",
            nativeMainDependencies = listOf(
                CatalogDependency(
                    group = "com.example",
                    name = "native-main",
                    version = "1.0.0",
                    location = SourceLocation("/tmp/kmp-app/shared/build.gradle.kts", 10),
                    dependencyLocation = SourceLocation("/tmp/kmp-app/shared/build.gradle.kts", 20)
                )
            ),
            nativeTestDependencies = listOf(
                CatalogDependency(
                    group = "com.example",
                    name = "native-test",
                    version = "1.0.0",
                    location = SourceLocation("/tmp/kmp-app/shared/build.gradle.kts", 11),
                    dependencyLocation = SourceLocation("/tmp/kmp-app/shared/build.gradle.kts", 21)
                )
            )
        )
        val target = SyncModule(
            relativePath = "harmony-app/shared-bridge",
            directoryPath = "/tmp/harmony-app/shared-bridge",
            plugins = listOf(SyncGradlePlugin.OHOS_TARGET),
            dependencies = emptyList(),
            sourceProjectPath = "/tmp/kmp-app/shared",
            nativeMainDependencies = listOf(
                CatalogDependency(
                    group = "com.example",
                    name = "native-main",
                    version = "2.0.0",
                    location = SourceLocation("/tmp/harmony-app/shared-bridge/build.gradle.kts", 12),
                    dependencyLocation = SourceLocation("/tmp/harmony-app/shared-bridge/build.gradle.kts", 22)
                )
            )
        )

        val paired = SyncModulePairing.pair(listOf(source, target)).single()

        val nativeMain = paired.nativeMainDependencyGroups.single().dependencies.single()
        assertEquals("1.0.0", nativeMain.sourceVersion)
        assertEquals("2.0.0", nativeMain.targetVersion)
        assertEquals(20, nativeMain.sourceDependencyLocation?.line)
        assertEquals(22, nativeMain.targetDependencyLocation?.line)

        val nativeTest = paired.nativeTestDependencyGroups.single().dependencies.single()
        assertEquals("1.0.0", nativeTest.sourceVersion)
        assertEquals(null, nativeTest.targetVersion)
        assertEquals(21, nativeTest.sourceDependencyLocation?.line)
    }

    private fun module(
        relativePath: String,
        plugin: SyncGradlePlugin,
        harmonyAppEnabled: Boolean,
        hasCommonTest: Boolean = false
    ): SyncModule = SyncModule(
        relativePath = relativePath,
        directoryPath = "/tmp/$relativePath",
        plugins = listOf(plugin),
        dependencies = emptyList(),
        harmonyAppEnabled = harmonyAppEnabled,
        hasCommonTest = hasCommonTest
    )

    private fun pair(source: SyncModule?, target: SyncModule?): SyncModulePair = SyncModulePair(
        source = source,
        target = target,
        dependencyGroups = emptyList(),
        testDependencyGroups = emptyList(),
        pluginGroup = null
    )
}
