package io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin

import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.localizedText
import org.jetbrains.kotlin.gradle.plugin.KotlinTarget

internal val SOURCE_PROJECT_PATH_EMPTY = localizedText {
    chinese {
        message {
            """
            moduleSyncOhosTarget.sourceProjectPath 未配置
    
            请在 build.gradle.kts 中配置：
    
            moduleSyncOhosTarget {
                sourceProjectPath.set("<your path>")
            }
            """.trimIndent()
        }
    }
    english {
        message {
            """
            moduleSyncOhosTarget.sourceProjectPath is not configured
    
            Configure it in build.gradle.kts:
    
            moduleSyncOhosTarget {
                sourceProjectPath.set("<your path>")
            }
            """.trimIndent()
        }
    }
}

internal val SOURCE_PROJECT_PATH_NOT_EXISTS = localizedText<String, Unit> {
    chinese {
        message { sourceProjectPath ->
            """
            moduleSyncOhosTarget.sourceProjectPath 不存在：$sourceProjectPath
            
            允许使用 绝对路径 和 相对路径
            """.trimIndent()
        }
    }
    english {
        message { sourceProjectPath ->
            """
            moduleSyncOhosTarget.sourceProjectPath does not exist: $sourceProjectPath
            
            Allow the use of absolute paths and relative paths
            """.trimIndent()
        }
    }
}

internal val HARMONY_APP_PROJECT_NOT_CONFIGURED = localizedText {
    chinese {
        message {
            """
            moduleSyncOhosTarget.harmonyApp.projectPath 未配置
            """.trimIndent()
        }
    }
    english {
        message {
            """
            moduleSyncOhosTarget.harmonyApp.projectPath is not configured
            """.trimIndent()
        }
    }
}

internal val HARMONY_APP_PROJECT_PATH_BLANK = localizedText {
    chinese {
        message {
            """
            moduleSyncOhosTarget.harmonyApp.projectPath 不允许为空字符或空白字符串
            
            只允许设置 默认值 null 或 harmonyApp 的项目路径
            """.trimIndent()
        }
    }
    english {
        message {
            """
            moduleSyncOhosTarget.harmonyApp.projectPath must not be empty or a blank.
            
            Only the default value null or the project path of harmonyApp is allowed.
            """.trimIndent()
        }
    }
}

internal val HARMONY_APP_PROJECT_PATH_NOT_EXISTS = localizedText<String, Unit> {
    chinese {
        message { harmonyAppProjectPath ->
            """
            moduleSyncOhosTarget.harmonyAppProjectPath 不存在：$harmonyAppProjectPath
    
            允许使用 绝对路径 和 相对路径
            """.trimIndent()
        }
    }
    english {
        message { sourceProjectPath ->
            """
            moduleSyncOhosTarget.harmonyAppProjectPath does not exist: $sourceProjectPath
    
            Allow the use of absolute paths and relative paths
            """.trimIndent()
        }
    }
}

internal val PLUGIN_NOT_APPLIED = localizedText<String, Unit> {
    chinese {
        message { pluginId ->
            """
            ohos-target 插件依赖 "$pluginId" 插件，但当前项目未应用。
            
            请使用 CPF-KMP-CMP 开源社区提供的 "$pluginId" 插件，从而获取 ohos 目标支持。
    
            请在 build.gradle.kts 的 plugins {} 中添加：
    
            plugins {
                id("$pluginId")
            }
            """.trimIndent()
        }
    }
    english {
        message { pluginId ->
            """
            The ohos-target plugin requires the "$pluginId" plugin, but it is not applied.
            
            Use the "$pluginId" plugin provided by the CPF-KMP-CMP open-source community to obtain support for the ohos target.
    
            Please add it to your build.gradle.kts plugins {}:
    
            plugins {
                id("$pluginId")
            }
            """.trimIndent()
        }
    }
}

