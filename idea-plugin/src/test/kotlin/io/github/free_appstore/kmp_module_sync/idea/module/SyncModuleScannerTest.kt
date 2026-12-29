package io.github.free_appstore.kmp_module_sync.idea.module

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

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

    @Test
    fun `detects harmonyApp enabled in nested block`() {
        val blockText = """
            sourceProjectPath = "../../kmp-app/shared"
            harmonyApp {
                enabled = true
                projectPath = "../harmonyApp"
            }
        """.trimIndent()

        assertTrue(SyncModuleScanner.extractHarmonyAppEnabled(blockText, blockText))
    }

    @Test
    fun `detects harmonyApp enabled set in nested block`() {
        val blockText = """
            sourceProjectPath = "../../kmp-app/shared"
            harmonyApp {
                enabled.set(true)
                projectPath.set("../harmonyApp")
            }
        """.trimIndent()

        assertTrue(SyncModuleScanner.extractHarmonyAppEnabled(blockText, blockText))
    }

    @Test
    fun `detects harmonyApp dotted enabled assignment`() {
        val blockText = """
            sourceProjectPath = "../../kmp-app/shared"
            harmonyApp.enabled = true
            harmonyApp.projectPath = "../harmonyApp"
        """.trimIndent()

        assertTrue(SyncModuleScanner.extractHarmonyAppEnabled(blockText, blockText))
    }

    @Test
    fun `detects harmonyApp dotted enabled set`() {
        val blockText = """
            sourceProjectPath = "../../kmp-app/shared"
            harmonyApp.enabled.set(true)
        """.trimIndent()

        assertTrue(SyncModuleScanner.extractHarmonyAppEnabled(blockText, blockText))
    }

    @Test
    fun `detects harmonyApp dotted enabled outside block`() {
        val buildText = """
            moduleSyncOhosTarget {
                sourceProjectPath = "../../kmp-app/shared"
            }
            moduleSyncOhosTarget.harmonyApp.enabled.set(true)
        """.trimIndent()

        assertTrue(SyncModuleScanner.extractHarmonyAppEnabled(null, buildText))
    }

    @Test
    fun `detects cinterop invocation in nested block and dotted form`() {
        val nestedBlock = """
            sourceProjectPath = "../../kmp-app/shared"
            cinterop {
                create("resource") {
                    defFile("src/ohosMain/cinterop/resource.def")
                }
            }
        """.trimIndent()
        val emptyNestedBlock = """
            sourceProjectPath = "../../kmp-app/shared"
            cinterop {}
        """.trimIndent()
        val dottedBuildText = """
            moduleSyncOhosTarget {
                sourceProjectPath = "../../kmp-app/shared"
            }
            moduleSyncOhosTarget.cinterop {
                create("resource") { }
            }
        """.trimIndent()
        val enabledPropertyOnly = """
            sourceProjectPath = "../../kmp-app/shared"
            cinterop.enabled = true
        """.trimIndent()
        val disabledPropertyInBlock = """
            cinterop {
                enabled = false
            }
        """.trimIndent()

        assertTrue(SyncModuleScanner.extractCinteropEnabled(nestedBlock, nestedBlock))
        assertTrue(SyncModuleScanner.extractCinteropEnabled(emptyNestedBlock, emptyNestedBlock))
        assertTrue(SyncModuleScanner.extractCinteropEnabled(null, dottedBuildText))
        assertTrue(!SyncModuleScanner.extractCinteropEnabled(enabledPropertyOnly, enabledPropertyOnly))
        assertTrue(SyncModuleScanner.extractCinteropEnabled(disabledPropertyInBlock, disabledPropertyInBlock))
        assertTrue(!SyncModuleScanner.extractCinteropEnabled(null, nestedBlock))
    }

    @Test
    fun `catalog dependency location points to library entry while version location points to version`() {
        val catalog = VersionCatalog.parseText(
            """
            [versions]
            foo = "1.0.0"

            [libraries]
            foo-lib = { module = "com.example:foo", version.ref = "foo" }
            """.trimIndent(),
            "/tmp/libs.versions.toml"
        )

        val dependency = catalog.resolveLibrary("foo.lib")

        assertEquals(SourceLocation("/tmp/libs.versions.toml", 2), dependency?.location)
        assertEquals(SourceLocation("/tmp/libs.versions.toml", 5), dependency?.dependencyLocation)
    }

    @Test
    fun `harmonyApp disabled when enabled is false or absent`() {
        val falseBlock = """
            harmonyApp {
                enabled = false
                projectPath = "../harmonyApp"
            }
        """.trimIndent()
        val absentBlock = """
            sourceProjectPath = "../../kmp-app/shared"
        """.trimIndent()

        assertTrue(!SyncModuleScanner.extractHarmonyAppEnabled(falseBlock, falseBlock))
        assertTrue(!SyncModuleScanner.extractHarmonyAppEnabled(absentBlock, absentBlock))
        assertTrue(!SyncModuleScanner.extractHarmonyAppEnabled(null, absentBlock))
    }
}
