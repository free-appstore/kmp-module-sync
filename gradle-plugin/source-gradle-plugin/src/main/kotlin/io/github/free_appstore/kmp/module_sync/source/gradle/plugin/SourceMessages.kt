package io.github.free_appstore.kmp.module_sync.source.gradle.plugin

import io.github.free_appstore.kmp.module_sync.util.gradle.plugin.localizedMessage

val TARGET_PROJECT_PATH_EMPTY = localizedMessage<String>(
    chinese = { "targetProjectPath 未配置" },
    english = { "targetProjectPath is not configured" }
)

val TARGET_PROJECT_PATH_NOT_EXISTS = localizedMessage<String>(
    chinese = { "targetProjectPath 不存在：$it" },
    english = { "targetProjectPath does not exist: $it" }
)