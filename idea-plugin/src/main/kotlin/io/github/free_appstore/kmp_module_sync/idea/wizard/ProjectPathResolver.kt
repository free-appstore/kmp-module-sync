package io.github.free_appstore.kmp_module_sync.idea.wizard

import java.nio.file.Files
import java.nio.file.Path

internal object ProjectPathResolver {

    fun resolve(location: String, projectName: String): Path {
        val trimmed = location.trim()
        val expandedLocation = when {
            trimmed == "~" -> System.getProperty("user.home")?.takeIf { it.isNotBlank() } ?: trimmed
            trimmed.startsWith("~/") -> {
                val home = System.getProperty("user.home")?.takeIf { it.isNotBlank() }
                if (home != null) {
                    Path.of(home).resolve(trimmed.removePrefix("~/")).toString()
                } else {
                    trimmed
                }
            }

            else -> trimmed
        }
        return Path.of(expandedLocation).resolve(projectName).normalize()
    }

    fun exists(location: String, projectName: String): Boolean =
        try {
            Files.exists(resolve(location, projectName))
        } catch (_: Exception) {
            false
        }
}
