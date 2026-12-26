package io.github.free_appstore.kmp_module_sync.idea.module

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncModuleScannerTest {

    private val catalogText = """
        [versions]
        kmp-module-sync = "1.0.0-alpha01"

        [plugins]
        ohos-target = { id = "io.github.free-appstore.kmp-module-sync.ohos-target", version.ref = "kmp-module-sync" }
        source = { id = "io.github.free-appstore.kmp-module-sync.source", version.ref = "kmp-module-sync" }
    """.trimIndent()

    @Test
    fun `resolves dash catalog plugin accessor with dots`() {
        val catalog = VersionCatalog.parseText(catalogText, "/tmp/libs.versions.toml")

        val ohosPlugin = catalog.resolvePlugin("ohos.target")
        assertEquals("io.github.free-appstore.kmp-module-sync.ohos-target", ohosPlugin?.id)
        assertEquals("1.0.0-alpha01", ohosPlugin?.version)
        assertEquals(
            SourceLocation("/tmp/libs.versions.toml", 2),
            ohosPlugin?.location
        )

        val sourcePlugin = catalog.resolvePlugin("source")
        assertEquals("io.github.free-appstore.kmp-module-sync.source", sourcePlugin?.id)
    }

    @Test
    fun `resolves camelCase catalog plugin alias`() {
        val catalog = VersionCatalog.parseText(
            """
            [versions]
            kmpModuleSync = "1.0.0-alpha01"

            [plugins]
            ohosTarget = { id = "io.github.free-appstore.kmp-module-sync.ohos-target", version.ref = "kmpModuleSync" }
            """.trimIndent()
        )

        val plugin = catalog.resolvePlugin("ohosTarget")
        assertEquals("io.github.free-appstore.kmp-module-sync.ohos-target", plugin?.id)
        assertEquals("1.0.0-alpha01", plugin?.version)
    }

    @Test
    fun `detects ohos target plugin applied through catalog alias`() {
        val catalog = VersionCatalog.parseText(catalogText)
        val pluginsBlock = """
            alias(libs.plugins.ohos.target)
            alias(libs.plugins.source)
        """.trimIndent()

        val applied = SyncModuleScanner.detectAppliedSyncPlugins(pluginsBlock, catalog)

        assertEquals(setOf(SyncGradlePlugin.OHOS_TARGET, SyncGradlePlugin.SOURCE), applied.toSet())
    }

    @Test
    fun `ignores plugin alias declared with apply false`() {
        val catalog = VersionCatalog.parseText(catalogText)
        val pluginsBlock = """
            alias(libs.plugins.ohos.target) apply false
        """.trimIndent()

        val applied = SyncModuleScanner.detectAppliedSyncPlugins(pluginsBlock, catalog)

        assertTrue(applied.isEmpty())
    }

    @Test
    fun `detects plugin applied with id declaration`() {
        val catalog = VersionCatalog.parseText(catalogText)
        val pluginsBlock = """
            id("io.github.free-appstore.kmp-module-sync.ohos-target") version "1.0.0-alpha01"
        """.trimIndent()

        val applied = SyncModuleScanner.detectAppliedSyncPlugins(pluginsBlock, catalog)

        assertEquals(listOf(SyncGradlePlugin.OHOS_TARGET), applied)
    }

    @Test
    fun `unknown alias is not applied`() {
        val catalog = VersionCatalog.parseText(catalogText)
        val pluginsBlock = "alias(libs.plugins.unknown.plugin)"

        assertTrue(SyncModuleScanner.detectAppliedSyncPlugins(pluginsBlock, catalog).isEmpty())
        assertNull(catalog.resolvePlugin("unknown.plugin"))
    }
}
