package io.github.free_appstore.kmp_module_sync.util.gradle.plugin

import org.gradle.api.Project

@JvmInline
value class ProjectWrapper(
    private val target: Project
) {

    fun <R> configure(block: Project.() -> R): R {
        return target.block()
    }
}