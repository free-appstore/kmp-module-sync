package io.github.free_appstore.kmp_module_sync.idea.wizard

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermission

class TemplateProjectGeneratorTest {

    @Test
    fun `replaces placeholders expands package path and uses all ohos targets`() {
        val root = Files.createTempDirectory("kmp-gen-test-")
        val template = root.resolve("template")
        val target = root.resolve("out")
        createTemplate(template)
        val config = baseConfig(
            projectName = "my-app",
            packageName = "com.acme.demo",
            includeAndroid = false,
            includeIos = true,
            includeDesktop = false,
            includeWeb = false,
            includeServer = false,
            includeTests = false,
            createGitRepository = false
        )

        TemplateProjectGenerator.generateFromTemplate(template, target, config)

        val settings = read(target.resolve("settings.gradle.kts"))
        assertTrue(settings.contains("rootProject.name = \"my-app\""))
        assertTrue(settings.contains("includeBuild(\"harmony-app\")"))
        assertTrue(settings.contains("include(\":kmp-app:shared\")"))
        assertTrue(settings.contains("include(\":core\")"))
        assertFalse(settings.contains("androidApp"))
        assertFalse(settings.contains("desktopApp"))
        assertFalse(settings.contains("webApp"))
        assertFalse(settings.contains(":server"))

        assertFalse(Files.exists(target.resolve("kmp-app/shared/src/desktopMain")))
        assertFalse(Files.exists(target.resolve("kmp-app/shared/src/desktopTest")))
        val rootBuild = read(target.resolve("build.gradle.kts"))
        assertFalse(rootBuild.contains("alias(libs.plugins.androidApplication)"))
        assertFalse(rootBuild.contains("alias(libs.plugins.androidMultiplatformLibrary)"))
        assertFalse(rootBuild.contains("alias(libs.plugins.kotlinJvm)"))
        assertFalse(rootBuild.contains("alias(libs.plugins.kotlin.serialization)"))
        assertFalse(rootBuild.contains("alias(libs.plugins.ktor)"))
        assertFalse(rootBuild.contains("alias(libs.plugins.kotlin.spring)"))
        assertFalse(rootBuild.contains("alias(libs.plugins.springframework.boot)"))
        assertTrue(rootBuild.contains("alias(libs.plugins.composeMultiplatform)"))
        assertTrue(rootBuild.contains("alias(libs.plugins.composeCompiler)"))
        assertTrue(rootBuild.contains("alias(libs.plugins.kotlinMultiplatform)"))
        assertTrue(rootBuild.contains("alias(libs.plugins.source)"))

        val catalog = read(target.resolve("gradle/libs.versions.toml"))
        assertFalse(hasCatalogEntry(catalog, "androidApplication"))
        assertFalse(hasCatalogEntry(catalog, "androidMultiplatformLibrary"))
        assertFalse(hasCatalogEntry(catalog, "agp"))
        assertFalse(hasCatalogEntry(catalog, "androidx-activity"))
        assertFalse(hasCatalogEntry(catalog, "androidx-activity-compose"))
        assertFalse(hasCatalogEntry(catalog, "androidx-testRunner"))
        assertFalse(hasCatalogEntry(catalog, "compose-uiTooling"))
        assertFalse(hasCatalogEntry(catalog, "compose-uiToolingPreview"))
        assertFalse(hasCatalogEntry(catalog, "kotlin-wrappers"))
        assertFalse(hasCatalogEntry(catalog, "wrappers-browser"))
        assertFalse(hasCatalogEntry(catalog, "ktor"))
        assertFalse(hasCatalogEntry(catalog, "ktor-serverCore"))
        assertFalse(hasCatalogEntry(catalog, "spring-boot"))
        assertFalse(hasCatalogEntry(catalog, "spring-boot-starter-webmvc"))
        assertFalse(hasCatalogEntry(catalog, "kotlin-spring"))
        assertFalse(hasCatalogEntry(catalog, "springframework-boot"))
        assertFalse(hasCatalogEntry(catalog, "kotlin-serialization"))
        assertFalse(hasCatalogEntry(catalog, "unused-version"))
        assertFalse(hasCatalogEntry(catalog, "unused-lib"))
        assertFalse(hasCatalogEntry(catalog, "unused-plugin"))
        assertFalse(hasCatalogEntry(catalog, "compose-bundle"))
        assertTrue(hasCatalogEntry(catalog, "composeMultiplatform"))
        assertTrue(hasCatalogEntry(catalog, "compose-runtime"))
        assertFalse(hasCatalogEntry(catalog, "compose-ui"))
        assertTrue(hasCatalogEntry(catalog, "kotlin"))
        assertFalse(hasCatalogEntry(catalog, "kotlin-test"))
        assertFalse(hasCatalogEntry(catalog, "kotlin-test-junit"))
        assertFalse(hasCatalogEntry(catalog, "kotlin-test-junit5"))
        assertFalse(hasCatalogEntry(catalog, "ktor-serverTestHost"))
        assertFalse(hasCatalogEntry(catalog, "spring-boot-starter-webmvc-test"))
        assertFalse(hasCatalogEntry(catalog, "junit-platform-launcher"))
        assertTrue(hasCatalogEntry(catalog, "kotlinMultiplatform"))
        assertTrue(hasCatalogEntry(catalog, "source"))
        val harmonyCatalog = read(target.resolve("harmony-app/gradle/libs.versions.toml"))
        assertTrue(hasCatalogEntry(harmonyCatalog, "unused-ohos-version"))
        assertTrue(hasCatalogEntry(harmonyCatalog, "unused-ohos-lib"))

        assertFalse(read(target.resolve("core/build.gradle.kts")).contains("commonTest"))
        val sharedBuild = read(target.resolve("kmp-app/shared/build.gradle.kts"))
        assertFalse(sharedBuild.contains("commonTest"))
        assertFalse(sharedBuild.contains("withHostTest"))
        assertFalse(sharedBuild.contains("withDeviceTestBuilder"))
        assertFalse(sharedBuild.contains("androidDeviceTest"))
        assertFalse(read(target.resolve("harmony-app/shared-bridge/build.gradle.kts")).contains("commonTest"))
        assertFalse(read(target.resolve("harmony-app/core-bridge/build.gradle.kts")).contains("commonTest"))
        assertFalse(Files.exists(target.resolve("harmony-app/harmonyApp/entry/src/test")))
        assertFalse(Files.exists(target.resolve("harmony-app/harmonyApp/entry/src/ohosTest")))

        val appFile = target.resolve("kmp-app/shared/src/commonMain/kotlin/com/acme/demo/App.kt")
        assertTrue(Files.isRegularFile(appFile))
        assertFalse(Files.exists(target.resolve("kmp-app/shared/src/commonMain/kotlin/{{PROJECT_ID_PATH}}")))
        assertFalse(Files.exists(target.resolve("kmp-app/shared/src/commonMain/kotlin/com.acme.demo")))
        val appText = read(appFile)
        assertTrue(appText.contains("package com.acme.demo"))
        assertTrue(appText.contains("path = \"com/acme/demo\""))
        assertTrue(appText.contains("name = \"my-app\""))

        val renamedFile = target.resolve(
            "kmp-app/shared/src/commonMain/resources/my-app-com.acme.demo.txt"
        )
        assertTrue(Files.isRegularFile(renamedFile))
        assertTrue(read(renamedFile).contains("my-app"))
        assertTrue(read(renamedFile).contains("com.acme.demo"))

        val bridge = read(target.resolve("harmony-app/shared-bridge/build.gradle.kts"))
        assertTrue(bridge.contains("listOf(ohosArm64(), ohosX64())"))
        val coreBridge = read(target.resolve("harmony-app/core-bridge/build.gradle.kts"))
        assertTrue(coreBridge.contains("listOf(ohosArm64(), ohosX64())"))
        val buildProfile = read(target.resolve("harmony-app/harmonyApp/entry/build-profile.json5"))
        assertTrue(buildProfile.contains("\"abiFilters\": [\"arm64-v8a\", \"x86_64\"]"))
        assertFalse(Files.exists(target.resolve("local.properties")))

        val binary = target.resolve("gradle/wrapper/gradle-wrapper.jar")
        assertArrayEquals(binaryTemplateBytes(), Files.readAllBytes(binary))
        val binaryNoNul = target.resolve("gradle/wrapper/icon.bin")
        assertArrayEquals(binaryTemplateNoNulBytes(), Files.readAllBytes(binaryNoNul))
        assertNoPlaceholderLeft(target)
        assertBraceBalancedGradleFiles(target)
    }

