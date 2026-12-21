import org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType
import java.util.*

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    id("io.github.free-appstore.kmp.module-sync.ohos-target")
}

kotlin {
    listOf(
        ohosArm64(),
        // ohosX64()    // If your computer is not x64, you can comment it out.
    ).forEach { ohosTarget ->
        ohosTarget.binaries.sharedLib {
            baseName = "kn"
            when (buildType) {
                NativeBuildType.RELEASE -> {
                    optimized = true
                    debuggable = false
                }

                NativeBuildType.DEBUG -> {
                    optimized = false
                    debuggable = true
                }
            }
            export(libs.compose.multiplatform.export)
        }
        ohosTarget.compilations.getByName("main") {
            cinterops.create("resource") {
                defFile(file("src/ohosMain/cinterop/resource.def"))
                includeDirs(file("src/ohosMain/cinterop/include"))
            }
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.bundles.harmony.bridge.common)
        }
        commonMain {
            kotlin.srcDir(layout.buildDirectory.dir("generated/kmpModuleSync/src/commonMain/kotlin"))
            resources.srcDir(layout.buildDirectory.dir("generated/kmpModuleSync/src/commonMain/resources"))
        }
        commonTest.dependencies {
            implementation(libs.bundles.harmony.bridge.common.test)
        }
        ohosMain.dependencies {
            implementation(libs.bundles.harmony.bridge.ohos)
            api(libs.bundles.harmony.bridge.ohos.api)
        }
    }
}

/**
 * 注册“把 OHOS 原生库/头文件/Compose 资源复制到 harmonyApp”的任务。
 * 只对已声明的 ohosArm64 / ohosX64 target 生成依赖，避免引用不存在的 link 任务。
 */
fun registerPublishBinariesToHarmonyApp(type: String) {

    fun String.capitalizeUS(): String =
        replaceFirstChar { it.titlecase(Locale.US) }

    val capType = type.capitalizeUS()
    val taskName = "publish${capType}BinariesToHarmonyApp"

    // 检测当前工程是否声明了对应的 ohos target
    val hasOhosArm64 = kotlin.targets.names.contains("ohosArm64")
    val hasOhosX64 = kotlin.targets.names.contains("ohosX64")

    if (!hasOhosArm64 && !hasOhosX64) {
        logger.warn("[harmony] 未声明 ohosArm64 / ohosX64，跳过注册 $taskName")
        return
    }

    tasks.register<Copy>(taskName) {
        description =
            "Copies the $type OHOS libraries (arm64 and x64), C headers, and Compose resources to harmonyApp."
        group = "harmony"

        val linkTasks = buildList {
            if (hasOhosArm64) add("link${capType}SharedOhosArm64")
            if (hasOhosX64) add("link${capType}SharedOhosX64")
        }
        dependsOn(linkTasks)

        duplicatesStrategy = DuplicatesStrategy.INCLUDE
        into(rootProject.file("harmonyApp"))

        if (hasOhosArm64) {
            from("build/bin/ohosArm64/${type}Shared/libkn_api.h") {
                into("entry/src/main/cpp/include/arm64-v8a/")
            }
            from(project.file("build/bin/ohosArm64/${type}Shared/libkn.so")) {
                into("entry/libs/arm64-v8a/")
            }
        }

        if (hasOhosX64) {
            from("build/bin/ohosX64/${type}Shared/libkn_api.h") {
                into("entry/src/main/cpp/include/x86_64/")
            }
            from(project.file("build/bin/ohosX64/${type}Shared/libkn.so")) {
                into("entry/libs/x86_64/")
            }
        }

        val composeResourcePackage = "io.github.free_appstore.kmp.module_sync.shared.resources"
        from("build/generated/kmpModuleSync/src/commonMain/composeResources") {
            into("entry/src/main/resources/rawfile/composeResources/$composeResourcePackage/")
        }
    }
}

arrayOf("debug", "release").forEach { type ->
    registerPublishBinariesToHarmonyApp(type)
}

compose.resources {
    publicResClass = true
    packageOfResClass = "io.github.free_appstore.kmp.module_sync.shared.resources"
    nameOfResClass = "SharedRes"
    generateResClass = always

    customDirectory(
        sourceSetName = "commonMain",
        directoryProvider = layout.buildDirectory.dir("generated/kmpModuleSync/src/commonMain/composeResources")
    )
}

moduleSyncOhosTarget {
    sourceProjectPath = "//kmp-app/shared"
}