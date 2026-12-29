package io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin.task

import io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin.OhosTargetGradleException
import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.PluginIds
import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.ProjectWrapper
import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.asUnderscoredIdentifier
import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.capitalizeUS
import org.gradle.api.DefaultTask
import org.gradle.api.Project
import org.gradle.api.artifacts.component.ProjectComponentIdentifier
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register
import org.jetbrains.compose.ComposeExtension
import org.jetbrains.compose.resources.ResourcesExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import java.io.File
import javax.inject.Inject

internal fun ProjectWrapper.registerPublishDebugBinariesToHarmonyAppTask(harmonyAppProjectPath: File) {
    registerPublishBinariesToHarmonyAppTask(harmonyAppProjectPath, buildType = "debug")
}

internal fun ProjectWrapper.registerPublishReleaseBinariesToHarmonyAppTask(harmonyAppProjectPath: File) {
    registerPublishBinariesToHarmonyAppTask(harmonyAppProjectPath, buildType = "release")
}

private fun ProjectWrapper.registerPublishBinariesToHarmonyAppTask(
    harmonyAppProjectPath: File,
    buildType: String,
) = configure {
    val capBuildType = buildType.capitalizeUS()
    val kmp = extensions.getByType<KotlinMultiplatformExtension>()
    val ohosTargetNames = kmp.targets.names.filter { it.contains("ohos") }

    if (ohosTargetNames.isEmpty()) return@configure

    val resourceGenerationTasks = this.tasks.matching { task ->
        task.name.startsWith("generateResourceAccessorsFor") ||
                task.name.startsWith("generateActualResourceCollectorsFor") ||
                task.name.startsWith("generateExpectResourceCollectorsFor") ||
                task.name.startsWith("generateComposeResClass") ||
                task.name == "generateOhosRendererBackendEntryPoint"
    }
    this.tasks.matching { it.name.startsWith("compileKotlinOhos") }.configureEach {
        dependsOn(resourceGenerationTasks)
    }

    val linkTasks = ohosTargetNames.map { "link${capBuildType}Shared${it.capitalizeUS()}" }

    val abiByTarget = ohosTargetNames.associateWith { targetName ->
        when (targetName) {
            "ohosArm64" -> "arm64-v8a"
            "ohosX64" -> "x86_64"
            else -> throw OhosTargetGradleException("Unknown target name: $targetName")
        }
    }

    val composeResourcePackagesProvider = this.provider {
        val localProjectDirs = this.collectTransitiveLocalProjectDirs()
        this.collectComposeResourcePackageMap(localProjectDirs)
    }

    this.tasks.register<PublishBinariesToHarmonyAppTask>("publish${capBuildType}BinariesToHarmonyApp") {
        group = "kmp module sync: ohos-target"

        dependsOn(
            "prepareComposeResourcesTaskForCommonMain",
            "generateResourceAccessorsForCommonMain",
            "generateResourceAccessorsForNativeMain",
            "generateComposeResClass",
            "generateExpectResourceCollectorsForCommonMain",
            "generateOhosRendererBackendEntryPoint"
        )
        dependsOn(tasks.matching {
            it.name.startsWith("generateResourceAccessorsForOhos") ||
                    it.name.startsWith("generateActualResourceCollectorsForOhos")
        })
        dependsOn(linkTasks)

        this.projectDirectory.set(layout.projectDirectory)
        this.harmonyAppProjectPath.set(harmonyAppProjectPath)
        this.buildType.set(buildType)
        this.composeResourcePackages.set(composeResourcePackagesProvider)
        this.abiByTarget.set(abiByTarget)
    }
}

private abstract class PublishBinariesToHarmonyAppTask : DefaultTask() {

    @get:InputDirectory
    abstract val projectDirectory: DirectoryProperty

    @get:Input
    abstract val composeResourcePackages: MapProperty<File, String>

    @get:Input
    abstract val harmonyAppProjectPath: Property<File>

    @get:Input
    abstract val buildType: Property<String>

    @get:Input
    abstract val abiByTarget: MapProperty<String, String>

    @get:Inject
    abstract val fs: FileSystemOperations

    @TaskAction
    fun run() {
        val harmonyAppDir = this.harmonyAppProjectPath.get()
        val buildType = this.buildType.get()
        // clear
        fs.delete {
            listOf("arm64-v8a", "x86_64").forEach { abi ->
                delete(harmonyAppDir.resolve("entry/src/main/cpp/include/$abi/libkn_api.h"))
                delete(harmonyAppDir.resolve("entry/libs/$abi/libkn.so"))
            }
            delete(harmonyAppDir.resolve("entry/src/main/resources/rawfile/composeResources"))
        }
        val projectDirectory = this.projectDirectory.get()
        this.abiByTarget.get().forEach { (targetName, abi) ->
            val binDir = projectDirectory.dir("build/bin/$targetName/${buildType}Shared")
            fs.copy {
                from(binDir.dir("libkn_api.h"))
                into(harmonyAppDir.resolve("entry/src/main/cpp/include/$abi"))
            }
            fs.copy {
                from(binDir.dir("libkn.so"))
                into(harmonyAppDir.resolve("entry/libs/$abi"))
            }
        }
        this.composeResourcePackages.get().forEach { (moduleDir, composeResourcePackage) ->
            val src = moduleDir.resolve("build/generated/kmpModuleSync/src/commonMain/composeResources")
            if (!src.exists()) return@forEach
            fs.copy {
                from(src)
                into(harmonyAppDir.resolve("entry/src/main/resources/rawfile/composeResources/$composeResourcePackage"))
            }
        }
    }
}

/**
 * 获取依赖的全部本地模块路径
 */
private fun Project.collectTransitiveLocalProjectDirs(): List<File> {
    return configurations
        .asSequence()
        .filter { it.isCanBeResolved && it.name.endsWith("CompileKlibraries") }
        .flatMap { it.incoming.resolutionResult.allComponents }
        .mapNotNull { it.id as? ProjectComponentIdentifier }
        .mapNotNull { rootProject.findProject(it.projectPath)?.projectDir }
        .distinct()
        .toList()
}

/**
 * 获取依赖的全部本地模块的 compose.resources.packageOfResClass
 */
private fun Project.collectComposeResourcePackageMap(
    localProjectDirs: List<File>
): Map<File, String> = buildMap {
    localProjectDirs.forEach { dir ->
        val project = rootProject.allprojects.find { it.projectDir == dir }
            ?: return@forEach
        project.pluginManager.withPlugin(PluginIds.COMPOSE) {
            val compose = project.extensions.getByType(ComposeExtension::class.java)
            val resources = compose.extensions.getByType(ResourcesExtension::class.java)
            this@buildMap[dir] = resources.getResourcePackage(project)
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