    @Test
    fun `keeps all platforms and all web targets`() {
        val root = Files.createTempDirectory("kmp-gen-test-")
        val template = root.resolve("template")
        val target = root.resolve("out")
        createTemplate(template)
        val config = baseConfig(
            projectName = "all-app",
            packageName = "org.test.all",
            includeAndroid = true,
            includeIos = true,
            includeDesktop = true,
            includeWeb = true,
            includeServer = true,
            includeTests = true,
            createGitRepository = false
        )

        TemplateProjectGenerator.generateFromTemplate(template, target, config)

        assertDirectoryExists(target, "kmp-app/androidApp")
        assertDirectoryExists(target, "kmp-app/iosApp")
        assertDirectoryExists(target, "kmp-app/desktopApp")
        assertDirectoryExists(target, "kmp-app/webApp")
        assertDirectoryExists(target, "server/ktor-app")
        assertFalse(Files.exists(target.resolve("server/spring-boot-app")))
        assertDirectoryExists(target, "kmp-app/shared/src/commonTest")
        assertDirectoryExists(target, "kmp-app/shared/src/desktopMain")
        assertDirectoryExists(target, "kmp-app/shared/src/desktopTest")
        assertDirectoryExists(target, "kmp-app/shared/src/jsMain")
        assertDirectoryExists(target, "kmp-app/shared/src/wasmJsMain")
        assertDirectoryExists(target, "kmp-app/shared/src/ohosTest")
        assertDirectoryExists(target, "kmp-app/shared/src/webTest")
        assertDirectoryExists(target, "server/ktor-app/src/test")

        val shared = read(target.resolve("kmp-app/shared/build.gradle.kts"))
        assertTrue(shared.contains("wasmJs {"))
        assertTrue(Regex("""(?m)^[ \t]*js\s*\{""").containsMatchIn(shared))
        assertTrue(shared.contains("jsMain.dependencies"))
        assertTrue(shared.contains("android {"))
        assertTrue(shared.contains("androidMain.dependencies"))
        assertTrue(shared.contains("listOf("))

        val core = read(target.resolve("core/build.gradle.kts"))
        assertTrue(core.contains("iosArm64()"))
        assertTrue(core.contains("iosSimulatorArm64()"))
        assertTrue(core.contains("jvm(\"desktop\")"))
        assertTrue(core.contains("wasmJs {"))
        assertTrue(Regex("""(?m)^[ \t]*js\s*\{""").containsMatchIn(core))
        assertTrue(core.contains("android {"))

        val web = read(target.resolve("kmp-app/webApp/build.gradle.kts"))
        assertTrue(web.contains("wasmJs {"))
        assertTrue(Regex("""(?m)^[ \t]*js\s*\{""").containsMatchIn(web))
        assertTrue(web.contains("import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl"))

        val bridge = read(target.resolve("harmony-app/shared-bridge/build.gradle.kts"))
        assertTrue(bridge.contains("listOf(ohosArm64(), ohosX64())"))
        val profile = read(target.resolve("harmony-app/harmonyApp/entry/build-profile.json5"))
        assertTrue(profile.contains("\"abiFilters\": [\"arm64-v8a\", \"x86_64\"]"))

        val localProperties = read(target.resolve("local.properties"))
        assertValidLocalProperties(localProperties)

        val settings = read(target.resolve("settings.gradle.kts"))
        assertTrue(settings.contains("include(\":server:ktor-app\")"))
        assertFalse(settings.contains("include(\":server:spring-boot-app\")"))
        assertFalse(settings.contains("include(\":server\")"))

        val rootBuild = read(target.resolve("build.gradle.kts"))
        assertTrue(rootBuild.contains("alias(libs.plugins.androidApplication) apply false"))
        assertTrue(rootBuild.contains("alias(libs.plugins.kotlinJvm) apply false"))
        assertTrue(rootBuild.contains("alias(libs.plugins.kotlin.serialization)"))
        assertTrue(rootBuild.contains("alias(libs.plugins.ktor) apply false"))
        assertTrue(rootBuild.contains("alias(libs.plugins.source)"))
        assertFalse(rootBuild.contains("alias(libs.plugins.kotlin.spring)"))
        assertFalse(rootBuild.contains("alias(libs.plugins.springframework.boot)"))

        val catalog = read(target.resolve("gradle/libs.versions.toml"))
        assertTrue(hasCatalogEntry(catalog, "androidApplication"))
        assertTrue(hasCatalogEntry(catalog, "agp"))
        assertTrue(hasCatalogEntry(catalog, "androidx-activity-compose"))
        assertTrue(hasCatalogEntry(catalog, "androidx-testRunner"))
        assertTrue(hasCatalogEntry(catalog, "kotlin-wrappers"))
        assertTrue(hasCatalogEntry(catalog, "wrappers-browser"))
        assertTrue(hasCatalogEntry(catalog, "ktor"))
        assertTrue(hasCatalogEntry(catalog, "ktor-serverCore"))
        assertTrue(hasCatalogEntry(catalog, "ktor-serverTestHost"))
        assertTrue(hasCatalogEntry(catalog, "kotlin-test"))
        assertTrue(hasCatalogEntry(catalog, "kotlin-test-junit"))
        assertFalse(hasCatalogEntry(catalog, "spring-boot"))
        assertFalse(hasCatalogEntry(catalog, "spring-boot-starter-webmvc"))
        assertFalse(hasCatalogEntry(catalog, "spring-boot-starter-webmvc-test"))
        assertFalse(hasCatalogEntry(catalog, "kotlin-test-junit5"))
        assertFalse(hasCatalogEntry(catalog, "junit-platform-launcher"))
        assertFalse(hasCatalogEntry(catalog, "kotlin-spring"))
        assertFalse(hasCatalogEntry(catalog, "springframework-boot"))
        assertTrue(hasCatalogEntry(catalog, "kotlin-serialization"))
        assertFalse(hasCatalogEntry(catalog, "unused-version"))
        assertFalse(hasCatalogEntry(catalog, "unused-lib"))
        assertFalse(hasCatalogEntry(catalog, "unused-plugin"))
        assertFalse(hasCatalogEntry(catalog, "compose-bundle"))
        val harmonyCatalog = read(target.resolve("harmony-app/gradle/libs.versions.toml"))
        assertTrue(hasCatalogEntry(harmonyCatalog, "unused-ohos-version"))
        assertTrue(hasCatalogEntry(harmonyCatalog, "unused-ohos-lib"))
        assertNoPlaceholderLeft(target)
        assertBraceBalancedGradleFiles(target)
    }

    @Test
    fun `android without tests removes device test dependencies while keeping android`() {
        val root = Files.createTempDirectory("kmp-gen-android-no-tests-")
        val template = root.resolve("template")
        val target = root.resolve("out")
        createTemplate(template)
        val config = baseConfig(
            projectName = "android-app",
            packageName = "com.android.app",
            includeAndroid = true,
            includeIos = false,
            includeDesktop = false,
            includeWeb = false,
            includeServer = false,
            includeTests = false,
            createGitRepository = false
        )

        TemplateProjectGenerator.generateFromTemplate(template, target, config)

        assertDirectoryExists(target, "kmp-app/androidApp")
        val shared = read(target.resolve("kmp-app/shared/build.gradle.kts"))
        assertTrue(shared.contains("android {"))
        assertTrue(shared.contains("androidMain.dependencies"))
        assertTrue(shared.contains("androidRuntimeClasspath"))
        assertFalse(shared.contains("commonTest"))
        assertFalse(shared.contains("withHostTest"))
        assertFalse(shared.contains("withDeviceTestBuilder"))
        assertFalse(shared.contains("androidDeviceTest"))
        assertFalse(shared.contains("androidx.testRunner"))

        val catalog = read(target.resolve("gradle/libs.versions.toml"))
        assertTrue(hasCatalogEntry(catalog, "androidApplication"))
        assertTrue(hasCatalogEntry(catalog, "androidMultiplatformLibrary"))
        assertFalse(hasCatalogEntry(catalog, "androidx-testRunner"))

        assertNoPlaceholderLeft(target)
        assertBraceBalancedGradleFiles(target)
        deleteRecursively(root)
    }

    @Test
    fun `replaces selected agp version placeholder`() {
        val root = Files.createTempDirectory("kmp-gen-agp-")
        val template = root.resolve("template")
        val target = root.resolve("out")
        createTemplate(template)
        val config = baseConfig(
            projectName = "agp-app",
            packageName = "com.agp.app",
            includeAndroid = true,
            includeIos = false,
            includeDesktop = false,
            includeWeb = false,
            includeServer = false,
            includeTests = false,
            createGitRepository = false,
            agpVersion = "9.4.1"
        )

        TemplateProjectGenerator.generateFromTemplate(template, target, config)

        val catalog = read(target.resolve("gradle/libs.versions.toml"))
        assertTrue(catalog.contains("agp = \"9.4.1\""))
        assertFalse(catalog.contains("{{AGP_VERSION}}"))
        assertNoPlaceholderLeft(target)
        deleteRecursively(root)
    }

    @Test
    fun `replaces selected android sdk placeholders`() {
        val root = Files.createTempDirectory("kmp-gen-android-sdk-")
        val template = root.resolve("template")
        val target = root.resolve("out")
        createTemplate(template)
        val config = baseConfig(
            projectName = "sdk-app",
            packageName = "com.sdk.app",
            includeAndroid = true,
            includeIos = false,
            includeDesktop = false,
            includeWeb = false,
            includeServer = false,
            includeTests = false,
            createGitRepository = false,
            androidMinSdk = "30",
            androidCompileSdk = "36",
            androidCompileSdkMinor = "1"
        )

        TemplateProjectGenerator.generateFromTemplate(template, target, config)

        val catalog = read(target.resolve("gradle/libs.versions.toml"))
        assertTrue(catalog.contains("android-minSdk = \"30\""))
        assertTrue(catalog.contains("android-compileSdk = \"36\""))
        assertTrue(catalog.contains("android-compileSdkMinor = \"1\""))
        assertFalse(catalog.contains("{{ANDROID_"))
        assertNoPlaceholderLeft(target)
        deleteRecursively(root)
    }

