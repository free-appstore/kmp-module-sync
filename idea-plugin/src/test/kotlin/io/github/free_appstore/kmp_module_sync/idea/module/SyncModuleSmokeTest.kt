package io.github.free_appstore.kmp_module_sync.idea.module

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VfsUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.junit.jupiter.api.Assertions.assertNull
import java.nio.file.Files
import java.nio.file.Path

/**
 * 冒烟测试：从磁盘项目结构扫描模块、解析版本目录依赖并完成配对。
 */
class SyncModuleSmokeTest : BasePlatformTestCase() {

    fun testScanAndPairMinimalKmpModuleProject() {
        val base = Path.of(requireNotNull(project.basePath))
        write(
            base,
            "gradle/libs.versions.toml",
            """
            [versions]
            foo = "1.0.0"

            [libraries]
            foo = { module = "com.example:foo", version.ref = "foo" }
            """.trimIndent()
        )
        write(
            base,
            "kmp-app/shared/build.gradle.kts",
            """
            plugins {
                id("io.github.free-appstore.kmp-module-sync.source")
            }
            kotlin {
                sourceSets {
                    commonMain.dependencies {
                        implementation(libs.foo)
                    }
                }
            }
            moduleSyncSource {
                targetProjectPath = "../../harmony-app/shared-bridge"
            }
            """.trimIndent()
        )
        write(
            base,
            "harmony-app/shared-bridge/build.gradle.kts",
            """
            plugins {
                id("io.github.free-appstore.kmp-module-sync.ohos-target")
            }
            moduleSyncOhosTarget {
                sourceProjectPath = "../../kmp-app/shared"
                harmonyApp {
                    enabled = true
                    projectPath = "../harmonyApp"
                }
                cinterop {
                    enabled = true
                    packageName = "com.example.shared"
                }
            }
            """.trimIndent()
        )
        Files.createDirectories(base.resolve("kmp-app/shared/src/commonMain/kotlin"))
        Files.createDirectories(base.resolve("kmp-app/shared/src/commonTest/kotlin"))
        LocalFileSystem.getInstance().refreshAndFindFileByPath(base.toString())

        val modules = SyncModuleScanner.scan(project)
        assertEquals(2, modules.size)
        val source = modules.single { SyncGradlePlugin.SOURCE in it.plugins }
        val target = modules.single { SyncGradlePlugin.OHOS_TARGET in it.plugins }
        assertEquals("kmp-app/shared", source.relativePath)
        assertEquals("harmony-app/shared-bridge", target.relativePath)
        assertTrue(source.hasCommonTest)
        assertTrue(target.harmonyAppEnabled)
        assertTrue(target.cinteropEnabled)

        val pairs = SyncModulePairing.pair(modules)
        val pair = pairs.single()
        assertEquals("kmp-app/shared", pair.source?.relativePath)
        assertEquals("harmony-app/shared-bridge", pair.target?.relativePath)
        assertTrue(pair.isHarmonyAppEnabled)
        assertTrue(pair.isCinteropEnabled)
        assertTrue(pair.hasCommonTest)

        val dependency = pair.dependencyGroups.flatMap { it.dependencies }.single()
        assertEquals("com.example", dependency.group)
        assertEquals("foo", dependency.name)
        assertEquals("1.0.0", dependency.sourceVersion)
        assertEquals(2, dependency.sourceLocation?.line)
        assertEquals(5, dependency.sourceDependencyLocation?.line)
    }


    fun testScanAndPairNativeMainAndNativeTestDependencies() {
        val base = Path.of(requireNotNull(project.basePath))
        write(
            base,
            "kmp-app/shared/build.gradle.kts",
            """
            plugins {
                id("io.github.free-appstore.kmp-module-sync.source")
            }
            kotlin {
                sourceSets {
                    nativeMain.dependencies {
                        implementation("com.example:main-lib:1.0.0")
                    }
                    nativeTest.dependencies {
                        implementation("com.example:test-lib:1.0.0")
                    }
                }
            }
            moduleSyncSource {
                targetProjectPath = "../../harmony-app/shared-bridge"
            }
            """.trimIndent()
        )
        write(
            base,
            "harmony-app/shared-bridge/build.gradle.kts",
            """
            plugins {
                id("io.github.free-appstore.kmp-module-sync.ohos-target")
            }
            kotlin {
                sourceSets {
                    nativeMain.dependencies {
                        implementation("com.example:main-lib:2.0.0")
                    }
                }
            }
            moduleSyncOhosTarget {
                sourceProjectPath = "../../kmp-app/shared"
            }
            """.trimIndent()
        )
        LocalFileSystem.getInstance().refreshAndFindFileByPath(
            base.resolve("kmp-app/shared/build.gradle.kts").toString()
        )
        LocalFileSystem.getInstance().refreshAndFindFileByPath(
            base.resolve("harmony-app/shared-bridge/build.gradle.kts").toString()
        )

        val pair = SyncModulePairing.pair(SyncModuleScanner.scan(project)).single()
        val nativeMain = pair.nativeMainDependencyGroups.single().dependencies.single()
        assertEquals("com.example", nativeMain.group)
        assertEquals("main-lib", nativeMain.name)
        assertEquals("1.0.0", nativeMain.sourceVersion)
        assertEquals("2.0.0", nativeMain.targetVersion)

        val nativeTest = pair.nativeTestDependencyGroups.single().dependencies.single()
        assertEquals("test-lib", nativeTest.name)
        assertEquals("1.0.0", nativeTest.sourceVersion)
        assertNull(nativeTest.targetVersion)
    }


