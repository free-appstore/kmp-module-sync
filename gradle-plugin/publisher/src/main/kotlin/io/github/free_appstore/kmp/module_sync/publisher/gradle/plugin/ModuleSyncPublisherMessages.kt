package io.github.free_appstore.kmp.module_sync.publisher.gradle.plugin

import io.github.free_appstore.kmp.module_sync.util.gradle.plugin.moduleSyncMessage

val SYNC_ID_NOT_CONFIGURED = moduleSyncMessage<Unit>(
    chinese = {
        """
        moduleSyncPublisher.syncId 未正确配置，且当前项目的 group 也为空。

        请在 build.gradle.kts 中至少配置其中一项：

        moduleSyncPublisher {
            syncId.set("<your syncId>")
        }

        或者设置项目 group：

        group = "<your group>"

        注意：syncId 中不能包含空格。
        """.trimIndent()
    },
    english = {
        """
        moduleSyncPublisher.syncId is not correctly configured, and the project's group is also empty.

        Please configure at least one of them in your build.gradle.kts:

        moduleSyncPublisher {
            syncId.set("<your syncId>")
        }

        or set the project group:

        group = "<your group>"

        Note: syncId must not contain spaces.
        """.trimIndent()
    }
)