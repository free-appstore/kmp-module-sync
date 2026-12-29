package io.github.free_appstore.kmp_module_sync.source.gradle.plugin.configuration

import io.github.free_appstore.kmp_module_sync.source.gradle.plugin.SourceExtension
import io.github.free_appstore.kmp_module_sync.source.gradle.plugin.getAndCheckCommonExtraConfig
import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.ProjectWrapper
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.KotlinHierarchyBuilder
import org.jetbrains.kotlin.gradle.plugin.KotlinHierarchyTemplate
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType
import org.jetbrains.kotlin.gradle.plugin.KotlinSourceSetTree

@OptIn(ExperimentalKotlinGradlePluginApi::class)
internal fun ProjectWrapper.configureKotlinMultiplatform(ext: SourceExtension) = configure {
    val config = getAndCheckCommonExtraConfig(ext)
    val kmp = this.extensions.getByType<KotlinMultiplatformExtension>()
    val commonExtraGroupName = config.sourceSetGroupName.get()
    val template = kmpModuleSyncHierarchyTemplate(commonExtraGroupName)
    kmp.applyHierarchyTemplate(template)
    config.mainSourceSetAction?.execute(kmp.sourceSets.maybeCreate("${commonExtraGroupName}Main"))
    config.testSourceSetAction?.execute(kmp.sourceSets.maybeCreate("${commonExtraGroupName}Test"))
}

/**
 * 层级
 *
 * ```text
 *                                       common
 *                                         │
 *                       ┌─────────────────┴─────────────────┐
 *                       │                                   │
 *                  commonExtra (Jetbrains)                native (CPF-KMP-CMP)
 *                       │                                   │
 *  ┌─────────────┬──────┴──────┬─────────────┐              │
 *  │             │             │             │              │
 * web           jvm          native       android          ohos
 *                              │                            │
 *                    ┌─────────┼─────────┐            ┌─────┴─────┐
 *                    │         │         │            │           │
 *                  mingw     apple     linux      ohosArm64    ohosX64
 * ```
 */
@OptIn(ExperimentalKotlinGradlePluginApi::class)
private fun kmpModuleSyncHierarchyTemplate(commonExtraGroupName: String) = KotlinHierarchyTemplate {
    withSourceSetTree(KotlinSourceSetTree.main, KotlinSourceSetTree.test)
    common {
        withCompilations { true }

        group(commonExtraGroupName) {
            withCompilations { true }

            withAndroidJvm()
            withJvm()

            group("native") {
                withNative()

                group("apple") {
                    withApple()

                    group("ios") {
                        withIos()
                    }

                    group("tvos") {
                        withTvos()
                    }

                    group("watchos") {
                        withWatchos()
                    }

                    group("macos") {
                        withMacos()
                    }
                }

                group("linux") {
                    withLinux()
                }

                group("mingw") {
                    withMingw()
                }

                group("androidNative") {
                    withAndroidNative()
                }
            }

            group("web") {
                withJs()
                withWasmJs()
            }
        }
    }
}

@OptIn(ExperimentalKotlinGradlePluginApi::class)
private fun KotlinHierarchyBuilder.withAndroidJvm() {
    return this.withCompilations { it.platformType == KotlinPlatformType.androidJvm }
}