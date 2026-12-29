package io.github.free_appstore.kmp_module_sync.ohos_target.gradle.plugin

import org.gradle.api.GradleException

@Suppress("UnstableApiUsage")
internal class OhosTargetGradleException(
    message: String,
    resolutions: Iterable<String> = emptyList()
) : GradleException("ohos-target configuration error!!!\n$message\n", null, resolutions)