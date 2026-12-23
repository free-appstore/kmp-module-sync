package io.github.free_appstore.kmp_module_sync.util.gradle.plugin

import java.util.*

fun String.capitalizeUS(): String =
    this.replaceFirstChar { it.titlecase(Locale.US) }

/**
 * 参考来源
 *
 * [GenerateResourceAccessorsTask.kt](https://github.com/JetBrains/compose-multiplatform/blob/master/gradle-plugins/compose/src/main/kotlin/org/jetbrains/compose/resources/GenerateResourceAccessorsTask.kt)
 */
fun String.asUnderscoredIdentifier(): String =
    this.replace('-', '_')
        .let { if (it.isNotEmpty() && it.first().isDigit()) "_$it" else it }