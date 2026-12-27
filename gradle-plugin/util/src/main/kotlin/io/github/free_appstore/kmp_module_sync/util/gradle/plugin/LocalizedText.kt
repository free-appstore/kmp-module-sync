package io.github.free_appstore.kmp_module_sync.util.gradle.plugin

import org.gradle.api.GradleException
import java.util.*

@DslMarker
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY)
annotation class LocalizedTextDsl

@LocalizedTextDsl
class LocalizedTextBuilder<MessageArg, ResolutionsArg> internal constructor() {

    companion object {

        val locale = ThreadLocal<Locale>()
    }

    internal var chinese: TextBuilder<MessageArg, ResolutionsArg>? = null
    internal var english: TextBuilder<MessageArg, ResolutionsArg>? = null

    fun chinese(builder: TextBuilder<MessageArg, ResolutionsArg>.() -> Unit) {
        this.chinese = TextBuilder<MessageArg, ResolutionsArg>().apply(builder)
    }

    fun english(builder: TextBuilder<MessageArg, ResolutionsArg>.() -> Unit) {
        this.english = TextBuilder<MessageArg, ResolutionsArg>().apply(builder)
    }
}

@LocalizedTextDsl
class TextBuilder<MessageArg, ResolutionsArg> internal constructor() {

    internal var message: ((MessageArg) -> String)? = null
    internal var resolutions: ((ResolutionsArg) -> Iterable<String>)? = null

    fun message(builder: (MessageArg) -> String) {
        this.message = builder
    }

    fun resolutions(builder: (ResolutionsArg) -> Iterable<String>) {
        this.resolutions = builder
    }
}

fun <MessageArg, ResolutionsArg> localizedText(
    builder: LocalizedTextBuilder<MessageArg, ResolutionsArg>.() -> Unit
): LocalizedTextBuilder<MessageArg, ResolutionsArg> = LocalizedTextBuilder<MessageArg, ResolutionsArg>().apply(builder)

@JvmName("localizedTextUnit")
fun localizedText(
    builder: LocalizedTextBuilder<Unit, Unit>.() -> Unit
): LocalizedTextBuilder<Unit, Unit> = LocalizedTextBuilder<Unit, Unit>().apply(builder)

fun <MessageArg, ResolutionsArg> LocalizedTextBuilder<MessageArg, ResolutionsArg>.message(arg: MessageArg): String {
    val locale = LocalizedTextBuilder.locale.get()
    val text = when (locale.language) {
        Locale.CHINESE.language -> this.chinese
        Locale.ENGLISH.language -> this.english
        else -> throw GradleException("$locale is not supported!")
    }
    return text?.message?.invoke(arg) ?: ""
}

fun <MessageArg, ResolutionsArg> LocalizedTextBuilder<MessageArg, ResolutionsArg>.resolutions(arg: ResolutionsArg): Iterable<String> {
    val locale = LocalizedTextBuilder.locale.get()
    val text = when (locale.language) {
        Locale.CHINESE.language -> this.chinese
        Locale.ENGLISH.language -> this.english
        else -> throw GradleException("$locale is not supported!")
    }
    return text?.resolutions?.invoke(arg) ?: emptyList()
}

inline fun <reified ResolutionsArg> LocalizedTextBuilder<Unit, ResolutionsArg>.message(): String {
    return this.message(Unit)
}

inline fun <reified MessageArg> LocalizedTextBuilder<MessageArg, Unit>.resolutions(): Iterable<String> {
    return this.resolutions(Unit)
}