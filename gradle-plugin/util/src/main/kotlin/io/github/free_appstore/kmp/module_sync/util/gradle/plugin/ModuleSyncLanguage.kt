package io.github.free_appstore.kmp.module_sync.util.gradle.plugin

enum class ModuleSyncLanguage {
    CHINESE,
    ENGLISH;

    companion object {

        val current = ThreadLocal<ModuleSyncLanguage>()
    }
}

class ModuleSyncMessage<T>(
    val chinese: (T?) -> String,
    val english: (T?) -> String
) {

    fun get(arg: T? = null): String {
        val language = ModuleSyncLanguage.current.get() ?: ModuleSyncLanguage.ENGLISH
        return when (language) {
            ModuleSyncLanguage.CHINESE -> chinese(arg)
            ModuleSyncLanguage.ENGLISH -> english(arg)
        }
    }
}

fun <T> moduleSyncMessage(
    chinese: (T?) -> String,
    english: (T?) -> String
): ModuleSyncMessage<T> = ModuleSyncMessage(chinese, english)