    @Test
    fun `web enabled keeps all web targets and removed platforms clean up build files`() {
        val root = Files.createTempDirectory("kmp-gen-test-")
        val template = root.resolve("template")
        val target = root.resolve("out")
        createTemplate(template)
        val config = baseConfig(
            projectName = "js-app",
            packageName = "io.js.app",
            includeAndroid = false,
            includeIos = false,
            includeDesktop = false,
            includeWeb = true,
            includeServer = false,
            includeTests = false,
            createGitRepository = false
        )

        TemplateProjectGenerator.generateFromTemplate(template, target, config)

        assertFalse(Files.exists(target.resolve("kmp-app/androidApp")))
        assertFalse(Files.exists(target.resolve("kmp-app/iosApp")))
        assertFalse(Files.exists(target.resolve("kmp-app/desktopApp")))
        assertFalse(Files.exists(target.resolve("server")))
        assertDirectoryExists(target, "kmp-app/webApp")
        assertDirectoryExists(target, "kmp-app/shared/src/jsMain")
        assertDirectoryExists(target, "kmp-app/shared/src/wasmJsMain")
        assertFalse(Files.exists(target.resolve("kmp-app/shared/src/androidMain")))
        assertFalse(Files.exists(target.resolve("kmp-app/shared/src/iosMain")))
        assertFalse(Files.exists(target.resolve("kmp-app/shared/src/desktopMain")))
        assertFalse(Files.exists(target.resolve("kmp-app/shared/src/desktopTest")))
        assertFalse(Files.exists(target.resolve("kmp-app/shared/src/jvmMain")))
        assertFalse(Files.exists(target.resolve("kmp-app/shared/src/commonTest")))
        assertFalse(Files.exists(target.resolve("kmp-app/shared/src/ohosTest")))
        assertFalse(Files.exists(target.resolve("kmp-app/shared/src/webTest")))
        assertFalse(Files.exists(target.resolve("server/src/test")))

        val settings = read(target.resolve("settings.gradle.kts"))
        assertFalse(settings.contains("androidApp"))
        assertFalse(settings.contains("desktopApp"))
        assertFalse(settings.contains(":server"))
        assertTrue(settings.contains("webApp"))
        assertTrue(settings.contains("includeBuild(\"harmony-app\")"))

        val rootBuild = read(target.resolve("build.gradle.kts"))
        assertFalse(rootBuild.contains("androidApplication"))
        assertFalse(rootBuild.contains("androidMultiplatformLibrary"))
        assertFalse(rootBuild.contains("kotlinJvm"))
        assertFalse(rootBuild.contains("ktor"))
        assertFalse(rootBuild.contains("kotlin.serialization"))
        assertFalse(rootBuild.contains("kotlin.spring"))
        assertFalse(rootBuild.contains("springframework.boot"))
        assertTrue(rootBuild.contains("alias(libs.plugins.composeMultiplatform)"))
        assertTrue(rootBuild.contains("alias(libs.plugins.source)"))

        val shared = read(target.resolve("kmp-app/shared/build.gradle.kts"))
        assertFalse(shared.contains("android {"))
        assertFalse(shared.contains("androidMain.dependencies"))
        assertFalse(shared.contains("androidDeviceTest"))
        assertFalse(shared.contains("androidRuntimeClasspath"))
        assertFalse(shared.contains("androidMultiplatformLibrary"))
        assertFalse(shared.contains("listOf("))
        assertFalse(shared.contains("iosArm64"))
        assertFalse(shared.contains("jvm("))
        assertTrue(shared.contains("js {"))
        assertTrue(shared.contains("jsMain.dependencies"))
        assertTrue(Regex("""(?m)^[ \t]*wasmJs\s*\{""").containsMatchIn(shared))
        assertTrue(shared.contains("ExperimentalWasmDsl"))

        val core = read(target.resolve("core/build.gradle.kts"))
        assertFalse(core.contains("android {"))
        assertFalse(core.contains("androidMultiplatformLibrary"))
        assertFalse(core.contains("iosArm64"))
        assertFalse(core.contains("jvm("))
        assertTrue(core.contains("js {"))
        assertTrue(Regex("""(?m)^[ \t]*wasmJs\s*\{""").containsMatchIn(core))
        assertTrue(core.contains("ExperimentalWasmDsl"))

        val web = read(target.resolve("kmp-app/webApp/build.gradle.kts"))
        assertTrue(web.contains("js {"))
        assertTrue(Regex("""(?m)^[ \t]*wasmJs\s*\{""").containsMatchIn(web))
        assertTrue(web.contains("ExperimentalWasmDsl"))

        val bridge = read(target.resolve("harmony-app/shared-bridge/build.gradle.kts"))
        assertTrue(bridge.contains("listOf(ohosArm64(), ohosX64())"))
        val profile = read(target.resolve("harmony-app/harmonyApp/entry/build-profile.json5"))
        assertTrue(profile.contains("\"abiFilters\": [\"arm64-v8a\", \"x86_64\"]"))
        assertFalse(Files.exists(target.resolve("local.properties")))

        assertNoPlaceholderLeft(target)
        assertBraceBalancedGradleFiles(target)
    }

