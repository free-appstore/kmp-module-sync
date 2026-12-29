package io.github.free_appstore.kmp_module_sync.source.gradle.plugin

import io.github.free_appstore.kmp_module_sync.util.gradle.plugin.localizedText

internal val PLUGIN_NOT_APPLIED = localizedText<String, Unit> {
    chinese {
        message { pluginId ->
            """
            source 插件依赖 "$pluginId" 插件，但当前项目未应用
    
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
            The source plugin requires the "$pluginId" plugin, but it is not applied.
                
            Please add it to your build.gradle.kts plugins {}:
    
            plugins {
                id("$pluginId")
            }
            """.trimIndent()
        }
    }
}

internal val TARGET_PROJECT_PATH_EMPTY = localizedText {
    chinese {
        message {
            """
            moduleSyncSource.targetProjectPath 未配置
    
            请在 build.gradle.kts 中配置：
    
            moduleSyncSource {
                targetProjectPath.set("<your targetProjectPath>")
            }
            """.trimIndent()
        }
    }
    english {
        message {
            """
            moduleSyncSource.targetProjectPath is not configured
    
            Configure it in build.gradle.kts:
    
            moduleSyncSource {
                targetProjectPath.set("<your targetProjectPath>")
            }
            """.trimIndent()
        }
    }
}

internal val TARGET_PROJECT_PATH_NOT_EXISTS = localizedText<String, Unit> {
    chinese {
        message { targetProjectPath ->
            """
            moduleSyncSource.targetProjectPath 不存在：$targetProjectPath
    
            请在 build.gradle.kts 中配置：
    
            moduleSyncSource {
                targetProjectPath.set("<your targetProjectPath>")
            }
            """.trimIndent()
        }
    }
    english {
        message { targetProjectPath ->
            """
            moduleSyncSource.targetProjectPath does not exist: $targetProjectPath
    
            Configure it in build.gradle.kts:
    
            moduleSyncSource {
                targetProjectPath.set("<your targetProjectPath>")
            }
            """.trimIndent()
        }
    }
}

internal val DISALLOWED_COMMON_EXTRA_SOURCE_SET_NAME = localizedText<DisallowedCommonExtraTargetNameArg, Unit> {
    chinese {
        message { arg ->
            """
            moduleSyncSource.commonExtra.sourceSetGroupName 不允许命名为：${arg.sourceSetGroupName}
            
            以下是不允许使用的名称：
            ${arg.disallowedSourceSetGroupNames.joinToString()}
            
            建议的名称：commonExtra
            """.trimIndent()
        }
    }
    english {
        message { arg ->
            """
            moduleSyncSource.commonExtra.sourceSetName must not be named: ${arg.sourceSetGroupName}

            The following names are not allowed:
            ${arg.disallowedSourceSetGroupNames.joinToString()}

            Suggested name: commonExtra
            """.trimIndent()
        }
    }
}

internal data class DisallowedCommonExtraTargetNameArg(
    val sourceSetGroupName: String,
    val disallowedSourceSetGroupNames: Iterable<String>
)