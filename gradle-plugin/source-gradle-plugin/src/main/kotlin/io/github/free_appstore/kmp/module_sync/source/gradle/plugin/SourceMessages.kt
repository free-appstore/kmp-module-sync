package io.github.free_appstore.kmp.module_sync.source.gradle.plugin

import io.github.free_appstore.kmp.module_sync.util.gradle.plugin.localizedMessage

val TARGET_PROJECT_PATH_EMPTY = localizedMessage<Unit>(
    chinese = {
        """
        moduleSyncSource.targetProjectPath 未配置

        请在 build.gradle.kts 中配置：

        moduleSyncSource {
            targetProjectPath.set("<your path>")
        }
        """.trimIndent()
    },
    english = {
        """
        moduleSyncSource.targetProjectPath is not configured

        Configure it in build.gradle.kts:

        moduleSyncSource {
            targetProjectPath.set("<your path>")
        }
        """.trimIndent()
    }
)

val TARGET_PROJECT_PATH_NOT_EXISTS = localizedMessage<String>(
    chinese = { targetProjectPath ->
        """
        moduleSyncSource.targetProjectPath 不存在：$targetProjectPath

        请在 build.gradle.kts 中配置：

        moduleSyncSource {
            targetProjectPath.set("<your targetProjectPath>")
        }
        """.trimIndent()
    },
    english = { targetProjectPath ->
        """
        moduleSyncSource.targetProjectPath does not exist: $targetProjectPath

        Configure it in build.gradle.kts:

        moduleSyncSource {
            targetProjectPath.set("<your targetProjectPath>")
        }
        """.trimIndent()
    }
)