    @Test
    fun `matrix of platform combinations keeps outputs consistent`() {
        var checked = 0
        for (mask in 0 until 32) {
            val includeAndroid = mask and 1 != 0
            val includeIos = mask and 2 != 0
            val includeDesktop = mask and 4 != 0
            val includeWeb = mask and 8 != 0
            val includeServer = mask and 16 != 0
            val includeTests = mask and 1 != 0
            val serverFrameworks = if (includeServer) listOf("Ktor", "Spring Boot") else listOf("Ktor")
            for (serverFramework in serverFrameworks) {
                val springBoot = serverFramework == "Spring Boot"
                checked++
                val root = Files.createTempDirectory("kmp-matrix-$mask-")
                val template = root.resolve("template")
                val target = root.resolve("out")
                createTemplate(template)
                val config = baseConfig(
                    projectName = "matrix-$mask",
                    packageName = "com.matrix.p$mask",
                    includeAndroid = includeAndroid,
                    includeIos = includeIos,
                    includeDesktop = includeDesktop,
                    includeWeb = includeWeb,
                    includeServer = includeServer,
                    includeTests = includeTests,
                    createGitRepository = false,
                    serverFramework = serverFramework
                )

                TemplateProjectGenerator.generateFromTemplate(template, target, config)

                val prefix = "mask=$mask server=$serverFramework"
                val settings = read(target.resolve("settings.gradle.kts"))
                assertEquals(prefix, includeAndroid, settings.contains(":kmp-app:androidApp"))
                assertEquals(prefix, includeDesktop, settings.contains(":kmp-app:desktopApp"))
                assertEquals(prefix, includeWeb, settings.contains(":kmp-app:webApp"))
                assertEquals(prefix, includeServer, settings.contains(":server"))
                assertFalse(prefix, settings.contains("include(\":server\")"))
                assertTrue(prefix, settings.contains(":kmp-app:shared"))
                assertTrue(prefix, settings.contains(":core"))
                val selectedServer = if (springBoot) "server/spring-boot-app" else "server/ktor-app"
                val unselectedServer = if (springBoot) "server/ktor-app" else "server/spring-boot-app"
                val selectedServerInclude = if (springBoot) {
                    "include(\":server:spring-boot-app\")"
                } else {
                    "include(\":server:ktor-app\")"
                }
                val unselectedServerInclude = if (springBoot) {
                    "include(\":server:ktor-app\")"
                } else {
                    "include(\":server:spring-boot-app\")"
                }
                if (includeServer) {
                    assertTrue(prefix, settings.contains(selectedServerInclude))
                    assertFalse(prefix, settings.contains(unselectedServerInclude))
                    assertTrue(prefix, Files.isDirectory(target.resolve(selectedServer)))
                    assertFalse(prefix, Files.exists(target.resolve(unselectedServer)))
                    assertEquals(
                        prefix,
                        includeTests,
                        Files.isDirectory(target.resolve(selectedServer).resolve("src/test"))
                    )
                    val selectedServerBuild = read(target.resolve(selectedServer).resolve("build.gradle.kts"))
                    assertEquals(prefix, includeTests, selectedServerBuild.contains("testImplementation"))
                    assertEquals(prefix, includeTests && springBoot, selectedServerBuild.contains("testRuntimeOnly"))
                    if (springBoot) {
                        assertEquals(prefix, includeTests, selectedServerBuild.contains("withType<Test>"))
                    }
                } else {
                    assertFalse(prefix, Files.exists(target.resolve("server")))
                }

                assertEquals(prefix, includeAndroid, Files.isDirectory(target.resolve("kmp-app/androidApp")))
                assertEquals(prefix, includeIos, Files.isDirectory(target.resolve("kmp-app/iosApp")))
                assertEquals(prefix, includeDesktop, Files.isDirectory(target.resolve("kmp-app/desktopApp")))
                assertEquals(prefix, includeWeb, Files.isDirectory(target.resolve("kmp-app/webApp")))
                assertTrue(prefix, Files.isDirectory(target.resolve("harmony-app")))
                val localPropertiesFile = target.resolve("local.properties")
                assertEquals(prefix, includeAndroid, Files.isRegularFile(localPropertiesFile))
                if (includeAndroid) {
                    assertValidLocalProperties(read(localPropertiesFile), prefix)
                }

                val sharedSrc = target.resolve("kmp-app/shared/src")
                assertEquals(prefix, includeAndroid, Files.isDirectory(sharedSrc.resolve("androidMain")))
                assertEquals(prefix, includeIos, Files.isDirectory(sharedSrc.resolve("iosMain")))
                assertEquals(prefix, includeDesktop, Files.isDirectory(sharedSrc.resolve("desktopMain")))
                assertEquals(
                    prefix,
                    includeDesktop && includeTests,
                    Files.isDirectory(sharedSrc.resolve("desktopTest"))
                )
                assertEquals(prefix, includeWeb, Files.isDirectory(sharedSrc.resolve("jsMain")))
                assertEquals(prefix, includeWeb, Files.isDirectory(sharedSrc.resolve("wasmJsMain")))
                assertTrue(prefix, Files.isDirectory(sharedSrc.resolve("ohosMain")))
                assertEquals(prefix, includeTests, Files.isDirectory(sharedSrc.resolve("commonTest")))

                val shared = read(target.resolve("kmp-app/shared/build.gradle.kts"))
                assertEquals(prefix, includeAndroid, shared.contains("android {"))
                assertEquals(prefix, includeAndroid, shared.contains("androidRuntimeClasspath"))
                assertEquals(prefix, includeIos, Regex("""(?m)^[ \t]*listOf\(\s*iosArm64\(\)""").containsMatchIn(shared))
                assertEquals(
                    prefix,
                    includeDesktop,
                    Regex("""(?m)^[ \t]*jvm\("desktop"\)\s*$""").containsMatchIn(shared)
                )
                assertEquals(prefix, includeWeb, Regex("""(?m)^[ \t]*js\s*\{""").containsMatchIn(shared))
                assertEquals(prefix, includeWeb, Regex("""(?m)^[ \t]*wasmJs\s*\{""").containsMatchIn(shared))
                assertEquals(prefix, includeWeb, shared.contains("ExperimentalWasmDsl"))
                assertEquals(prefix, includeTests, shared.contains("commonTest"))
                assertEquals(prefix, includeAndroid && includeTests, shared.contains("withHostTest"))
                assertEquals(prefix, includeAndroid && includeTests, shared.contains("withDeviceTestBuilder"))
                assertEquals(prefix, includeAndroid && includeTests, shared.contains("androidDeviceTest"))
                assertEquals(prefix, includeAndroid && includeTests, shared.contains(".configure"))

                val core = read(target.resolve("core/build.gradle.kts"))
                assertEquals(prefix, includeAndroid, core.contains("android {"))
                assertEquals(prefix, includeIos, core.contains("iosArm64()"))
                assertEquals(
                    prefix,
                    includeDesktop,
                    Regex("""(?m)^[ \t]*jvm\("desktop"\)\s*$""").containsMatchIn(core)
                )
                assertEquals(prefix, includeWeb, Regex("""(?m)^[ \t]*js\s*\{""").containsMatchIn(core))
                assertEquals(prefix, includeWeb, Regex("""(?m)^[ \t]*wasmJs\s*\{""").containsMatchIn(core))
                assertEquals(prefix, includeWeb, core.contains("ExperimentalWasmDsl"))
                assertEquals(prefix, includeTests, core.contains("commonTest"))
                assertEquals(prefix, includeAndroid && includeTests, core.contains("withHostTest"))

                if (includeWeb) {
                    val web = read(target.resolve("kmp-app/webApp/build.gradle.kts"))
                    assertTrue(prefix, Regex("""(?m)^[ \t]*js\s*\{""").containsMatchIn(web))
                    assertTrue(prefix, Regex("""(?m)^[ \t]*wasmJs\s*\{""").containsMatchIn(web))
                }

                val bridge = read(target.resolve("harmony-app/shared-bridge/build.gradle.kts"))
                assertTrue(prefix, bridge.contains("listOf(ohosArm64(), ohosX64())"))
                assertEquals(prefix, includeTests, bridge.contains("commonTest"))
                val coreBridge = read(target.resolve("harmony-app/core-bridge/build.gradle.kts"))
                assertEquals(prefix, includeTests, coreBridge.contains("commonTest"))
                assertEquals(
                    prefix,
                    includeTests,
                    Files.isDirectory(target.resolve("harmony-app/harmonyApp/entry/src/ohosTest"))
                )
                assertEquals(
                    prefix,
                    includeTests,
                    Files.isDirectory(target.resolve("harmony-app/harmonyApp/entry/src/test"))
                )
                val profile = read(target.resolve("harmony-app/harmonyApp/entry/build-profile.json5"))
                assertTrue(prefix, profile.contains("\"abiFilters\": [\"arm64-v8a\", \"x86_64\"]"))

                val rootBuild = read(target.resolve("build.gradle.kts"))
                assertEquals(prefix, includeAndroid, rootBuild.contains("alias(libs.plugins.androidApplication)"))
                assertEquals(prefix, includeDesktop || includeServer, rootBuild.contains("alias(libs.plugins.kotlinJvm)"))
                assertEquals(prefix, includeServer, rootBuild.contains("alias(libs.plugins.kotlin.serialization)"))
                assertEquals(
                    prefix,
                    includeServer && !springBoot,
                    rootBuild.contains("alias(libs.plugins.ktor)")
                )
                assertEquals(
                    prefix,
                    includeServer && springBoot,
                    rootBuild.contains("alias(libs.plugins.kotlin.spring)")
                )
                assertEquals(
                    prefix,
                    includeServer && springBoot,
                    rootBuild.contains("alias(libs.plugins.springframework.boot)")
                )
                assertTrue(prefix, rootBuild.contains("alias(libs.plugins.composeMultiplatform)"))
                assertTrue(prefix, rootBuild.contains("alias(libs.plugins.source)"))

                val catalog = read(target.resolve("gradle/libs.versions.toml"))
                assertEquals(prefix, includeAndroid, hasCatalogEntry(catalog, "androidApplication"))
                assertEquals(prefix, includeAndroid, hasCatalogEntry(catalog, "androidMultiplatformLibrary"))
                assertEquals(prefix, includeAndroid, hasCatalogEntry(catalog, "agp"))
                assertEquals(prefix, includeAndroid, hasCatalogEntry(catalog, "androidx-activity-compose"))
                assertEquals(prefix, includeAndroid && includeTests, hasCatalogEntry(catalog, "androidx-testRunner"))
                assertEquals(prefix, includeAndroid, hasCatalogEntry(catalog, "compose-uiTooling"))
                assertEquals(prefix, includeAndroid, hasCatalogEntry(catalog, "compose-uiToolingPreview"))
                assertEquals(prefix, includeWeb, hasCatalogEntry(catalog, "kotlin-wrappers"))
                assertEquals(prefix, includeWeb, hasCatalogEntry(catalog, "wrappers-browser"))
                assertEquals(prefix, includeWeb, hasCatalogEntry(catalog, "compose-ui"))
                assertEquals(prefix, includeServer && !springBoot, hasCatalogEntry(catalog, "ktor"))
                assertEquals(prefix, includeServer && !springBoot, hasCatalogEntry(catalog, "ktor-serverCore"))
                assertEquals(prefix, includeServer && springBoot, hasCatalogEntry(catalog, "spring-boot"))
                assertEquals(prefix, includeServer && springBoot, hasCatalogEntry(catalog, "spring-boot-starter-webmvc"))
                assertEquals(prefix, includeServer && springBoot, hasCatalogEntry(catalog, "kotlin-spring"))
                assertEquals(prefix, includeServer && springBoot, hasCatalogEntry(catalog, "springframework-boot"))
                assertEquals(prefix, includeServer, hasCatalogEntry(catalog, "kotlin-serialization"))
                assertTrue(prefix, hasCatalogEntry(catalog, "source"))
                assertTrue(prefix, hasCatalogEntry(catalog, "kmpModuleSync"))
                assertEquals(
                    prefix,
                    includeTests && includeServer && !springBoot,
                    hasCatalogEntry(catalog, "ktor-serverTestHost")
                )
                assertEquals(
                    prefix,
                    includeTests && includeServer && !springBoot,
                    hasCatalogEntry(catalog, "kotlin-test-junit")
                )
                assertEquals(
                    prefix,
                    includeTests && includeServer && springBoot,
                    hasCatalogEntry(catalog, "spring-boot-starter-webmvc-test")
                )
                assertEquals(
                    prefix,
                    includeTests && includeServer && springBoot,
                    hasCatalogEntry(catalog, "kotlin-test-junit5")
                )
                assertEquals(
                    prefix,
                    includeTests && includeServer && springBoot,
                    hasCatalogEntry(catalog, "junit-platform-launcher")
                )
                assertTrue(prefix, hasCatalogEntry(catalog, "compose-runtime"))
                assertEquals(prefix, includeTests, hasCatalogEntry(catalog, "kotlin-test"))
                assertFalse(prefix, hasCatalogEntry(catalog, "unused-version"))
                assertFalse(prefix, hasCatalogEntry(catalog, "unused-lib"))
                assertFalse(prefix, hasCatalogEntry(catalog, "unused-plugin"))
                assertFalse(prefix, hasCatalogEntry(catalog, "compose-bundle"))
                val harmonyCatalog = read(target.resolve("harmony-app/gradle/libs.versions.toml"))
                assertTrue(prefix, hasCatalogEntry(harmonyCatalog, "unused-ohos-version"))
                assertTrue(prefix, hasCatalogEntry(harmonyCatalog, "unused-ohos-lib"))

                val app = read(target.resolve("kmp-app/shared/src/commonMain/kotlin/com/matrix/p$mask/App.kt"))
                assertTrue(prefix, app.contains("package com.matrix.p$mask"))
                assertTrue(prefix, app.contains("path = \"com/matrix/p$mask\""))
                assertTrue(prefix, app.contains("name = \"matrix-$mask\""))

                assertNoPlaceholderLeft(target, prefix)
                assertBraceBalancedGradleFiles(target, prefix)
                deleteRecursively(root)
            }
        }
        assertEquals(48, checked)
    }

