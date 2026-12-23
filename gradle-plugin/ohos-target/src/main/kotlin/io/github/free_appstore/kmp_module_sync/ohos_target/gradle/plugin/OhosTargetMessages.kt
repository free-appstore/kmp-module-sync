package io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin

import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.localizedMessage

internal val SOURCE_PROJECT_PATH_EMPTY = localizedMessage<Unit>(
    chinese = {
        """
        moduleSyncOhosTarget.sourceProjectPath 未配置

        请在 build.gradle.kts 中配置：

        moduleSyncOhosTarget {
            sourceProjectPath.set("<your path>")
        }
        """.trimIndent()
    },
    english = {
        """
        moduleSyncOhosTarget.sourceProjectPath is not configured

        Configure it in build.gradle.kts:

        moduleSyncOhosTarget {
            sourceProjectPath.set("<your path>")
        }
        """.trimIndent()
    }
)

internal val SOURCE_PROJECT_PATH_NOT_EXISTS = localizedMessage<String>(
    chinese = { sourceProjectPath ->
        """
        moduleSyncOhosTarget.sourceProjectPath 不存在：$sourceProjectPath

        请在 build.gradle.kts 中配置：

        moduleSyncOhosTarget {
            sourceProjectPath.set("<your sourceProjectPath>")
        }
        """.trimIndent()
    },
    english = { sourceProjectPath ->
        """
        moduleSyncOhosTarget.sourceProjectPath does not exist: $sourceProjectPath

        Configure it in build.gradle.kts:

        moduleSyncOhosTarget {
            sourceProjectPath.set("<your sourceProjectPath>")
        }
        """.trimIndent()
    }
)

internal val PLUGIN_NOT_APPLIED = localizedMessage<String>(
    chinese = { pluginId ->
        """
        ohos-target 插件依赖 "$pluginId" 插件，但当前项目未应用。
        
        请使用 CPF-KMP-CMP 开源社区提供的 "$pluginId" 插件，从而获取 ohos 目标支持。

        请在 build.gradle.kts 的 plugins {} 中添加：

        plugins {
            id("$pluginId")
        }
        """.trimIndent()
    },
    english = { pluginId ->
        """
        The ohos-target plugin requires the "$pluginId" plugin, but it is not applied.
        
        Use the "$pluginId" plugin provided by the CPF-KMP-CMP open-source community to obtain support for the ohos target.

        Please add it to your build.gradle.kts plugins {}:

        plugins {
            id("$pluginId")
        }
        """.trimIndent()
    }
)

internal val OHOS_TARGET_NOT_FOUND = localizedMessage<String>(
    chinese = { pluginId ->
        """
        当前项目使用了 "$pluginId" 插件，但未找到 ohos 目标（ohosArm64 / ohosX64）。

        请确认使用的是 CPF-KMP-CMP 开源社区提供的 "$pluginId" 适配版，并在 kotlin {} 中声明 ohos 目标。
        
        kotlin {
            ohosArm64() // 支持 arm64 电脑的模拟器和真机
            ohosX64()   // 仅支持 x64 电脑的模拟器
        }

        同时在 settings.gradle.kts 的 pluginManagement.repositories 中添加：

        pluginManagement {
            repositories {
                maven("https://maven.eazytec-cloud.com/nexus/repository/maven-public/")
            }
        }
        """.trimIndent()
    },
    english = { pluginId ->
        """
        The "$pluginId" plugin is applied, but no ohos target (ohosArm64 / ohosX64) was found.

        Make sure you are using the CPF-KMP-CMP open-source community variant of "$pluginId",
        and declare an ohos target in kotlin {}.
        
        kotlin {
            ohosArm64() // arm64 devices and emulators
            ohosX64()   // x64 emulators only
        }

        Also add the following to pluginManagement.repositories in settings.gradle.kts:

        pluginManagement {
            repositories {
                maven("https://maven.eazytec-cloud.com/nexus/repository/maven-public/")
            }
        }
        """.trimIndent()
    }
)