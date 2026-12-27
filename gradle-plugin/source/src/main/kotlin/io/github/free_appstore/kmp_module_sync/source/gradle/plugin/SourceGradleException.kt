package io.github.free_appstore.kmp_module_sync.source.gradle.plugin

import org.gradle.api.GradleException

@Suppress("UnstableApiUsage")
class SourceGradleException(
    message: String,
    resolutions: Iterable<String> = emptyList()
) : GradleException("source configuration error!!!\n$message\n", null, resolutions)