    @Test
    fun `keeps only selected spring boot server module`() {
        val root = Files.createTempDirectory("kmp-gen-spring-")
        val template = root.resolve("template")
        val target = root.resolve("out")
        createTemplate(template)
        val config = baseConfig(
            projectName = "spring-app",
            packageName = "com.spring.app",
            includeAndroid = false,
            includeIos = false,
            includeDesktop = false,
            includeWeb = false,
            includeServer = true,
            includeTests = false,
            createGitRepository = false,
            serverFramework = "Spring Boot"
        )

        TemplateProjectGenerator.generateFromTemplate(template, target, config)

        assertDirectoryExists(target, "server/spring-boot-app")
        assertFalse(Files.exists(target.resolve("server/ktor-app")))
        assertFalse(Files.exists(target.resolve("server/spring-boot-app/src/test")))
        val settings = read(target.resolve("settings.gradle.kts"))
        assertTrue(settings.contains("include(\":server:spring-boot-app\")"))
        assertFalse(settings.contains("include(\":server:ktor-app\")"))
        assertFalse(settings.contains("include(\":server\")"))
        assertFalse(Files.exists(target.resolve("kmp-app/shared/src/desktopMain")))
        assertFalse(Files.exists(target.resolve("kmp-app/shared/src/desktopTest")))
        val rootBuild = read(target.resolve("build.gradle.kts"))
        assertTrue(rootBuild.contains("alias(libs.plugins.kotlinJvm)"))
        assertTrue(rootBuild.contains("alias(libs.plugins.kotlin.serialization)"))
        assertTrue(rootBuild.contains("alias(libs.plugins.kotlin.spring)"))
        assertTrue(rootBuild.contains("alias(libs.plugins.springframework.boot)"))
        assertFalse(rootBuild.contains("alias(libs.plugins.ktor)"))

        val catalog = read(target.resolve("gradle/libs.versions.toml"))
        assertTrue(hasCatalogEntry(catalog, "kotlin-serialization"))
        assertTrue(hasCatalogEntry(catalog, "spring-boot"))
        assertTrue(hasCatalogEntry(catalog, "spring-boot-starter-webmvc"))
        assertTrue(hasCatalogEntry(catalog, "kotlin-spring"))
        assertTrue(hasCatalogEntry(catalog, "springframework-boot"))
        assertFalse(hasCatalogEntry(catalog, "spring-boot-starter-webmvc-test"))
        assertFalse(hasCatalogEntry(catalog, "kotlin-test-junit5"))
        assertFalse(hasCatalogEntry(catalog, "junit-platform-launcher"))
        assertFalse(hasCatalogEntry(catalog, "kotlin-test"))
        assertFalse(hasCatalogEntry(catalog, "ktor"))
        assertFalse(hasCatalogEntry(catalog, "ktor-serverCore"))
        assertFalse(hasCatalogEntry(catalog, "ktor-serverTestHost"))
        assertFalse(hasCatalogEntry(catalog, "androidApplication"))
        assertFalse(hasCatalogEntry(catalog, "agp"))
        assertFalse(hasCatalogEntry(catalog, "wrappers-browser"))
        assertFalse(hasCatalogEntry(catalog, "unused-version"))
        assertFalse(hasCatalogEntry(catalog, "unused-lib"))
        assertFalse(hasCatalogEntry(catalog, "unused-plugin"))
        val harmonyCatalog = read(target.resolve("harmony-app/gradle/libs.versions.toml"))
        assertTrue(hasCatalogEntry(harmonyCatalog, "unused-ohos-version"))
        assertTrue(hasCatalogEntry(harmonyCatalog, "unused-ohos-lib"))
        assertNoPlaceholderLeft(target)
        assertBraceBalancedGradleFiles(target)
        deleteRecursively(root)
    }

    @Test
    fun `creates git repository only when requested`() {
        val root = Files.createTempDirectory("kmp-gen-git-")
        val template = root.resolve("template")
        createTemplate(template)
        val withGit = root.resolve("with-git")
        val withoutGit = root.resolve("without-git")
        val base = baseConfig(
            projectName = "git-app",
            packageName = "com.git.app",
            includeAndroid = true,
            includeIos = true,
            includeDesktop = false,
            includeWeb = false,
            includeServer = false,
            includeTests = false,
            createGitRepository = true
        )
        TemplateProjectGenerator.generateFromTemplate(template, withGit, base)
        createTemplate(root.resolve("template2"))
        TemplateProjectGenerator.generateFromTemplate(
            root.resolve("template2"),
            withoutGit,
            base.copy(createGitRepository = false)
        )
        assertTrue(Files.isDirectory(withGit.resolve(".git")))
        assertFalse(Files.exists(withoutGit.resolve(".git")))

        val (statusExit, status) = runGit("status", "--porcelain", directory = withGit)
        assertEquals(0, statusExit)
        assertTrue(status.isNotBlank())
        assertFalse(status.lineSequence().any { it.startsWith("??") })
        assertTrue(status.contains("settings.gradle.kts"))

        val (cachedExit, cachedFiles) = runGit("diff", "--cached", "--name-only", directory = withGit)
        assertEquals(0, cachedExit)
        assertTrue(cachedFiles.lines().any { it.trim() == "settings.gradle.kts" })
        assertTrue(cachedFiles.lines().any { it.trim() == "core/build.gradle.kts" })

        val (headExit, _) = runGit("rev-parse", "--verify", "HEAD", directory = withGit)
        assertNotEquals(0, headExit)
        deleteRecursively(root)
    }

    @Test
    fun `reports progress and uses expected template sources`() {
        val root = Files.createTempDirectory("kmp-gen-progress-")
        val template = root.resolve("template")
        val target = root.resolve("out")
        createTemplate(template)
        val progressEvents = mutableListOf<Pair<String, Double>>()
        val config = baseConfig(
            projectName = "progress-app",
            packageName = "com.progress.app",
            includeAndroid = true,
            includeIos = true,
            includeDesktop = false,
            includeWeb = false,
            includeServer = false,
            includeTests = false,
            createGitRepository = false
        )
        TemplateProjectGenerator.generateFromTemplate(template, target, config) { message, fraction ->
            progressEvents.add(message to fraction)
        }
        assertTrue(progressEvents.isNotEmpty())
        assertTrue(progressEvents.all { it.first.isNotBlank() })
        assertTrue(progressEvents.all { it.second in 0.0..1.0 })
        assertTrue(progressEvents.zipWithNext().all { (first, second) -> second.second >= first.second })
        assertEquals(1.0, progressEvents.last().second, 0.0)
        assertEquals("Github", TemplateSource.GITHUB.displayName)
        assertEquals("GitCode", TemplateSource.GIT_CODE.displayName)
        assertEquals(
            "https://github.com/free-appstore/kmp-ohos-multilib-starter.git",
            TemplateSource.GITHUB.repoUrl
        )
        assertEquals(
            "https://gitcode.com/free-appstore/kmp-ohos-multilib-starter.git",
            TemplateSource.GIT_CODE.repoUrl
        )
        assertEquals("idea-generator", TemplateSource.GITHUB.branch)
        assertEquals("idea-generator-dev", TemplateSource.GITHUB.devBranch)
        assertEquals("idea-generator", TemplateSource.GIT_CODE.branch)
        assertEquals("idea-generator-dev", TemplateSource.GIT_CODE.devBranch)
        assertEquals("idea-generator", TemplateSource.GITHUB.branchFor(false))
        assertEquals("idea-generator-dev", TemplateSource.GITHUB.branchFor(true))
        assertEquals(
            listOf("Github", "GitCode", "Github 测试版", "GitCode 测试版"),
            TemplateOption.entries.map { it.displayName }
        )
        assertEquals(TemplateSource.GITHUB, TemplateOption.GITHUB_TEST.source)
        assertTrue(TemplateOption.GITHUB_TEST.useDevBranch)
        assertEquals(TemplateSource.GIT_CODE, TemplateOption.GIT_CODE_TEST.source)
        assertTrue(TemplateOption.GIT_CODE_TEST.useDevBranch)
        assertEquals(TemplateOption.GITHUB, TemplateOption.fromDisplayName("Unknown"))
        deleteRecursively(root)
    }

