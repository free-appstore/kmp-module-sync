package io.github.free_appstore.kmp_module_sync.util.gradle.plugin

import org.gradle.api.GradleException
import java.util.*

class LocalizedMessage<T> internal constructor(
    val chinese: (T?) -> String,
    val english: (T?) -> String
) {

    companion object {

        val currentLocale = ThreadLocal<Locale>()
    }

    fun get(arg: T? = null): String {
        val locale = currentLocale.get() ?: Locale.ENGLISH
        return when (locale.language) {
            Locale.CHINESE.language -> chinese(arg)
            Locale.ENGLISH.language -> english(arg)
            else -> throw GradleException("$locale is not supported!")
        }
    }
}

fun <T> localizedMessage(
    chinese: (T?) -> String,
    english: (T?) -> String
): LocalizedMessage<T> = LocalizedMessage(chinese, english)