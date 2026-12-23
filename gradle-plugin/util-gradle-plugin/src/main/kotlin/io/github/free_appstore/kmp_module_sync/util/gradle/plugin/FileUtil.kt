package io.github.free_appstore.kmp_module_sync.util.gradle.plugin

import org.gradle.api.Project
import java.io.File

fun Project.resolvePath(path: String): File {
    return when {
        path.startsWith("/") -> File(path)
        else -> this.layout.projectDirectory.dir(path).asFile
    }
}