    @Test
    fun `removes maven mirror repositories according to dependency source`() {
        val root = Files.createTempDirectory("kmp-gen-dependency-source-")
        val targets = mapOf(
            DependencySource.DEFAULT to root.resolve("default-out"),
            DependencySource.ALIYUN to root.resolve("aliyun-out"),
            DependencySource.TENCENT to root.resolve("tencent-out")
        )
        targets.forEach { (source, target) ->
            val template = root.resolve("template-${source.name}")
            createTemplate(template)
            val config = baseConfig(
                projectName = "mirror-app",
                packageName = "com.mirror.app",
                includeAndroid = true,
                includeIos = true,
                includeDesktop = false,
                includeWeb = false,
                includeServer = false,
                includeTests = false,
                createGitRepository = false,
                dependencySource = source
            )
            TemplateProjectGenerator.generateFromTemplate(template, target, config)
        }
        val aliyunHost = "maven.aliyun.com"
        val tencentHost = "mirrors.cloud.tencent.com"

        val aliyunComment = "// 阿里云"
        val tencentComment = "// 腾讯云"

        val defaultSettings = read(targets.getValue(DependencySource.DEFAULT).resolve("settings.gradle.kts"))
        assertFalse(defaultSettings.contains(aliyunHost))
        assertFalse(defaultSettings.contains(tencentHost))
        assertFalse(defaultSettings.contains(aliyunComment))
        assertFalse(defaultSettings.contains(tencentComment))

        val aliyunSettings = read(targets.getValue(DependencySource.ALIYUN).resolve("settings.gradle.kts"))
        assertTrue(aliyunSettings.contains(aliyunHost))
        assertFalse(aliyunSettings.contains(tencentHost))
        assertTrue(aliyunSettings.contains(aliyunComment))
        assertFalse(aliyunSettings.contains(tencentComment))

        val tencentSettings = read(targets.getValue(DependencySource.TENCENT).resolve("settings.gradle.kts"))
        assertFalse(tencentSettings.contains(aliyunHost))
        assertTrue(tencentSettings.contains(tencentHost))
        assertFalse(tencentSettings.contains(aliyunComment))
        assertTrue(tencentSettings.contains(tencentComment))
        deleteRecursively(root)
    }

    @Test
    fun `all platforms disabled still produces valid project files`() {
        val root = Files.createTempDirectory("kmp-gen-min-")
        val template = root.resolve("template")
        val target = root.resolve("out")
        createTemplate(template)
        val config = baseConfig(
            projectName = "only-ohos",
            packageName = "a.b",
            includeAndroid = false,
            includeIos = false,
            includeDesktop = false,
            includeWeb = false,
            includeServer = false,
            includeTests = false,
            createGitRepository = false
        )
        TemplateProjectGenerator.generateFromTemplate(template, target, config)
        assertDirectoryExists(target, "harmony-app")
        assertDirectoryExists(target, "core")
        assertDirectoryExists(target, "kmp-app/shared")
        val settings = read(target.resolve("settings.gradle.kts"))
        assertEquals(2, Regex("""(?m)^include\(""").findAll(settings).count())
        assertNoPlaceholderLeft(target)
        assertBraceBalancedGradleFiles(target)
        deleteRecursively(root)
    }

    private fun baseConfig(
        projectName: String,
        packageName: String,
        includeAndroid: Boolean,
        includeIos: Boolean,
        includeDesktop: Boolean,
        includeWeb: Boolean,
        includeServer: Boolean,
        includeTests: Boolean,
        createGitRepository: Boolean,
        dependencySource: DependencySource = DependencySource.DEFAULT,
        serverFramework: String = "Ktor",
        agpVersion: String = "9.1.1",
        androidMinSdk: String = "26",
        androidCompileSdk: String = "37",
        androidCompileSdkMinor: String = "0"
    ) = ProjectGenerationConfig(
        projectName = projectName,
        packageName = packageName,
        includeHarmonyOS = true,
        includeAndroid = includeAndroid,
        includeIos = includeIos,
        includeDesktop = includeDesktop,
        includeWeb = includeWeb,
        includeServer = includeServer,
        includeTests = includeTests,
        serverFramework = serverFramework,
        createGitRepository = createGitRepository,
        dependencySource = dependencySource,
        agpVersion = agpVersion,
        androidMinSdk = androidMinSdk,
        androidCompileSdk = androidCompileSdk,
        androidCompileSdkMinor = androidCompileSdkMinor
    )

