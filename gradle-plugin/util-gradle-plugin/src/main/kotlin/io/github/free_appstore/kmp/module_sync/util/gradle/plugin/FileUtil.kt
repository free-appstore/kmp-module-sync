package io.github.free_appstore.kmp.module_sync.util.gradle.plugin

import org.gradle.api.Project
import java.io.File

fun Project.resolvePath(path: String): File {
    return when {
        path.startsWith("//") -> {
            this.rootProject.layout.projectDirectory.dir(path.removePrefix("//")).asFile
        }

        path.startsWith("/") -> File(path)

        else -> this.layout.projectDirectory.dir(path).asFile
    }
}