internal val OHOS_TARGET_NOT_FOUND = localizedText<String, Unit> {
    chinese {
        message { pluginId ->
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
        }
    }
    english {
        message { pluginId ->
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
    }
}

internal val OHOS_PLUGIN_TARGET_FORBIDDEN = localizedText<List<KotlinTarget>, List<KotlinTarget>> {
    chinese {
        message { forbiddenTargets ->
            val maxLength = maxOf(forbiddenTargets.maxOf { it.name.length }, "ohosArm64".length)
            val spaces = { target: String -> " ".repeat(maxLength - target.length + 2) }
            """
            已使用 "io.github.free-appstore.kmp-module-sync.ohos-target" 插件
            此插件目的是让此模块成为 Kotlin 和 harmonyApp 的 bridge 层
            因此只允许添加 ohosArm64() 和 ohosX64() 目标
            如有其他平台目标的需求，请在添加了 "io.github.free-appstore.kmp-module-sync.source" 插件的 KMP 模块中实现
            
            kotlin {
                ohosArm64()${spaces("ohosArm64")}// 支持
                ohosX64()${spaces("ohosX64")}// 支持
                
                ${forbiddenTargets.joinToString("\n${" ".repeat(16)}") { "${it.name}()${spaces(it.name)}// 不支持" }}
            }
            """.trimIndent()
        }
        resolutions { forbiddenTargets ->
            listOf("删除 ${forbiddenTargets.joinToString { "${it.name}()" }} kotlin 目标")
        }
    }
    english {
        message { forbiddenTargets ->
            val maxLength = maxOf(forbiddenTargets.maxOf { it.name.length }, "ohosArm64".length)
            """
            Plugin "io.github.free-appstore.kmp-module-sync.ohos-target" is applied
            This plugin makes this module a bridge layer between Kotlin and harmonyApp
            Therefore only ohosArm64() and ohosX64() targets are allowed
            If you need other platform targets, implement them in a KMP module with the "io.github.free-appstore.kmp-module-sync.source" plugin applied
            
            kotlin {
                ohosArm64()${" ".repeat(maxLength - "ohosArm64".length + 1)}// supported
                ohosX64()${" ".repeat(maxLength - "ohosX64".length + 1)}// supported
                
                ${forbiddenTargets.joinToString("\n${" ".repeat(16)}") { "${it.name}()${" ".repeat(maxLength - it.name.length + 1)}// not supported" }}
            }
            """.trimIndent()
        }
        resolutions { forbiddenTargets ->
            listOf("Remove kotlin targets: ${forbiddenTargets.joinToString { "${it.name}()" }}")
        }
    }
}

internal val DEF_FILE_BLANK = localizedText {
    chinese {
        message { "moduleSyncOhosTarget.cinterop.defFile 不允许为空或空字符串" }
    }
    english {
        message { "moduleSyncOhosTarget.cinterop.defFile is not empty or blank" }
    }
}

internal val INCLUDE_DIR_BLANK = localizedText {
    chinese {
        message { "moduleSyncOhosTarget.cinterop.includeDir 不允许为空或空字符串" }
    }
    english {
        message { "moduleSyncOhosTarget.cinterop.includeDir is not empty or blank" }
    }
}

internal val CINTEROP_DIR_NOT_EXIST = localizedText<String, Unit> {
    chinese {
        message { cinteropPath ->
            "你开启了 cinterop 但是目录 $cinteropPath 不存在"
        }
    }
    english {
        message { cinteropPath ->
            "You have enabled cinterop, but the directory $cinteropPath does not exist."
        }
    }
}

internal val DEF_FILE_NOT_EXIST = localizedText<String, Unit> {
    chinese {
        message { defFilePath ->
            "$defFilePath 文件不存在"
        }
    }
    english {
        message { defFilePath ->
            "The $defFilePath file does not exist"
        }
    }
}

internal val INCLUDE_DIR_NOT_EXIST = localizedText<String, Unit> {
    chinese {
        message { includeDirPath ->
            "$includeDirPath 目录不存在"
        }
    }
    english {
        message { includeDirPath ->
            "The $includeDirPath directory does not exist"
        }
    }
}

internal val CINTEROP_NOT_ENABLED_WARNING = localizedText<String, Unit> {
    chinese {
        message { cinteropDirPath ->
            """
            检测到 cinterop 目录 $cinteropDirPath，但 moduleSyncOhosTarget.cinterop.enabled 未启用
            请在 build.gradle.kts 中配置：

            moduleSyncOhosTarget {
                cinterop {
                    enabled.set(true)
                }
            }
            """.trimIndent()
        }
    }
    english {
        message { cinteropDirPath ->
            """
            cinterop directory $cinteropDirPath detected, but moduleSyncOhosTarget.cinterop.enabled is not enabled
            Please configure in build.gradle.kts:
    
            moduleSyncOhosTarget {
                cinterop {
                    enabled.set(true)
                }
            }
        """.trimIndent()
        }
    }
}