    private fun createTemplate(root: Path) {
        write(
            root,
            "settings.gradle.kts",
            """
            |rootProject.name = "{{PROJECT_NAME}}"
            |
            |includeBuild("harmony-app")
            |
            |include(":kmp-app:androidApp")
            |include(":kmp-app:desktopApp")
            |include(":kmp-app:shared")
            |include(":kmp-app:webApp")
            |include(":core")
            |include(":server:ktor-app")
            |include(":server:spring-boot-app")
            |
            |pluginManagement {
            |    repositories {
            |        // 阿里云
            |        maven("https://maven.aliyun.com/repository/gradle-plugin")
            |        // 腾讯云
            |        maven("https://mirrors.cloud.tencent.com/nexus/repository/gradle-plugin")
            |    }
            |}
            |
            |dependencyResolutionManagement {
            |    repositories {
            |        // 阿里云
            |        maven("https://maven.aliyun.com/repository/public")
            |        // 腾讯云
            |        maven("https://mirrors.cloud.tencent.com/nexus/repository/maven-public")
            |    }
            |}
            |""".trimMargin()
        )
        write(
            root,
            "gradle/libs.versions.toml",
            """
            |[versions]
            |agp = "{{AGP_VERSION}}"
            |android-compileSdk = "{{ANDROID_COMPILE_SDK}}"
            |android-compileSdkMinor = "{{ANDROID_COMPILE_SDK_MINOR}}"
            |android-minSdk = "{{ANDROID_MIN_SDK}}"
            |androidx-activity = "1.13.0"
            |androidx-testRunner = "1.7.0"
            |composeMultiplatform = "1.12.0"
            |junit-platform-launcher = "6.1.3"
            |kmpModuleSync = "1.0.0-alpha01"
            |kotlin = "2.4.21"
            |kotlin-wrappers = "2026.12.2"
            |ktor = "3.6.1"
            |spring-boot = "4.2.1"
            |unused-version = "0.0.1"
            |
            |[libraries]
            |compose-runtime = { module = "org.jetbrains.compose.runtime:runtime", version.ref = "composeMultiplatform" }
            |compose-ui = { module = "org.jetbrains.compose.ui:ui", version.ref = "composeMultiplatform" }
            |compose-uiToolingPreview = { module = "org.jetbrains.compose.ui:ui-tooling-preview", version.ref = "composeMultiplatform" }
            |compose-uiTooling = { module = "org.jetbrains.compose.ui:ui-tooling", version.ref = "composeMultiplatform" }
            |androidx-activity-compose = { module = "androidx.activity:activity-compose", version.ref = "androidx-activity" }
            |androidx-testRunner = { module = "androidx.test:runner", version.ref = "androidx-testRunner" }
            |kotlin-test = { module = "org.jetbrains.kotlin:kotlin-test", version.ref = "kotlin" }
            |wrappers-browser = { module = "org.jetbrains.kotlin-wrappers:kotlin-browser", version.ref = "kotlin-wrappers" }
            |ktor-serverCore = { module = "io.ktor:ktor-server-core", version.ref = "ktor" }
            |ktor-serverTestHost = { module = "io.ktor:ktor-server-test-host", version.ref = "ktor" }
            |kotlin-test-junit = { module = "org.jetbrains.kotlin:kotlin-test-junit", version.ref = "kotlin" }
            |kotlin-test-junit5 = { module = "org.jetbrains.kotlin:kotlin-test-junit5", version.ref = "kotlin" }
            |spring-boot-starter-webmvc = { module = "org.springframework.boot:spring-boot-starter-webmvc", version.ref = "spring-boot" }
            |spring-boot-starter-webmvc-test = { module = "org.springframework.boot:spring-boot-starter-webmvc-test", version.ref = "spring-boot" }
            |junit-platform-launcher = { module = "org.junit.platform:junit-platform-launcher", version.ref = "junit-platform-launcher" }
            |unused-lib = { module = "com.example:unused", version.ref = "unused-version" }
            |
            |[bundles]
            |compose-bundle = ["compose-runtime", "compose-ui"]
            |
            |[plugins]
            |androidApplication = { id = "com.android.application", version.ref = "agp" }
            |androidMultiplatformLibrary = { id = "com.android.kotlin.multiplatform.library", version.ref = "agp" }
            |composeMultiplatform = { id = "org.jetbrains.compose", version.ref = "composeMultiplatform" }
            |composeCompiler = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
            |kotlinJvm = { id = "org.jetbrains.kotlin.jvm", version.ref = "kotlin" }
            |kotlinMultiplatform = { id = "org.jetbrains.kotlin.multiplatform", version.ref = "kotlin" }
            |ktor = { id = "io.ktor.plugin", version.ref = "ktor" }
            |kotlin-serialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }
            |kotlin-spring = { id = "org.jetbrains.kotlin.plugin.spring", version.ref = "kotlin" }
            |springframework-boot = { id = "org.springframework.boot", version.ref = "spring-boot" }
            |source = { id = "io.github.free-appstore.kmp-module-sync.source", version.ref = "kmpModuleSync" }
            |unused-plugin = { id = "com.example.unused", version.ref = "unused-version" }
            |""".trimMargin()
        )
        write(
            root,
            "harmony-app/gradle/libs.versions.toml",
            """
            |[versions]
            |ohos = "1.0.0"
            |unused-ohos-version = "9.9.9"
            |
            |[libraries]
            |compose-multiplatform-export = { module = "com.example:export", version.ref = "ohos" }
            |unused-ohos-lib = { module = "com.example:unused", version.ref = "unused-ohos-version" }
            |
            |[plugins]
            |ohosTarget = { id = "io.github.free-appstore.kmp-module-sync.ohos-target", version.ref = "ohos" }
            |""".trimMargin()
        )
        write(
            root,
            "build.gradle.kts",
            """
            |plugins {
            |    alias(libs.plugins.androidApplication) apply false
            |    alias(libs.plugins.androidMultiplatformLibrary) apply false
            |    alias(libs.plugins.composeMultiplatform) apply false
            |    alias(libs.plugins.composeCompiler) apply false
            |    alias(libs.plugins.kotlinJvm) apply false
            |    alias(libs.plugins.kotlinMultiplatform) apply false
            |    alias(libs.plugins.kotlin.serialization)
            |    alias(libs.plugins.ktor) apply false
            |    alias(libs.plugins.kotlin.spring)
            |    alias(libs.plugins.springframework.boot)
            |    alias(libs.plugins.source) apply false
            |}
            |""".trimMargin()
        )
        write(
            root,
            "core/build.gradle.kts",
            """
            |import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
            |import org.jetbrains.kotlin.gradle.dsl.JvmTarget
            |
            |plugins {
            |    alias(libs.plugins.kotlinMultiplatform)
            |    alias(libs.plugins.androidMultiplatformLibrary)
            |    alias(libs.plugins.source)
            |}
            |
            |kotlin {
            |    iosArm64()
            |    iosSimulatorArm64()
            |    jvm("desktop")
            |    js {
            |        browser()
            |    }
            |    @OptIn(ExperimentalWasmDsl::class)
            |    wasmJs {
            |        browser()
            |    }
            |    android {
            |        namespace = "{{PROJECT_ID}}.core"
            |        compileSdk {
            |            version = release(37)
            |        }
            |        withHostTest {
            |            isIncludeAndroidResources = true
            |        }
            |    }
            |    sourceSets {
            |        commonMain.dependencies {
            |            // put your Multiplatform dependencies here
            |        }
            |        commonTest.dependencies {
            |            implementation(libs.kotlin.test)
            |        }
            |    }
            |}
            |
            |moduleSyncSource {
            |    targetProjectPath = "../harmony-app/core-bridge"
            |}
            |""".trimMargin()
        )
        write(
            root,
            "kmp-app/shared/build.gradle.kts",
            """
            |import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
            |import org.jetbrains.kotlin.gradle.dsl.JvmTarget
            |
            |plugins {
            |    alias(libs.plugins.kotlinMultiplatform)
            |    alias(libs.plugins.androidMultiplatformLibrary)
            |    alias(libs.plugins.composeMultiplatform)
            |    alias(libs.plugins.composeCompiler)
            |    alias(libs.plugins.source)
            |}
            |
            |kotlin {
            |    listOf(
            |        iosArm64(),
            |        iosSimulatorArm64()
            |    ).forEach { iosTarget ->
            |        iosTarget.binaries.framework {
            |            baseName = "Shared"
            |            isStatic = true
            |        }
            |    }
            |    jvm("desktop")
            |    js {
            |        browser()
            |        binaries.executable()
            |    }
            |    @OptIn(ExperimentalWasmDsl::class)
            |    wasmJs {
            |        browser()
            |        binaries.executable()
            |    }
            |    android {
            |        namespace = "{{PROJECT_ID}}.app.shared"
            |        compileSdk {
            |            version = release(libs.versions.android.compileSdk.get().toInt()) {
            |                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            |            }
            |        }
            |        minSdk = libs.versions.android.minSdk.get().toInt()
            |        withHostTest {
            |            isIncludeAndroidResources = true
            |        }
            |        withDeviceTestBuilder {
            |            sourceSetTreeName = "test"
            |        }.configure {
            |            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
            |        }
            |    }
            |    sourceSets {
            |        androidMain.dependencies {
            |            implementation(libs.compose.uiToolingPreview)
            |            implementation(libs.compose.uiTooling)
            |        }
            |        commonMain.dependencies {
            |            api(project(":core"))
            |            implementation(libs.compose.runtime)
            |        }
            |        commonTest.dependencies {
            |            implementation(libs.kotlin.test)
            |        }
            |        jsMain.dependencies {
            |            implementation(libs.wrappers.browser)
            |        }
            |        getByName("androidDeviceTest").dependencies {
            |            implementation(libs.androidx.testRunner)
            |        }
            |    }
            |}
            |
            |dependencies {
            |    androidRuntimeClasspath(libs.compose.uiTooling)
            |}
            |
            |moduleSyncSource {
            |    targetProjectPath = "../../harmony-app/shared-bridge"
            |}
            |""".trimMargin()
        )
        write(
            root,
            "kmp-app/webApp/build.gradle.kts",
            """
            |import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
            |
            |plugins {
            |    alias(libs.plugins.kotlinMultiplatform)
            |    alias(libs.plugins.composeMultiplatform)
            |    alias(libs.plugins.composeCompiler)
            |}
            |
            |kotlin {
            |    js {
            |        browser()
            |        binaries.executable()
            |    }
            |
            |    @OptIn(ExperimentalWasmDsl::class)
            |    wasmJs {
            |        browser()
            |        binaries.executable()
            |    }
            |
            |    sourceSets {
            |        commonMain.dependencies {
            |            implementation(project(":kmp-app:shared"))
            |            implementation(libs.compose.ui)
            |        }
            |    }
            |}
            |""".trimMargin()
        )
        write(
            root,
            "harmony-app/shared-bridge/build.gradle.kts",
            """
            |import org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType
            |
            |plugins {
            |    alias(libs.plugins.kotlin.multiplatform)
            |    alias(libs.plugins.ohos.target)
            |}
            |
            |kotlin {
            |    listOf(ohosArm64(), ohosX64()).forEach { ohosTarget ->
            |        ohosTarget.binaries.sharedLib {
            |            baseName = "kn"
            |        }
            |    }
            |    sourceSets {
            |        commonMain.dependencies {
            |            implementation(project(":core"))
            |        }
            |        commonTest.dependencies {
            |            implementation(libs.kotlin.test)
            |        }
            |    }
            |}
            |
            |moduleSyncOhosTarget {
            |    sourceProjectPath = "../../kmp-app/shared"
            |}
            |""".trimMargin()
        )
        write(
            root,
            "harmony-app/core-bridge/build.gradle.kts",
            """
            |plugins {
            |    alias(libs.plugins.kotlin.multiplatform)
            |    alias(libs.plugins.ohos.target)
            |}
            |
            |kotlin {
            |    listOf(ohosArm64(), ohosX64()).forEach { ohosTarget ->
            |        ohosTarget.binaries.sharedLib {
            |            baseName = "kn"
            |        }
            |    }
            |    sourceSets {
            |        commonTest.dependencies {
            |            implementation(libs.kotlin.test)
            |        }
            |    }
            |}
            |""".trimMargin()
        )
        write(
            root,
            "harmony-app/harmonyApp/AppScope/app.json5",
            """
            |{
            |    "app": {
            |        "bundleName": "{{PROJECT_ID}}"
            |    }
            |}
            |""".trimMargin()
        )
        write(
            root,
            "harmony-app/harmonyApp/entry/build-profile.json5",
            """
            |{
            |    "buildOption": {
            |        "externalNativeOptions": {
            |            "abiFilters": ["arm64-v8a", "x86_64"]
            |        }
            |    }
            |}
            |""".trimMargin()
        )
        write(
            root,
            "kmp-app/shared/src/commonMain/kotlin/{{PROJECT_ID_PATH}}/App.kt",
            """
            |package {{PROJECT_ID}}
            |
            |const val path = "{{PROJECT_ID_PATH}}"
            |const val name = "{{PROJECT_NAME}}"
            |""".trimMargin()
        )
        write(
            root,
            "kmp-app/shared/src/commonMain/resources/{{PROJECT_NAME}}-{{PROJECT_ID}}.txt",
            "{{PROJECT_NAME}}:{{PROJECT_ID}}\n"
        )
        write(
            root,
            "core/src/commonMain/kotlin/{{PROJECT_ID_PATH}}/Core.kt",
            "package {{PROJECT_ID}}\n"
        )
        writeBinary(root.resolve("gradle/wrapper/gradle-wrapper.jar"), binaryTemplateBytes())
        writeBinary(root.resolve("gradle/wrapper/icon.bin"), binaryTemplateNoNulBytes())
        write(root, "gradlew", "#!/bin/sh\necho gradlew\n")
        setExecutable(root.resolve("gradlew"))

        for (dir in listOf(
            "kmp-app/androidApp",
            "kmp-app/desktopApp",
            "kmp-app/iosApp",
            "kmp-app/webApp",
            "server/ktor-app",
            "server/spring-boot-app",
            "kmp-app/shared/src/androidMain",
            "kmp-app/shared/src/androidHostTest",
            "kmp-app/shared/src/iosMain",
            "kmp-app/shared/src/iosTest",
            "kmp-app/shared/src/desktopMain",
            "kmp-app/shared/src/desktopTest",
            "kmp-app/shared/src/commonTest",
            "kmp-app/shared/src/jsMain",
            "kmp-app/shared/src/wasmJsMain",
            "kmp-app/shared/src/ohosMain",
            "kmp-app/shared/src/ohosTest",
            "kmp-app/shared/src/webTest",
            "server/ktor-app/src/test",
            "server/spring-boot-app/src/test",
            "harmony-app/harmonyApp/entry/src/test",
            "harmony-app/harmonyApp/entry/src/ohosTest"
        )) {
            write(root, "$dir/Marker.txt", "marker\n")
        }
        write(
            root,
            "kmp-app/androidApp/build.gradle.kts",
            """
            |plugins {
            |    alias(libs.plugins.androidApplication)
            |}
            |
            |dependencies {
            |    implementation(libs.androidx.activity.compose)
            |}
            |""".trimMargin()
        )
        write(
            root,
            "kmp-app/desktopApp/build.gradle.kts",
            """
            |plugins {
            |    alias(libs.plugins.kotlinJvm)
            |    alias(libs.plugins.composeMultiplatform)
            |    alias(libs.plugins.composeCompiler)
            |}
            """
            .trimMargin()
        )
        write(
            root,
            "server/ktor-app/build.gradle.kts",
            """
            |plugins {
            |    alias(libs.plugins.kotlinJvm)
            |    alias(libs.plugins.ktor)
            |    alias(libs.plugins.kotlin.serialization)
            |}
            |
            |dependencies {
            |    implementation(libs.ktor.serverCore)
            |    testImplementation(libs.ktor.serverTestHost)
            |    testImplementation(libs.kotlin.test.junit)
            |}
            |""".trimMargin()
        )
        write(
            root,
            "server/spring-boot-app/build.gradle.kts",
            """
            |plugins {
            |    alias(libs.plugins.kotlinJvm)
            |    alias(libs.plugins.kotlin.serialization)
            |    alias(libs.plugins.kotlin.spring)
            |    alias(libs.plugins.springframework.boot)
            |}
            |
            |dependencies {
            |    implementation(libs.spring.boot.starter.webmvc)
            |    testImplementation(libs.spring.boot.starter.webmvc.test)
            |    testImplementation(libs.kotlin.test.junit5)
            |    testRuntimeOnly(libs.junit.platform.launcher)
            |}
            |
            |tasks.withType<Test> {
            |    useJUnitPlatform()
            |}
            |""".trimMargin()
        )
    }

