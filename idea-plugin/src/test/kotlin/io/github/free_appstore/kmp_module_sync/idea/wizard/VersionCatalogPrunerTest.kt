package io.github.free_appstore.kmp_module_sync.idea.wizard

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.Comparator

class VersionCatalogPrunerTest {

    @Test
    fun `prunes unused catalog entries and keeps direct version and bundle references`() {
        val root = Files.createTempDirectory("kmp-catalog-prune-")
        try {
            val catalog = """
                [versions]
                android-compileSdk = "37"
                bundle-version = "2.0.0"
                kotlin = "2.4.21"
                unused-version = "1.0.0"

                [libraries]
                bundle-lib = { module = "com.example:bundle", version.ref = "bundle-version" }
                kotlin-test = { module = "org.jetbrains.kotlin:kotlin-test", version.ref = "kotlin" }
                unused-lib = { module = "com.example:unused", version.ref = "unused-version" }

                [bundles]
                unused-bundle = ["unused-lib"]
                used-bundle = [
                    "bundle-lib",
                ]

                [plugins]
                usedPlugin = { id = "com.example.used", version.ref = "kotlin" }
                unused-plugin = { id = "com.example.unused", version.ref = "unused-version" }
            """.trimIndent()
            write(root, "gradle/libs.versions.toml", catalog)
            write(
                root,
                "build.gradle.kts",
                """
                plugins {
                    alias(libs.plugins.usedPlugin)
                }
                val compileSdk = libs.versions.android.compileSdk.get().toInt()
                dependencies {
                    implementation(libs.kotlin.test)
                    implementation(libs.bundles.used.bundle)
                }
                """.trimIndent()
            )

            val harmonyCatalog = """
                [versions]
                ohos = "1.0.0"
                unused-ohos-version = "9.9.9"
                [libraries]
                compose-multiplatform-export = { module = "com.example:export", version.ref = "ohos" }
                unused-ohos-lib = { module = "com.example:unused", version.ref = "unused-ohos-version" }
                [plugins]
                ohosTarget = { id = "io.github.free-appstore.kmp-module-sync.ohos-target", version.ref = "ohos" }
            """.trimIndent()
            write(root, "harmony-app/gradle/libs.versions.toml", harmonyCatalog)
            write(
                root,
                "harmony-app/build.gradle.kts",
                """
                plugins {
                    alias(libs.plugins.ohosTarget)
                }
                dependencies {
                    implementation(libs.compose.multiplatform.export)
                }
                """.trimIndent()
            )

            VersionCatalogPruner.prune(root)

            val pruned = read(root.resolve("gradle/libs.versions.toml"))
            assertTrue(hasEntry(pruned, "android-compileSdk"))
            assertTrue(hasEntry(pruned, "bundle-version"))
            assertTrue(hasEntry(pruned, "kotlin"))
            assertTrue(hasEntry(pruned, "bundle-lib"))
            assertTrue(hasEntry(pruned, "kotlin-test"))
            assertTrue(hasEntry(pruned, "used-bundle"))
            assertTrue(pruned.contains("\"bundle-lib\","))
            assertTrue(hasEntry(pruned, "usedPlugin"))
            assertFalse(hasEntry(pruned, "unused-version"))
            assertFalse(hasEntry(pruned, "unused-lib"))
            assertFalse(hasEntry(pruned, "unused-bundle"))
            assertFalse(hasEntry(pruned, "unused-plugin"))

            val prunedHarmony = read(root.resolve("harmony-app/gradle/libs.versions.toml"))
            assertTrue(hasEntry(prunedHarmony, "ohos"))
            assertTrue(hasEntry(prunedHarmony, "compose-multiplatform-export"))
            assertTrue(hasEntry(prunedHarmony, "ohosTarget"))
            assertFalse(hasEntry(prunedHarmony, "unused-ohos-version"))
            assertFalse(hasEntry(prunedHarmony, "unused-ohos-lib"))
        } finally {
            deleteRecursively(root)
        }
    }

    private fun hasEntry(content: String, key: String): Boolean =
        content.lines().any { it.trim().startsWith("$key =") }

    private fun write(root: Path, relative: String, content: String) {
        val file = root.resolve(relative)
        Files.createDirectories(file.parent)
        Files.write(file, content.toByteArray(StandardCharsets.UTF_8))
    }

    private fun read(path: Path): String =
        String(Files.readAllBytes(path), StandardCharsets.UTF_8)

    private fun deleteRecursively(path: Path) {
        if (!Files.exists(path)) return
        Files.walk(path).use { stream ->
            stream.sorted(Comparator.reverseOrder()).forEach { Files.deleteIfExists(it) }
        }
    }
}
