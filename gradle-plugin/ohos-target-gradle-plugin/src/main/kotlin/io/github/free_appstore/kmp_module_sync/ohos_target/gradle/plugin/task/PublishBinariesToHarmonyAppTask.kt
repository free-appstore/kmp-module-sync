package io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin.task

import io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin.OhosTargetExtension
import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.asUnderscoredIdentifier
import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.capitalizeUS
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.DuplicatesStrategy
import org.gradle.api.tasks.Copy
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register
import org.jetbrains.compose.ComposeExtension
import org.jetbrains.compose.resources.ResourcesExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

internal fun registerPublishDebugBinariesToHarmonyAppTask(target: Project) {
    registerPublishBinariesToHarmonyAppTask(target, "debug")
}

internal fun registerPublishReleaseBinariesToHarmonyAppTask(target: Project) {
    registerPublishBinariesToHarmonyAppTask(target, "release")
}

private fun registerPublishBinariesToHarmonyAppTask(target: Project, buildType: String) {
    val capBuildType = buildType.capitalizeUS()
    val kmp = target.extensions.getByType<KotlinMultiplatformExtension>()
    val ohosTargetNames = kmp.targets.names.filter { it.contains("ohos") }
    if (ohosTargetNames.isEmpty()) return

    val resourceGenerationTasks = target.tasks.matching { task ->
        task.name.startsWith("generateResourceAccessorsFor") ||
            task.name.startsWith("generateActualResourceCollectorsFor") ||
            task.name.startsWith("generateExpectResourceCollectorsFor") ||
            task.name.startsWith("generateComposeResClass") ||
            task.name == "generateOhosRendererBackendEntryPoint"
    }
    target.tasks.matching { it.name.startsWith("compileKotlinOhos") }.configureEach {
        dependsOn(resourceGenerationTasks)
    }

    target.tasks.register<Copy>("publish${capBuildType}BinariesToHarmonyApp") {
        group = "kmp module sync: ohos-target"

        dependsOn(
            "prepareComposeResourcesTaskForCommonMain",
            "generateResourceAccessorsForCommonMain",
            "generateResourceAccessorsForNativeMain",
            "generateComposeResClass",
            "generateExpectResourceCollectorsForCommonMain",
            "generateOhosRendererBackendEntryPoint"
        )
        dependsOn(target.tasks.matching {
            it.name.startsWith("generateResourceAccessorsForOhos") ||
                it.name.startsWith("generateActualResourceCollectorsForOhos")
        })

        val ext = target.extensions.getByType<OhosTargetExtension>()

        val linkTasks = ohosTargetNames.map { "link${capBuildType}Shared${it.capitalizeUS()}" }
        dependsOn(linkTasks)

        duplicatesStrategy = DuplicatesStrategy.INCLUDE

        val harmonyAppDir = target.rootProject.file(ext.harmonyAppName.get())
        listOf("arm64-v8a", "x86_64").forEach { abi ->
            target.delete(harmonyAppDir.resolve("entry/src/main/cpp/include/$abi/libkn_api.h"))
            target.delete(harmonyAppDir.resolve("entry/libs/$abi/libkn.so"))
        }
        target.delete(harmonyAppDir.resolve("entry/src/main/resources/rawfile/composeResources"))

        into(harmonyAppDir)
        ohosTargetNames.forEach { targetName ->
            val abi = when (targetName) {
                "ohosArm64" -> "arm64-v8a"
                "ohosX64" -> "x86_64"
                else -> throw GradleException("Unknown target name: $targetName")
            }
            from("build/bin/$targetName/${buildType}Shared/libkn_api.h") {
                into("entry/src/main/cpp/include/$abi/")
            }
            from(project.file("build/bin/$targetName/${buildType}Shared/libkn.so")) {
                into("entry/libs/$abi/")
            }
        }

        val compose = target.extensions.getByType<ComposeExtension>()
        val resources = compose.extensions.getByType<ResourcesExtension>()
        val composeResourcePackage = resources.getResourcePackage(target)

        from("build/generated/kmpModuleSync/src/commonMain/composeResources") {
            into("entry/src/main/resources/rawfile/composeResources/$composeResourcePackage/")
        }
    }
}

/**
 * 参考来源
 *
 * [ResourcesDSL.kt](https://github.com/JetBrains/compose-multiplatform/blob/master/gradle-plugins/compose/src/main/kotlin/org/jetbrains/compose/resources/ResourcesDSL.kt)
 */
private fun ResourcesExtension.getResourcePackage(project: Project): String {
    return this.packageOfResClass.takeIf { it.isNotEmpty() } ?: run {
        val groupName = project.group.toString().lowercase().asUnderscoredIdentifier()
        val moduleName = project.name.lowercase().asUnderscoredIdentifier()
        val id = if (groupName.isNotEmpty()) "$groupName.$moduleName" else moduleName
        "$id.generated.resources"
    }
}