    fun testScanAndPairLocalProjectDependencies() {
        val base = Path.of(requireNotNull(project.basePath))
        write(
            base,
            "settings.gradle.kts",
            """
            include(":kmp-app:shared")
            include(":kmp-app:core")
            include(":kmp-app:base")
            """.trimIndent()
        )
        write(
            base,
            "harmony-app/settings.gradle.kts",
            """
            include(":shared-bridge")
            include(":core-bridge")
            include(":base-bridge")
            """.trimIndent()
        )
        write(
            base,
            "kmp-app/shared/build.gradle.kts",
            """
            plugins {
                id("io.github.free-appstore.kmp-module-sync.source")
            }
            kotlin {
                sourceSets {
                    commonMain.dependencies {
                        implementation(projects.kmpApp.core)
                        implementation(project(":kmp-app:base"))
                    }
                    nativeMain.dependencies {
                        implementation(projects.kmpApp.core)
                    }
                }
            }
            moduleSyncSource {
                targetProjectPath = "../../harmony-app/shared-bridge"
            }
            """.trimIndent()
        )
        write(
            base,
            "harmony-app/shared-bridge/build.gradle.kts",
            """
            plugins {
                id("io.github.free-appstore.kmp-module-sync.ohos-target")
            }
            kotlin {
                sourceSets {
                    commonMain.dependencies {
                        implementation(projects.coreBridge)
                        implementation(project(":base-bridge"))
                    }
                    nativeMain.dependencies {
                        implementation(projects.coreBridge)
                    }
                }
            }
            moduleSyncOhosTarget {
                sourceProjectPath = "../../kmp-app/shared"
            }
            """.trimIndent()
        )

        val modules = SyncModuleScanner.scan(project)
        val source = modules.single { SyncGradlePlugin.SOURCE in it.plugins }
        val target = modules.single { SyncGradlePlugin.OHOS_TARGET in it.plugins }
        assertEquals(
            listOf("kmp-app/core", "kmp-app/base"),
            source.localDependencies.map { it.moduleName }
        )
        assertEquals(
            listOf("harmony-app/core-bridge", "harmony-app/base-bridge"),
            target.localDependencies.map { it.moduleName }
        )

        val pair = SyncModulePairing.pair(modules).single()
        assertTrue(pair.dependencyGroups.isEmpty())
        assertEquals("kmp-app/core", pair.source?.localDependencies?.first()?.moduleName)
        assertEquals(
            base.resolve("kmp-app/core").toAbsolutePath().normalize().toString(),
            pair.source?.localDependencies?.first()?.directoryPath
        )
        assertEquals("harmony-app/core-bridge", pair.target?.localDependencies?.first()?.moduleName)
        assertEquals(
            base.resolve("harmony-app/core-bridge").toAbsolutePath().normalize().toString(),
            pair.target?.localDependencies?.first()?.directoryPath
        )
        assertEquals("kmp-app/base", pair.source?.localDependencies?.get(1)?.moduleName)
        assertEquals("harmony-app/base-bridge", pair.target?.localDependencies?.get(1)?.moduleName)
        assertEquals(1, pair.source?.localNativeMainDependencies?.size)
        assertEquals(
            "harmony-app/core-bridge",
            pair.target?.localNativeMainDependencies?.single()?.moduleName
        )
    }

    private fun write(root: Path, relative: String, content: String) {
        val file = root.resolve(relative)
        Files.createDirectories(file.parent)
        Files.writeString(file, content)
        val virtualFile = LocalFileSystem.getInstance().refreshAndFindFileByPath(file.toString()) ?: return
        ApplicationManager.getApplication().runWriteAction {
            VfsUtil.saveText(virtualFile, content)
        }
    }
}