    private fun runGit(
        vararg args: String,
        directory: Path
    ): Pair<Int, String> {
        val process = ProcessBuilder(listOf("git") + args)
            .directory(directory.toFile())
            .redirectErrorStream(true)
            .apply { environment()["GIT_TERMINAL_PROMPT"] = "0" }
            .start()
        val output = process.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
        val exitCode = process.waitFor()
        return exitCode to output
    }

    private fun write(root: Path, relative: String, content: String) {
        val file = root.resolve(relative)
        Files.createDirectories(file.parent)
        Files.write(file, content.toByteArray(StandardCharsets.UTF_8))
    }

    private fun writeBinary(file: Path, bytes: ByteArray) {
        Files.createDirectories(file.parent)
        Files.write(file, bytes)
    }

    private fun binaryTemplateBytes(): ByteArray =
        byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x00, 0x00) +
            "{{PROJECT_NAME}}".toByteArray(StandardCharsets.UTF_8) +
            byteArrayOf(0x00, 0x7F)

    private fun binaryTemplateNoNulBytes(): ByteArray =
        byteArrayOf(0xFF.toByte(), 0xFE.toByte()) +
            "{{PROJECT_ID}}".toByteArray(StandardCharsets.UTF_8) +
            byteArrayOf(0xC3.toByte(), 0x28.toByte())

    private fun read(path: Path): String =
        String(Files.readAllBytes(path), StandardCharsets.UTF_8)

    private fun assertDirectoryExists(root: Path, relative: String) {
        assertTrue("Expected directory $relative", Files.isDirectory(root.resolve(relative)))
    }

    private fun hasCatalogEntry(catalog: String, key: String): Boolean =
        catalog.lines().any { it.trim().startsWith("$key =") }

    private fun assertValidLocalProperties(content: String, message: String = "") {
        val lines = content.lines()
        val expectedHeader = listOf(
            "## This file must *NOT* be checked into Version Control Systems,",
            "# as it contains information specific to your local configuration.",
            "#",
            "# Location of the SDK. This is only used by Gradle.",
            "# For customization when using a Version Control System, please read the",
            "# header note."
        )
        expectedHeader.forEachIndexed { index, line ->
            assertEquals(message, line, lines.getOrNull(index))
        }
        assertTrue(
            "$message unexpected timestamp line: ${lines.getOrNull(6)}",
            Regex("""^#[A-Z][a-z]{2} [A-Z][a-z]{2} \d{1,2} \d{2}:\d{2}:\d{2} \S+ \d{4}$""")
                .matches(lines.getOrNull(6).orEmpty())
        )
        val sdkLine = lines.getOrNull(7).orEmpty()
        assertTrue("$message expected sdk.dir line, got: $sdkLine", sdkLine.startsWith("sdk.dir="))
        assertTrue("$message empty sdk.dir", sdkLine.removePrefix("sdk.dir=").isNotBlank())
    }

    private fun assertNoPlaceholderLeft(root: Path, message: String = "") {
        Files.walk(root).use { stream ->
            stream.filter { Files.isRegularFile(it) }.forEach { file ->
                val bytes = Files.readAllBytes(file)
                if (bytes.any { it == 0.toByte() }) return@forEach
                val text = String(bytes, StandardCharsets.UTF_8)
                if (text.contains('\uFFFD')) return@forEach
                assertFalse(
                    "$message placeholder remains in ${root.relativize(file)}",
                    text.contains("{{")
                )
            }
        }
    }

    private fun assertBraceBalancedGradleFiles(root: Path, message: String = "") {
        Files.walk(root).use { stream ->
            stream.filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".kts") }
                .forEach { file ->
                    val text = read(file)
                    assertTrue(
                        "$message unbalanced braces in ${root.relativize(file)}",
                        bracesBalanced(text)
                    )
                }
        }
    }

    private fun bracesBalanced(source: String): Boolean {
        var depth = 0
        var index = 0
        var inSingle = false
        var inDouble = false
        var inLineComment = false
        var inBlockComment = false
        while (index < source.length) {
            val ch = source[index]
            val next = source.getOrNull(index + 1)
            when {
                inLineComment -> if (ch == '\n') inLineComment = false
                inBlockComment -> if (ch == '*' && next == '/') {
                    inBlockComment = false
                    index++
                }

                inSingle -> when {
                    ch == '\\' -> index++
                    ch == '\'' -> inSingle = false
                }

                inDouble -> when {
                    ch == '\\' -> index++
                    ch == '"' -> inDouble = false
                }

                else -> when {
                    ch == '/' && next == '/' -> {
                        inLineComment = true
                        index++
                    }

                    ch == '/' && next == '*' -> {
                        inBlockComment = true
                        index++
                    }

                    ch == '\'' -> inSingle = true
                    ch == '"' -> inDouble = true
                    ch == '{' -> depth++
                    ch == '}' -> {
                        depth--
                        if (depth < 0) return false
                    }
                }
            }
            index++
        }
        return depth == 0
    }

    private fun setExecutable(path: Path) {
        try {
            val permissions = Files.getPosixFilePermissions(path).toMutableSet()
            permissions.add(PosixFilePermission.OWNER_EXECUTE)
            Files.setPosixFilePermissions(path, permissions)
        } catch (_: UnsupportedOperationException) {
            path.toFile().setExecutable(true, false)
        }
    }

    private fun deleteRecursively(path: Path) {
        if (!Files.exists(path)) return
        Files.walk(path).use { stream ->
            stream.sorted(Comparator.reverseOrder()).forEach { Files.deleteIfExists(it) }
        }
    }
}
